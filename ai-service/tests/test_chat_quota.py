import json
import os
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime
from threading import Event
import httpx
import pytest
from fastapi.testclient import TestClient
from app.main import app
from app import chat_quota as q
from test_chatbot import _sample_menu


@pytest.fixture
def ledger(monkeypatch):
    if os.getenv("CHAT_DB_NAME") != "fooddelivery_quota_test" or os.getenv("CHAT_DB_HOST") != "quota-test-mysql":
        pytest.skip("Requires disposable quota-test-mysql")
    with q._connect() as db, db.cursor() as cur:
        cur.execute("DELETE FROM chat_daily_quota")
        db.commit()
    for key,value in dict(CHAT_POLICY="production", CHAT_LIVE_ENABLED="true",
                          LLM_PROVIDER="anthropic",
                          LLM_API_KEY="unit-only", LLM_MODEL="claude-haiku-5-5").items():
        monkeypatch.setenv(key,value)
    calls=[]
    async def post(self, url, **kwargs):
        calls.append(kwargs["json"]["max_tokens"])
        return httpx.Response(200,request=httpx.Request("POST",url),json={
            "model":"claude-haiku-5-5","stop_reason":"end_turn", "content":[{"type":"text","text":json.dumps(
                {"reply":"Món cay","suggestedItemIds":[1]})}]})
    monkeypatch.setattr(httpx.AsyncClient,"post",post)
    with TestClient(app) as client:
        def ask(subject, menu=None):
            return client.post("/chat",headers={"X-FoodExpress-Subject":subject,
                "X-Forwarded-For":"192.0.2."+str(len(calls))},
                json={"message":"Món cay dưới 50k", "menuItems":menu or _sample_menu()})
        yield ask,calls,None


def total():
    with q._connect() as db, db.cursor() as cur:
        cur.execute("SELECT COALESCE(SUM(used_count),0) FROM chat_daily_quota WHERE subject_type='global'")
        return cur.fetchone()[0]


@pytest.mark.parametrize("key,n", [("user:22",20),("ip:192.0.2.3",5)])
def test_budget(ledger,key,n):
    ask,calls,path=ledger
    for _ in range(n):
        assert ask(key).status_code==200
    result=ask(key)
    assert result.status_code==429 and "00:00" in result.json()["detail"]
    assert calls==[600]*n
    assert total()==n
    code="from app.chat_quota import permit,QuotaError\ntry:\n with permit("+repr(key)+"):raise AssertionError()\nexcept QuotaError as e:assert e.status==429"
    subprocess.run([sys.executable,"-B","-c",code],check=True)


def test_global(ledger):
    ask,calls,path=ledger
    for i in range(100):
        assert ask(f"user:{i+1}").status_code==200
    assert ask("ip:192.0.2.3").status_code==429
    assert ask("user:101").status_code==429
    assert len(calls)==100


def test_parallel(ledger):
    ask,calls,path=ledger
    with ThreadPoolExecutor(3) as pool:
        with q.permit("user:1"), q.permit("user:2"), q.permit("ip:192.0.2.1"):
            assert pool.submit(ask,"user:5").result().status_code==429
            assert not calls
        assert total()==3
        results=list(pool.map(ask, ["ip:192.0.2.5"]*15))
        assert sum(r.status_code==200 for r in results)==5 and len(calls)==5


def test_storage(ledger,monkeypatch):
    ask,calls,path=ledger
    for value in ["bad","unknown","ip:invalid"]:
        assert ask(value).status_code==503
    monkeypatch.delenv("CHAT_DB_PASSWORD")
    assert ask("user:9").status_code==503
    monkeypatch.setenv("CHAT_DB_NAME","absent")
    monkeypatch.setenv("CHAT_DB_PASSWORD","invalid-test-only")
    assert ask("user:9").status_code==503
    assert not calls


def test_midnight(ledger,monkeypatch):
    ask,calls,path=ledger
    class Clock(datetime):
        instant="2030-02-01T16:59:59+00:00"
        @classmethod
        def now(cls,tz):return datetime.fromisoformat(cls.instant).astimezone(tz)
    monkeypatch.setattr(q,"datetime",Clock)
    monkeypatch.setenv("CHAT_USER_DAILY","1")
    assert ask("user:1").status_code==200
    assert ask("user:1").status_code==429
    Clock.instant="2030-02-01T17:00:00+00:00"
    assert ask("user:1").status_code==200


@pytest.mark.parametrize("failure",[429,503,"timeout","refusal"])
def test_no_refund(ledger,monkeypatch,failure):
    ask,calls,path=ledger
    monkeypatch.setenv("CHAT_GLOBAL_DAILY","1")
    async def fail(self,url,**kw):
        calls.append(1)
        if failure=="timeout":raise httpx.ReadTimeout("timeout")
        return httpx.Response(failure if isinstance(failure,int) else 200,
            request=httpx.Request("POST",url),json={"stop_reason":"refusal"})
    monkeypatch.setattr(httpx.AsyncClient,"post",fail)
    assert ask("user:1").status_code in [429,502,504]
    assert ask("user:2").status_code==429 and len(calls)==1


def test_off_and_size(ledger,monkeypatch):
    ask,calls,path=ledger
    assert ask("user:9",_sample_menu()*20).status_code==422
    monkeypatch.setenv("CHAT_LIVE_ENABLED","false")
    assert ask("user:9").status_code==503
    assert not calls and total()==0


def test_mixed_parallel(ledger,monkeypatch):
    monkeypatch.setenv("CHAT_GLOBAL_DAILY","8")
    def take(subject):
        try:
            with q.permit(subject):
                return 1
        except q.QuotaError as e:
            assert e.status==429
            return 0
    with ThreadPoolExecutor(6) as pool:
        results=list(pool.map(take,["user:2","ip:192.0.2.9","user:4"]*15))
    assert sum(results)==total()==8

@pytest.mark.parametrize("failure",["disconnect","wrong-model","bad-body"])
def test_invalid_live_result(ledger,monkeypatch,failure):
    ask,calls,_=ledger
    async def fail(self,url,**kwargs):
        calls.append(1)
        if failure=="disconnect":
            raise httpx.ConnectError("offline")
        return httpx.Response(200, request=httpx.Request("POST",url), json={
            "model":"wrong" if failure=="wrong-model" else "claude-haiku-5-5",
            "stop_reason":"end_turn","content":[{"type":"text","text":"invalid"}]})
    monkeypatch.setattr(httpx.AsyncClient,"post",fail)
    assert ask("user:1").status_code==502
    assert calls==[1]


def test_live_success_and_status(ledger):
    ask,calls,_=ledger
    with TestClient(app) as client:
        status=client.get("/chat/status")
        assert status.status_code==200 and status.json()["mode"]=="LLM"
    assert total()==0
    res=ask("user:1")
    assert res.status_code==200
    assert res.json()["mode"]=="LLM" and res.json()["provider"]=="anthropic"
    assert calls==[600] and total()==1
