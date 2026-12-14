"""MySQL daily reservations and cross-worker provider slots."""
import hashlib
import hmac
import ipaddress
import os
from contextlib import contextmanager
from datetime import datetime
from zoneinfo import ZoneInfo

import pymysql


class QuotaError(Exception):
    def __init__(self, status, message):
        self.status = status
        self.message = message


def limit(name, default):
    value = int(os.getenv("CHAT_" + name, str(default)))
    if not 1 <= value <= default:
        raise ValueError("Invalid provider limit")
    return value


def subject_id(subject):
    kind, _, value = (subject or "").partition(":")
    if kind == "user" and value.isdigit() and int(value) > 0:
        value = str(int(value))
    elif kind == "ip":
        addr = ipaddress.ip_address(value)
        value = str(getattr(addr, "ipv4_mapped", None) or addr)
    else:
        raise ValueError("Missing quota identity")
    key = os.environ["CHAT_IDENTITY_HMAC_SECRET"].encode("utf-8")
    if len(key) < 32 or key.strip() != key:
        raise ValueError("Invalid identity secret")
    return hmac.new(key, (kind + ":" + value).encode(), hashlib.sha256).hexdigest(), kind


def today():
    return datetime.now(ZoneInfo("Asia/Ho_Chi_Minh")).date().isoformat()


def _connect():
    return pymysql.connect(
        host=os.getenv("CHAT_DB_HOST", "mysql"),
        user=os.getenv("CHAT_DB_USER", "foodchat"),
        password=os.environ["CHAT_DB_PASSWORD"],
        database=os.getenv("CHAT_DB_NAME", "fooddelivery"),
        ssl={"check_hostname": False}, connect_timeout=2, read_timeout=3,
        write_timeout=2, autocommit=False,
    )


def reserve(db, subject):
    identity, kind = subject_id(subject)
    personal = limit("USER_DAILY", 20) if kind == "user" else limit("GUEST_DAILY", 5)
    day = today()
    with db.cursor() as cur:
        db.begin()
        for scope, digest, maximum in (
            ("global", hashlib.sha256(b"global").hexdigest(), limit("GLOBAL_DAILY", 100)),
            (kind, identity, personal),
        ):
            key = (day, scope, digest)
            cur.execute("INSERT INTO chat_daily_quota (quota_day,subject_type,subject_hash) "
                        "VALUES (%s,%s,UNHEX(%s)) ON DUPLICATE KEY UPDATE used_count=used_count", key)
            where = " WHERE quota_day=%s AND subject_type=%s AND subject_hash=UNHEX(%s)"
            cur.execute("SELECT used_count FROM chat_daily_quota" + where + " FOR UPDATE", key)
            if cur.fetchone()[0] >= maximum:
                db.rollback()
                raise QuotaError(429, "Đã hết lượt tư vấn AI hôm nay. Vui lòng quay lại lúc 00:00 giờ Việt Nam.")
            cur.execute("UPDATE chat_daily_quota SET used_count=used_count+1" + where, key)
        cur.execute("DELETE FROM chat_daily_quota WHERE quota_day < DATE_SUB(%s, INTERVAL 29 DAY)", (day,))
        db.commit()


@contextmanager
def permit(subject):
    db = None
    try:
        try:
            db = _connect()
            with db.cursor() as cur:
                for slot in range(limit("CONCURRENCY", 3)):
                    cur.execute("SELECT GET_LOCK(%s,0)", (f"foodexpress_chat_slot_{slot}",))
                    if cur.fetchone()[0] == 1:
                        break
                else:
                    raise QuotaError(429, "Trợ lý AI đang bận. Vui lòng thử lại sau.")
            reserve(db, subject)
        except QuotaError:
            raise
        except Exception:
            raise QuotaError(503, "Tạm dừng tư vấn AI vì không xác minh được hạn mức.") from None
        yield
    finally:
        # No connection pool. Disconnect releases GET_LOCK and rolls back any uncommitted work.
        if db is not None and db.open:
            db.close()
