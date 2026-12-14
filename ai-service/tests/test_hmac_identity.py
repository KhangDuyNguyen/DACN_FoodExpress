import hashlib
import hmac
import os
import subprocess
import sys
import pytest
from app import chat_quota as q

def test_hmac(monkeypatch):
    key="offline-dummy-identity-"+"a"*32
    monkeypatch.setenv("CHAT_IDENTITY_HMAC_SECRET",key)
    digest, kind=q.subject_id("ip:::ffff:192.0.2.2")
    assert kind=="ip"
    assert digest==hmac.new(key.encode(),b"ip:192.0.2.2",hashlib.sha256).hexdigest()
    assert digest!=hashlib.sha256(b"ip:192.0.2.2").hexdigest()
    code='from app.chat_quota import subject_id;print(subject_id("ip:192.0.2.2")[0])'
    assert subprocess.check_output([sys.executable,"-B","-c",code]).decode().strip()==digest
    monkeypatch.setenv("CHAT_IDENTITY_HMAC_SECRET",key+"b")
    assert q.subject_id("ip:192.0.2.2")[0]!=digest

@pytest.mark.parametrize("secret",[None,"short"," "+"a"*40])
def test_invalid_secret(monkeypatch,secret):
    if secret is None:monkeypatch.delenv("CHAT_IDENTITY_HMAC_SECRET",raising=False)
    else:monkeypatch.setenv("CHAT_IDENTITY_HMAC_SECRET",secret)
    with pytest.raises((KeyError,ValueError)):q.subject_id("ip:192.0.2.2")

def test_missing_key_fails_closed(monkeypatch):
    monkeypatch.delenv("CHAT_IDENTITY_HMAC_SECRET",raising=False)
    closed=[]
    class Cursor:
        def __enter__(self):return self
        def __exit__(self,*args):pass
        def execute(self,*args):pass
        def fetchone(self):return (1,)
    class DB:
        open=True
        def cursor(self):return Cursor()
        def close(self):closed.append(True)
    monkeypatch.setattr(q,"_connect",lambda:DB())
    with pytest.raises(q.QuotaError) as error:
        with q.permit("ip:192.0.2.2"):
            pytest.fail("provider must remain unreachable")
    assert error.value.status==503 and closed==[True]
