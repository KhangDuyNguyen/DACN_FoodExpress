"""Pure synthetic snapshots. Run python -B -m unittest discover -s tools/routing."""
import json
import unittest
from pathlib import Path

from reconcile import Blocked, convert, private_path, unique_pairs


class ConversionTest(unittest.TestCase):
    def setUp(self):
        self.source = {
            "mode": "ledger", "frozen_utc": "2026-12-15T17:01:00Z",
            "complete": True, "daily_used": 2, "reservations": [
                {"customer_id": 4, "order_id": 8, "reserved_utc": "2026-12-15T16:59:59Z"},
                {"customer_id": 4, "order_id": 8, "reserved_utc": "2026-12-15T17:00:14Z"},
                {"customer_id": 5, "order_id": 9, "reserved_utc": "2026-12-15T17:00:00Z"},
            ]}
        self.inventory = {
            "database": "fixture", "observed_utc": "2026-12-15T17:01:16Z",
            "successes": 16, "failures": 0, "routing_crc": 833088205,
            "reconciled": 0, "latest_day": None, "slot_count": 4, "busy_slots": 0,
            "open_orders": 0, "daily": [], "orders": []}

    def test_order_survives_midnight_and_private_verify_is_exact(self):
        plan = convert(self.source, self.inventory, "fixture")
        self.assertEqual(plan["daily"], [["2026-12-16", 0, 2], ["2026-12-16", 4, 1], ["2026-12-16", 5, 1]])
        self.assertEqual(plan["orders"][0], [8, 2, "2026-12-15T17:00:14.000000Z"])
        self.inventory.update(daily=plan["daily"][::-1], orders=plan["orders"][::-1])
        self.assertEqual(plan, convert(self.source, self.inventory, "fixture", verify=True))
        with self.assertRaises(Blocked):
            convert(self.source, self.inventory, "fixture")
        self.inventory["orders"][0][1] += 1
        with self.assertRaises(Blocked):
            convert(self.source, self.inventory, "fixture", verify=True)

    def test_fresh_day_must_actually_follow_freeze(self):
        source = dict(self.source, mode="fresh_day", daily_used=0, reservations=[])
        with self.assertRaises(Blocked):
            convert(source, self.inventory, "fixture")
        source["frozen_utc"] = "2026-12-15T16:59:59Z"
        self.assertEqual(convert(source, self.inventory, "fixture")["daily"], [["2026-12-16", 0, 0]])

    def test_invalid_state_blocks_even_before_verification(self):
        for field, invalid in {
            "database": "other", "reconciled": 1, "latest_day": "2026-12-15", "successes": 15,
            "failures": 1, "routing_crc": 0, "busy_slots": 1, "slot_count": 3, "open_orders": 1,
            "observed_utc": "2026-12-15T17:01:14Z", "daily": [["2026-12-16", 0, 1]],
            "orders": [[1, 1, "2026-12-15T17:00:00Z"]]
        }.items():
            with self.subTest(field=field), self.assertRaises(Blocked):
                convert(self.source, {**self.inventory, field: invalid}, "fixture")

    def test_no_guessing_or_accepting_unsanitized_fields(self):
        for field, invalid in {"complete": False, "daily_used": 3, "mode": "estimate",
                               "unused": "unexpected", "frozen_utc": "2026-12-15 17:00:00"}.items():
            with self.subTest(field=field), self.assertRaises(Blocked):
                convert({**self.source, field: invalid}, self.inventory, "fixture")
        with self.assertRaises(Blocked):
            json.loads('{"mode":"fresh_day","mode":"ledger"}', object_pairs_hook=unique_pairs)
        with self.assertRaises(Blocked):
            private_path(Path(__file__))

    def test_ownership_timestamp_and_cooldown(self):
        for field, invalid in {"customer_id": 5, "reserved_utc": "2026-12-15T17:00:13.999999Z",
                               "order_id": False}.items():
            rows = self.source["reservations"].copy()
            rows[1] = {**rows[1], field: invalid}
            with self.subTest(field=field), self.assertRaises(Blocked):
                convert(dict(self.source, reservations=rows), self.inventory, "fixture")

    def test_daily_and_account_limit(self):
        for count, account in ((16, 42), (51, None)):
            rows = [{"customer_id": account or i, "order_id": i, "reserved_utc": "2026-12-15T17:00:00Z"}
                    for i in range(1, count + 1)]
            with self.subTest(count=count), self.assertRaises(Blocked):
                convert(dict(self.source, reservations=rows, daily_used=count), self.inventory, "fixture")

    def test_order_limit_across_days(self):
        rows = [{"customer_id": 1, "order_id": 1, "reserved_utc": f"2026-12-15T16:{i:02d}:00Z"}
                for i in range(11)]
        with self.assertRaises(Blocked):
            convert(dict(self.source, reservations=rows, daily_used=0), self.inventory, "fixture")


if __name__ == "__main__":
    unittest.main()
