"""Offline first-cutover planner. No DB connection, mutation, activation or provider access."""
import argparse
from collections import Counter
from datetime import datetime, timedelta, timezone
import json
import os
from pathlib import Path
import re
import sys

# VN has UTC+07 without DST in the supported release interval. MySQL timestamps are UTC.
VN = timezone(timedelta(hours=7))
REPO = Path(__file__).resolve().parents[2]


class Blocked(Exception):
    pass


def require(ok, reason):
    if not ok:
        raise Blocked(reason)


def timestamp(value):
    require(isinstance(value, str) and re.fullmatch(
        r"[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}(?:[.][0-9]{1,6})?Z", value
    ), "UTC timestamp required")
    return datetime.fromisoformat(value[:-1] + "+00:00")


def unique_pairs(items):
    require(len(items) == len(dict(items)), "duplicate field")
    return dict(items)


def convert(source, inventory, database, verify=False):
    """Validate a private export. Never derive a per-customer number from the global total."""
    require(set(source) == {"mode", "frozen_utc", "complete", "daily_used", "reservations"},
            "invalid evidence fields")
    require(source["complete"] is True, "missing freeze or ledger evidence")
    require(set(inventory) == {"database", "observed_utc", "successes", "failures", "routing_crc",
            "reconciled", "latest_day", "slot_count", "busy_slots", "open_orders", "daily", "orders"},
            "invalid inventory fields")
    require(database and inventory["database"] == database, "database mismatch")
    for field, expected in {"successes": 16, "failures": 0, "routing_crc": 833088205,
                            "reconciled": 0, "slot_count": 4, "busy_slots": 0, "open_orders": 0}.items():
        require(type(inventory[field]) is int and inventory[field] == expected, "check " + field)
    require(inventory["latest_day"] is None, "existing history requires manual reconciliation")
    observed = timestamp(inventory["observed_utc"])
    freeze = timestamp(source["frozen_utc"])
    require(observed - freeze >= timedelta(seconds=15), "wait for all outstanding leases")
    day = observed.astimezone(VN).date()
    rows = source["reservations"]
    require(type(rows) is list and type(source["daily_used"]) is int, "ledger format")
    if source["mode"] == "fresh_day":
        require(freeze.astimezone(VN).date() < day and not rows, "fresh day not proven")
    else:
        require(source["mode"] == "ledger" and freeze.astimezone(VN).date() == day,
                "invalid mode or day changed")
    customers = Counter()
    counts = Counter()
    owners = {}
    last = {}
    for row in rows:
        require(set(row) == {"customer_id", "order_id", "reserved_utc"}, "reservation fields")
        customer, order = row["customer_id"], row["order_id"]
        require(all(type(n) is int and 0 < n < 2 ** 63 for n in (customer, order)), "invalid ID")
        at = timestamp(row["reserved_utc"])
        require(at <= freeze, "debit after freeze")
        require(owners.setdefault(order, customer) == customer, "owner mismatch")
        require(order not in last or at - last[order] >= timedelta(seconds=15),
                "order history out of sequence or cooldown violation")
        counts[order] += 1
        last[order] = at
        if at.astimezone(VN).date() == day:
            customers[customer] += 1
        require(counts[order] <= 10 and customers[customer] <= 15, "historical limit exceeded")
    total = sum(customers.values())
    require(total == source["daily_used"] and total <= 50 and len(counts) <= 4096,
            "daily count mismatch or cap exceeded")
    daily = [[day.isoformat(), 0, total]]
    daily.extend([day.isoformat(), c, n] for c, n in sorted(customers.items()))
    orders = [[o, counts[o], last[o].strftime("%Y-%m-%dT%H:%M:%S.%fZ")] for o in sorted(counts)]
    for key, wanted in (("daily", daily), ("orders", orders)):
        current = inventory[key]
        require(type(current) is list, "invalid table export")
        # Compare JSON rather than Python equality to reject true/1 and float/int ambiguity.
        require(json.dumps(sorted(current)) == json.dumps(wanted if verify else []),
                "existing or mismatched " + key + " rows")
    return {"database": database, "day_vn": day.isoformat(), "daily": daily, "orders": orders}


def private_path(path):
    full = path.resolve()
    require(not full.is_relative_to(REPO), "use private path outside repository")
    return full


def load(path):
    return json.loads(private_path(path).read_text(encoding="utf-8"), object_pairs_hook=unique_pairs)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--database", required=True)
    parser.add_argument("--source", required=True, type=Path)
    parser.add_argument("--inventory", required=True, type=Path)
    output = parser.add_mutually_exclusive_group(required=True)
    output.add_argument("--plan", type=Path)
    output.add_argument("--verify", action="store_true")
    args = parser.parse_args()
    try:
        result = convert(load(args.source), load(args.inventory), args.database, args.verify)
        if args.plan:
            path = private_path(args.plan)
            with os.fdopen(os.open(path, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600), "w", encoding="utf-8") as stream:
                json.dump(result, stream, indent=2)
                stream.write("\n")
        print("OFFLINE MATCH, guard stays closed; day", result["day_vn"],
              "daily reservations", result["daily"][0][2], "orders", len(result["orders"]))
        return 0
    except Blocked as error:
        print("BLOCKED", str(error), file=sys.stderr)
    except (OSError, ValueError, TypeError, KeyError, OverflowError):
        print("BLOCKED invalid input or private file access", file=sys.stderr)
    return 1


if __name__ == "__main__":
    sys.exit(main())
