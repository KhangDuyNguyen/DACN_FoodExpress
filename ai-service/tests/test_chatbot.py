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
    secret_key = "AIzaTestSecretKeyShouldNeverLeak999"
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
