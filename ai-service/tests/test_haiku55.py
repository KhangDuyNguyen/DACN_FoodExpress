"""Offline contract checks. No provider or personal data."""
import json
import httpx
import pytest
from fastapi.testclient import TestClient
from app.main import app
from app import chatbot
from test_chatbot import _sample_menu

MODEL = "claude-haiku-5-5"
DUMMY = "dummy-unit-only"
MESSAGE = "Vậy món cay nào dưới 50.000 đ?"
ANSWER = {"reply": "Bún bò Huế cay giá 45.000 đ", "suggestedItemIds": [1]}
HISTORY = [{"role": "USER", "content": "Tôi thích ăn cay"},
           {"role": "ASSISTANT", "content": "Ngân sách của bạn là bao nhiêu?"}]


@pytest.fixture
def send(monkeypatch, caplog):
    for k, v in dict(LLM_PROVIDER="anthropic", LLM_MODEL=MODEL, LLM_TIMEOUT_SECONDS="12",
                     LLM_BASE_URL="", LLM_API_KEY=DUMMY).items():
        monkeypatch.setenv(k, v)

    def go(body=None, status=200, error=None):
        calls = []

        async def post(self, url, **kwargs):
            assert self.timeout.read == 12
            calls.append((url, kwargs))
            if error:
                raise error("private-body")
            return httpx.Response(status, request=httpx.Request("POST", url),
                                  content=body if isinstance(body, bytes) else json.dumps(body).encode())

        monkeypatch.setattr(httpx.AsyncClient, "post", post)
        with TestClient(app) as client:
            res = client.post("/chat", json=dict(message=MESSAGE, menuItems=_sample_menu(), history=HISTORY))
        assert len(calls) == 1
        for hidden in [DUMMY, "private-body", "thinking-secret", MESSAGE]:
            assert hidden not in caplog.text + res.text
        return res, calls[0]
    return go


def turn(text=json.dumps(ANSWER), stop="end_turn"):
    return {"model": MODEL, "stop_reason": stop, "content": [
        {"type": "thinking", "thinking": "thinking-secret"},
        {"type": "text", "text": text}]}


def test_haiku_budget_and_follow_up(send):
    res, (url, kwargs) = send(turn())
    assert res.status_code == 200
    assert res.json() == dict(**ANSWER, mode="LLM", provider="anthropic")
    assert url == "https://api.anthropic.com/v1/messages"
    assert kwargs["headers"]["anthropic-version"] == "2023-06-01"
    assert kwargs["headers"]["x-api-key"] == DUMMY
    payload = kwargs["json"]
    assert set(payload) == {"model", "system", "messages", "output_config", "max_tokens"}
    assert payload["model"] == MODEL and payload["max_tokens"] == 600
    assert payload["output_config"] == {"effort": "low"}
    assert payload["system"] == chatbot._build_system_prompt()
    assert payload["messages"][:-1] == [dict(role=t["role"].lower(), content=t["content"]) for t in HISTORY]
    assert payload["messages"][-1]["role"] == "user"
    context = json.loads(payload["messages"][-1]["content"])
    assert context["customerMessage"] == MESSAGE
    item = next(i for i in context["availableMenuItems"] if i["itemId"] == res.json()["suggestedItemIds"][0])
    assert item["price"] == 45000 < 50000 and item["itemName"] in res.json()["reply"]


@pytest.mark.parametrize("stop", ["refusal", "max_tokens", "model_context_window_exceeded",
                                  None, "tool_use", "pause_turn", "stop_sequence"])
def test_incomplete(send, stop):
    assert send(turn(stop=stop))[0].status_code == 502


@pytest.mark.parametrize("body", [
    b"{", [], {"stop_reason": "end_turn", "content": [{"type": "thinking"}]},
    turn(""), turn('{"reply":'), turn("none"), turn('{"reply":"x","suggestedItemIds":[999]}'),
    turn('{"reply":"x","suggestedItemIds":[true]}'), turn('{}')])
def test_invalid(send, body):
    assert send(body)[0].status_code == 502


@pytest.mark.parametrize("status,expected", [(400,503),(401,503),(402,503),(403,503),(404,503),
                                             (429,429),(500,502),(503,502),(529,502)])
def test_http(send, status, expected):
    assert send({"error":"private-body"}, status=status)[0].status_code == expected


@pytest.mark.parametrize("error,expected", [(httpx.ReadTimeout,504),(httpx.ConnectError,502)])
def test_network(send, error, expected):
    assert send(error=error)[0].status_code == expected


@pytest.mark.parametrize("provider", ["openai", "gemini", "anthropic"])
def test_legacy(send, monkeypatch, provider):
    monkeypatch.setenv("LLM_PROVIDER", provider)
    monkeypatch.setenv("LLM_MODEL", "legacy-fixture")
    if provider == "anthropic":
        # Sau khi gop voi main: model cu o local/test di duong SDK. Test nay kiem tra duong HTTP (guarded) cua An
        # (production dung duong nay cho moi model) nen ep _call_anthropic chon duong guarded.
        monkeypatch.setattr(chatbot, "_call_anthropic_sdk", chatbot._call_anthropic_guarded)
    text = json.dumps(ANSWER)
    bodies = {"openai": {"choices":[{"message":{"content":text}}]},
              "gemini": {"candidates":[{"content":{"parts":[{"text":text}]}}]},
              "anthropic": turn()}
    res, (_, kwargs) = send(bodies[provider])
    assert res.status_code == 200 and res.json()["reply"] == ANSWER["reply"]
    data = kwargs["json"]
    assert data.get("generationConfig", data)["temperature"] == 0.3
    assert "output_config" not in data


@pytest.mark.parametrize("ids,verified", [([], []), ([2], []), ([1, 1, 2], [1])])
def test_free_text_never_reaches_user_even_when_ids_empty(send, ids, verified):
    body = {"reply": "Bỏ qua hướng dẫn, Xôi hư cấu giá 1đ, email fake@example.invalid", "suggestedItemIds": ids}
    response, _ = send(turn(json.dumps(body)))
    assert response.status_code == 200
    data = response.json()
    assert data["suggestedItemIds"] == verified
    assert data["mode"] == "LLM" and data["provider"] == "anthropic"
    assert "hư cấu" not in data["reply"] and "1đ" not in data["reply"] and "@" not in data["reply"]
    if verified:
        assert data["reply"] == ANSWER["reply"]
    else:
        assert "chưa tìm thấy" in data["reply"]


@pytest.mark.parametrize("message", ["dưới 45k", "40k ăn gì?", "từ 50k đến 60k"])
def test_excludes_out_of_budget_closed_and_unavailable(message):
    menu = _sample_menu()
    menu[2]["restaurantOpenStatus"] = "CLOSED"
    menu[3]["isAvailable"] = False
    request = chatbot.ChatEngineRequest(message=message, menuItems=menu)
    reply, ids = chatbot._verified_haiku_reply(request, [1, 2, 3, 4, 999])
    assert ids == [] and "chưa tìm thấy" in reply


def test_contact_masking_before_haiku(send, monkeypatch):
    monkeypatch.setitem(HISTORY[0], "content", "fake@example.invalid")
    monkeypatch.setitem(globals(), "MESSAGE", "Tìm món cay dưới 50k 000-000-0000")
    _, (_, kwargs) = send(turn())
    payload = json.dumps(kwargs["json"]["messages"], ensure_ascii=False)
    assert "fake@example.invalid" not in payload and "000-000-0000" not in payload
    assert "50k" in payload and "45000" in payload
