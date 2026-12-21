import asyncio
import logging
import httpx
import pytest
from fastapi.testclient import TestClient
from app.main import app
from app import chatbot

@pytest.mark.parametrize("bad", [" dummy", "dummy ", "dummy\n", "dummy\r", "dummy\t", "dummy\x00", "dummy\x7f", "dummy\ufeff", "dummy\u200b", "dummy\u00a0", "dummy\u201c", '\"dummy\"', "'dummy'"])
def test_raw_invalid_key_never_reaches_provider(monkeypatch, caplog, bad):
    if "\x00" in bad:
        original_getenv = chatbot.os.getenv
        monkeypatch.setattr(chatbot.os, "getenv", lambda name, default=None: bad if name == "LLM_API_KEY" else original_getenv(name, default))
    else:
        monkeypatch.setenv("LLM_API_KEY", bad)
    monkeypatch.setenv("LLM_PROVIDER", "openai")
    def forbidden(*a, **k): raise AssertionError("Provider must not be constructed")
    monkeypatch.setattr(httpx, "AsyncClient", forbidden)
    with TestClient(app) as client:
        for response in [client.get("/chat/status"), client.post("/chat", json={"message":"hello"})]:
            assert response.status_code == 503
            assert bad not in response.text
    assert bad not in caplog.text
    assert chatbot.os.getenv("LLM_API_KEY") == bad

@pytest.mark.parametrize("status,expected", [(401,503),(403,503),(429,429),(404,503),(500,502)])
def test_safe_upstream_statuses(monkeypatch, caplog, status, expected):
    dummy = "offline-dummy-only"
    monkeypatch.setenv("LLM_API_KEY", dummy)
    monkeypatch.setenv("LLM_PROVIDER", "openai")
    async def upstream(*args):
        request=httpx.Request("POST","https://unit.invalid/",headers={"Authorization":dummy})
        raise httpx.HTTPStatusError(dummy,request=request,response=httpx.Response(status,request=request))
    monkeypatch.setattr(chatbot,"_call_openai",upstream)
    with TestClient(app) as client:
        response=client.post("/chat",json={"message":"hello"})
    assert response.status_code == expected
    assert dummy not in response.text and dummy not in caplog.text

def test_unsupported_provider_and_unsafe_endpoint_fail_closed(monkeypatch):
    monkeypatch.setenv("LLM_API_KEY","offline-dummy-only")
    monkeypatch.setenv("LLM_PROVIDER","unknown")
    with pytest.raises(chatbot.LlmUpstreamError): chatbot.load_llm_settings()
    monkeypatch.setenv("LLM_PROVIDER","openai")
    monkeypatch.setenv("LLM_BASE_URL","http://unit.invalid")
    with pytest.raises(chatbot.LlmUpstreamError): chatbot.load_llm_settings()
