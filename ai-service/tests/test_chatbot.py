import asyncio
import time
import logging
import httpx
import pytest
from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def _sample_menu() -> list[dict]:
    return [
        {
            "itemId": 1,
            "itemName": "Bún bò Huế cay",
            "description": "Bún bò Huế chuẩn vị cay nồng đậm đà",
            "price": 45000,
            "categoryName": "Món chính",
            "restaurantId": 12,
            "restaurantName": "Bún Bò Huế Đông Ba",
            "restaurantOpenStatus": "OPEN",
            "cuisines": ["Món Việt"],
            "isAvailable": True,
        },
        {
            "itemId": 2,
            "itemName": "Lẩu Tom Yum hải sản",
            "description": "Lẩu Thái chua cay cho 2-3 người",
            "price": 320000,
            "categoryName": "Lẩu",
            "restaurantId": 8,
            "restaurantName": "Lẩu Thái Tom Yum Hai Bà Trưng",
            "restaurantOpenStatus": "OPEN",
            "cuisines": ["Lẩu"],
            "isAvailable": True,
        },
        {
            "itemId": 3,
            "itemName": "Cơm tấm sườn nướng",
            "description": "Cơm tấm sườn bì chả truyền thống",
            "price": 40000,
            "categoryName": "Món chính",
            "restaurantId": 10,
            "restaurantName": "Cơm Tấm Mộc Quán",
            "restaurantOpenStatus": "OPEN",
            "cuisines": ["Món Việt"],
            "isAvailable": True,
        },
        {
            "itemId": 4,
            "itemName": "Trà đào cam sả",
            "description": "Thức uống giải nhiệt",
            "price": 49000,
            "categoryName": "Đồ uống",
            "restaurantId": 4,
            "restaurantName": "Cà Phê Highlands",
            "restaurantOpenStatus": "OPEN",
            "cuisines": ["Đồ Uống"],
            "isAvailable": True,
        },
    ]


def test_chat_status_defaults_to_mock_without_api_key(monkeypatch: pytest.MonkeyPatch):
    monkeypatch.delenv("LLM_API_KEY", raising=False)
    monkeypatch.delenv("LLM_PROVIDER", raising=False)

    res = client.get("/chat/status")
    assert res.status_code == 200
    data = res.json()
    assert data["mode"] == "MOCK"
    assert data["provider"] == "mock"
    assert data["apiKeyConfigured"] is False
    assert "apiKey" not in data


def test_chat_mock_filters_spicy_under_50k(monkeypatch: pytest.MonkeyPatch):
    monkeypatch.delenv("LLM_API_KEY", raising=False)

    res = client.post(
        "/chat",
        json={
            "message": "Tôi muốn tìm món ăn cay, giá dưới 50.000 đồng",
            "menuItems": _sample_menu(),
            "unavailableMatches": [],
        },
    )
    assert res.status_code == 200
    data = res.json()
    assert data["mode"] == "MOCK"
    assert data["provider"] == "mock"
    assert 1 in data["suggestedItemIds"]
    assert 2 not in data["suggestedItemIds"]  # 320.000d > 50.000d
    assert "Bún bò Huế cay" in data["reply"]
    assert "45.000đ" in data["reply"]


def test_chat_mock_handles_unavailable_item_without_suggesting_it(monkeypatch: pytest.MonkeyPatch):
    monkeypatch.delenv("LLM_API_KEY", raising=False)

    res = client.post(
        "/chat",
        json={
            "message": "Quán còn bánh mì chả cá đặc biệt không?",
            "menuItems": _sample_menu(),
            "unavailableMatches": [
                {
                    "itemId": 99,
                    "itemName": "Bánh mì chả cá đặc biệt",
                    "description": "Ngừng bán tạm thời",
                    "price": 32000,
                    "categoryName": "Bánh mì",
                    "restaurantId": 7,
                    "restaurantName": "Bánh Mì Huỳnh Hoa",
                    "restaurantOpenStatus": "OPEN",
                    "cuisines": ["Món Việt"],
                    "isAvailable": False,
                }
            ],
        },
    )
    assert res.status_code == 200
    data = res.json()
    assert 99 not in data["suggestedItemIds"]
    assert "ngừng bán" in data["reply"].lower()


def test_chat_mock_returns_empty_when_no_match(monkeypatch: pytest.MonkeyPatch):
    monkeypatch.delenv("LLM_API_KEY", raising=False)

    res = client.post(
        "/chat",
        json={
            "message": "Tìm pizza phô mai dưới 10.000 đồng",
            "menuItems": _sample_menu(),
            "unavailableMatches": [],
        },
    )
    assert res.status_code == 200
    data = res.json()
    assert data["suggestedItemIds"] == []
    assert "chưa tìm thấy" in data["reply"].lower()


def test_chat_rejects_blank_message():
    res = client.post(
        "/chat",
        json={"message": "   ", "menuItems": []},
    )
    assert res.status_code == 422


def test_chat_llm_mode_filters_hallucinated_ids_and_hides_api_key(
    monkeypatch: pytest.MonkeyPatch, caplog: pytest.LogCaptureFixture
):
    secret_key = "fixture-for-redaction-only"
    monkeypatch.setenv("LLM_API_KEY", secret_key)
    monkeypatch.setenv("LLM_PROVIDER", "gemini")

    captured_headers: dict[str, str] = {}
    captured_url: str = ""

    class FakeResponse:
        status_code = 200

        def raise_for_status(self) -> None:
            return None

        def json(self) -> dict:
            return {
                "candidates": [
                    {
                        "content": {
                            "parts": [
                                {
                                    "text": '{"reply":"Bạn hãy thử Bún bò Huế cay giá 45.000đ nhé!","suggestedItemIds":[1, 9999]}'
                                }
                            ]
                        }
                    }
                ]
            }

    class FakeAsyncClient:
        def __init__(self, *args, **kwargs):
            pass

        async def __aenter__(self):
            return self

        async def __aexit__(self, exc_type, exc, tb):
            return False

        async def post(self, url, json=None, headers=None):
            nonlocal captured_url, captured_headers
            captured_url = url
            captured_headers = dict(headers or {})
            return FakeResponse()

    monkeypatch.setattr(httpx, "AsyncClient", FakeAsyncClient)

    with caplog.at_level(logging.DEBUG):
        res = client.post(
            "/chat",
            json={
                "message": "Gợi ý món cay dưới 50k",
                "menuItems": _sample_menu(),
                "unavailableMatches": [],
            },
        )

    assert res.status_code == 200
    data = res.json()
    assert data["mode"] == "LLM"
    assert data["provider"] == "gemini"
    assert data["suggestedItemIds"] == [1]  # hallucinated 9999 must be stripped
    assert secret_key not in captured_url  # API key sent in header, never query string
    assert captured_headers.get("x-goog-api-key") == secret_key
    assert secret_key not in res.text
    assert secret_key not in caplog.text


def test_chat_llm_timeout_returns_504_without_leaking_key(
    monkeypatch: pytest.MonkeyPatch, caplog: pytest.LogCaptureFixture
):
    secret_key = "sk-test-secret-openai-key-do-not-leak"
    monkeypatch.setenv("LLM_API_KEY", secret_key)
    monkeypatch.setenv("LLM_PROVIDER", "openai")

    class TimeoutAsyncClient:
        def __init__(self, *args, **kwargs):
            pass

        async def __aenter__(self):
            return self

        async def __aexit__(self, exc_type, exc, tb):
            return False

        async def post(self, url, json=None, headers=None):
            raise httpx.ReadTimeout(f"timeout calling {url} with {secret_key}")

    monkeypatch.setattr(httpx, "AsyncClient", TimeoutAsyncClient)

    with caplog.at_level(logging.DEBUG):
        res = client.post(
            "/chat",
            json={"message": "Gợi ý món trưa", "menuItems": _sample_menu()},
        )

    assert res.status_code == 504
    assert secret_key not in res.text
    assert secret_key not in caplog.text


# ---------------------------------------------------------------------------
# Claude (Anthropic) qua SDK chinh thuc: thay client SDK bang client gia de kiem tra
# yeu cau gui di va cach doc phan hoi, khong goi mang that.
# ---------------------------------------------------------------------------
import types

import anthropic
import httpx2

from app import chatbot

CLAUDE_TEST_KEY = "sk-ant-api03-test-secret-key-do-not-leak"


def _use_claude(monkeypatch: pytest.MonkeyPatch, **env: str) -> None:
    """Cau hinh nhu file .env chi co LLM_API_KEY cua Claude; khong de bien moi truong may chay lot vao."""
    monkeypatch.setenv("LLM_API_KEY", CLAUDE_TEST_KEY)
    monkeypatch.setenv("LLM_PROVIDER", "auto")
    for name in ("LLM_MODEL", "LLM_BASE_URL", "LLM_TIMEOUT_SECONDS"):
        monkeypatch.delenv(name, raising=False)
    for name, value in env.items():
        monkeypatch.setenv(name, value)


def _claude_response(text: str, stop_reason: str = "end_turn"):
    """Phan hoi giong API that: model hien tai co the tra khoi thinking truoc khoi text."""
    return types.SimpleNamespace(
        stop_reason=stop_reason,
        content=[
            types.SimpleNamespace(type="thinking", thinking="", signature="sig"),
            types.SimpleNamespace(type="text", text=text),
        ],
    )


def _install_fake_claude(monkeypatch: pytest.MonkeyPatch, outcome) -> dict:
    """outcome: phan hoi tra ve, hoac exception se nem ra khi goi API."""
    captured: dict = {}

    class FakeBetaMessages:
        async def create(self, **kwargs):
            captured["create"] = kwargs
            if isinstance(outcome, BaseException):
                raise outcome
            return outcome

    class FakeAsyncAnthropic:
        def __init__(self, **kwargs):
            captured["client"] = kwargs
            self.beta = types.SimpleNamespace(messages=FakeBetaMessages())

        async def __aenter__(self):
            return self

        async def __aexit__(self, exc_type, exc, tb):
            return False

    monkeypatch.setattr(chatbot.anthropic, "AsyncAnthropic", FakeAsyncAnthropic)
    return captured


def _claude_status_error(status: int, error_type: str, message: str) -> anthropic.APIStatusError:
    request = httpx2.Request("POST", "https://api.anthropic.com/v1/messages")
    response = httpx2.Response(status, request=request, headers={"request-id": "req_test_123"})
    body = {"type": "error", "error": {"type": error_type, "message": message}}
    return anthropic.APIStatusError(message, response=response, body=body)


def test_chat_claude_sends_current_request_and_reads_text_after_thinking(
    monkeypatch: pytest.MonkeyPatch, caplog: pytest.LogCaptureFixture
):
    _use_claude(monkeypatch)
    captured = _install_fake_claude(
        monkeypatch,
        _claude_response('{"reply":"Bạn thử Bún bò Huế cay giá 45.000đ nhé!","suggestedItemIds":[1, 9999]}'),
    )

    with caplog.at_level(logging.DEBUG):
        res = client.post(
            "/chat",
            json={
                "message": "Gợi ý món cay dưới 50k",
                "history": [
                    {"role": "USER", "content": "Chào bạn"},
                    {"role": "ASSISTANT", "content": "Chào bạn, mình giúp gì được?"},
                ],
                "menuItems": _sample_menu(),
            },
        )

    assert res.status_code == 200
    data = res.json()
    assert data["mode"] == "LLM"
    assert data["provider"] == "anthropic"
    assert data["reply"] == "Bạn thử Bún bò Huế cay giá 45.000đ nhé!"
    assert data["suggestedItemIds"] == [1]  # id 9999 khong co trong menu phai bi loai

    assert captured["client"]["api_key"] == CLAUDE_TEST_KEY
    assert captured["client"]["base_url"] == "https://api.anthropic.com"
    sent = captured["create"]
    assert sent["model"] == "claude-opus-5-5"
    # Model Claude hien tai tra loi 400 neu gui temperature/top_p/top_k.
    assert not {"temperature", "top_p", "top_k"} & set(sent)
    assert sent["output_config"] == {"effort": "low"}
    assert sent["max_tokens"] >= 2048  # con cho cho phan thinking
    assert sent["betas"] == ["server-side-fallback-2026-07-01"]
    assert sent["fallbacks"] == "default"
    assert [m["role"] for m in sent["messages"]] == ["user", "assistant", "user"]
    assert "Gợi ý món cay dưới 50k" in sent["messages"][-1]["content"]
    assert CLAUDE_TEST_KEY not in res.text
    assert CLAUDE_TEST_KEY not in caplog.text


def test_chat_status_reports_claude_default_model(monkeypatch: pytest.MonkeyPatch):
    _use_claude(monkeypatch)

    res = client.get("/chat/status")

    assert res.status_code == 200
    assert res.json() == {
        "mode": "LLM",
        "provider": "anthropic",
        "model": "claude-opus-5-5",
        "apiKeyConfigured": True,
    }
    assert CLAUDE_TEST_KEY not in res.text


def test_chat_claude_history_starts_with_user_and_alternates(monkeypatch: pytest.MonkeyPatch):
    _use_claude(monkeypatch)
    captured = _install_fake_claude(monkeypatch, _claude_response('{"reply":"Có ngay!","suggestedItemIds":[]}'))

    res = client.post(
        "/chat",
        json={
            "message": "Còn món nào khác không?",
            "history": [
                {"role": "ASSISTANT", "content": "Lời chào cũ bị cắt nửa"},
                {"role": "USER", "content": "Món cay"},
                {"role": "USER", "content": "dưới 50k"},
                {"role": "ASSISTANT", "content": "Bạn thử Bún bò Huế nhé"},
            ],
            "menuItems": _sample_menu(),
        },
    )

    assert res.status_code == 200
    messages = captured["create"]["messages"]
    assert [m["role"] for m in messages] == ["user", "assistant", "user"]
    assert messages[0]["content"] == "Món cay\n\ndưới 50k"


def test_chat_claude_older_haiku_gets_no_effort(monkeypatch: pytest.MonkeyPatch):
    # LLM_BASE_URL kieu cau hinh cu co duoi /v1 van phai dung duoc.
    _use_claude(monkeypatch, LLM_MODEL="claude-haiku-4-5", LLM_BASE_URL="https://api.anthropic.com/v1")
    captured = _install_fake_claude(monkeypatch, _claude_response('{"reply":"Ok","suggestedItemIds":[]}'))

    res = client.post("/chat", json={"message": "Gợi ý món trưa", "menuItems": _sample_menu()})

    assert res.status_code == 200
    assert captured["create"]["model"] == "claude-haiku-4-5"
    assert "output_config" not in captured["create"]
    assert captured["client"]["base_url"] == "https://api.anthropic.com"


def test_chat_claude_haiku_5_5_sends_effort_but_no_fallbacks(monkeypatch: pytest.MonkeyPatch):
    # Haiku khong co server-side fallback: khong gui tham so fallbacks (va header beta cua no).
    _use_claude(monkeypatch, LLM_MODEL="claude-haiku-5-5")
    # Sau khi gop voi nhanh cua An: claude-haiku-5-5 mac dinh di duong HTTP co kiem chung (_call_anthropic_guarded).
    # Test nay kiem tra tham so cua duong SDK nen ep dispatcher dung SDK.
    monkeypatch.setattr(
        chatbot, "_call_anthropic_guarded", lambda settings, req, subject=None: chatbot._call_anthropic_sdk(settings, req)
    )
    captured = _install_fake_claude(monkeypatch, _claude_response('{"reply":"Ok","suggestedItemIds":[]}'))

    res = client.post("/chat", json={"message": "Gợi ý món trưa", "menuItems": _sample_menu()})

    assert res.status_code == 200
    sent = captured["create"]
    assert sent["model"] == "claude-haiku-5-5"
    assert sent["output_config"] == {"effort": "low"}
    assert "fallbacks" not in sent
    assert "betas" not in sent


@pytest.mark.parametrize(
    ("status", "error_type", "message"),
    [
        (401, "authentication_error", "invalid x-api-key"),
        (400, "invalid_request_error", "Your credit balance is too low to access the Anthropic API."),
        (404, "not_found_error", "model: claude-3-5-haiku-latest"),
    ],
)
def test_chat_claude_api_error_returns_502_and_logs_reason_without_key(
    monkeypatch: pytest.MonkeyPatch,
    caplog: pytest.LogCaptureFixture,
    status: int,
    error_type: str,
    message: str,
):
    _use_claude(monkeypatch)
    _install_fake_claude(monkeypatch, _claude_status_error(status, error_type, f"{message} ({CLAUDE_TEST_KEY})"))

    with caplog.at_level(logging.DEBUG):
        res = client.post("/chat", json={"message": "Gợi ý món trưa", "menuItems": _sample_menu()})

    assert res.status_code == 502
    # Ghi log du de biet sai o dau (key, het credit, sai model) nhung khong lo key.
    assert f"status={status}" in caplog.text
    assert f"type={error_type}" in caplog.text
    assert "request_id=req_test_123" in caplog.text
    assert message in caplog.text
    assert CLAUDE_TEST_KEY not in caplog.text
    assert CLAUDE_TEST_KEY not in res.text


def test_chat_claude_timeout_returns_504(monkeypatch: pytest.MonkeyPatch):
    _use_claude(monkeypatch)
    request = httpx2.Request("POST", "https://api.anthropic.com/v1/messages")
    _install_fake_claude(monkeypatch, anthropic.APITimeoutError(request=request))

    res = client.post("/chat", json={"message": "Gợi ý món trưa", "menuItems": _sample_menu()})

    assert res.status_code == 504


def test_chat_claude_slow_api_is_cut_at_configured_timeout(monkeypatch: pytest.MonkeyPatch):
    _use_claude(monkeypatch, LLM_TIMEOUT_SECONDS="1")
    captured: dict = {}

    class SlowBetaMessages:
        async def create(self, **kwargs):
            await asyncio.sleep(10)

    class SlowAsyncAnthropic:
        def __init__(self, **kwargs):
            captured["client"] = kwargs
            self.beta = types.SimpleNamespace(messages=SlowBetaMessages())

        async def __aenter__(self):
            return self

        async def __aexit__(self, exc_type, exc, tb):
            return False

    monkeypatch.setattr(chatbot.anthropic, "AsyncAnthropic", SlowAsyncAnthropic)

    started = time.monotonic()
    res = client.post("/chat", json={"message": "Gợi ý món trưa", "menuItems": _sample_menu()})

    assert res.status_code == 504
    assert time.monotonic() - started < 5
    assert captured["client"]["timeout"] == 1.0


@pytest.mark.parametrize("stop_reason", ["refusal", "max_tokens"])
def test_chat_claude_refusal_or_cut_off_answer_returns_502(monkeypatch: pytest.MonkeyPatch, stop_reason: str):
    _use_claude(monkeypatch)
    _install_fake_claude(monkeypatch, _claude_response('{"reply":"Bạn thử', stop_reason=stop_reason))

    res = client.post("/chat", json={"message": "Gợi ý món trưa", "menuItems": _sample_menu()})

    assert res.status_code == 502
    assert '{"reply"' not in res.text
