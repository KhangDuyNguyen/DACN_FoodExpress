import os
import httpx
import pytest
from fastapi.testclient import TestClient
from app import chatbot
from app.main import app


@pytest.mark.parametrize("name,value", [
    ("CHAT_POLICY",None), ("CHAT_POLICY",""), ("CHAT_POLICY","prod"),
    ("CHAT_POLICY","local"), ("CHAT_POLICY","test"), ("CHAT_LIVE_ENABLED","false"),
    ("CHAT_LIVE_ENABLED", None), ("LLM_API_KEY",None), ("LLM_API_KEY",""),
    ("LLM_PROVIDER","mock"), ("LLM_PROVIDER","auto"), ("LLM_PROVIDER", None),
    ("LLM_MODEL","wrong"), ("LLM_MODEL",None),
    ("LLM_BASE_URL","https://unit.invalid/v1"), ("LLM_BASE_URL",""),
])
def test_locked_image_fails_closed(name, value, monkeypatch, caplog):
    original = os.path.exists
    monkeypatch.setattr(os.path, "exists", lambda p: p == "/srv/.foodexpress-production" or original(p))
    for k,v in dict(CHAT_POLICY="production", CHAT_LIVE_ENABLED="true",
                    LLM_PROVIDER="anthropic",LLM_MODEL="claude-haiku-5-5",
                    LLM_API_KEY="dummy-never-exposed").items():
        monkeypatch.setenv(k,v)
    if value is None:
        monkeypatch.delenv(name, raising=False)
    else:
        monkeypatch.setenv(name,value)
    def forbidden(*a,**kw):
        pytest.fail("Unexpected mock or provider call")
    monkeypatch.setattr(chatbot,"_generate_mock_response",forbidden)
    monkeypatch.setattr(httpx.AsyncClient,"post",forbidden)
    with TestClient(app) as client:
        for res in [client.get("/chat/status"),client.post("/chat",json={"message":"hello"})]:
            assert res.status_code==503
            assert "dummy-never-exposed" not in res.text + caplog.text
