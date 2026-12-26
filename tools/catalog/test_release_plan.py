"""Synthetic snapshots only. No account identifiers or credentials."""
from copy import deepcopy
import unittest

from release_plan import catalog, check_reports, decisions, fingerprint, targets


def make_snapshot(full=False):
    shops = catalog()
    owners = {s["slug"]: fingerprint(["binding", i]) for i, s in enumerate(shops)}
    snapshot = {"excluded": {str(i): fingerprint(["excluded", i]) for i in range(1, 16)},
                "owners": owners, "conflicts": 0, "rows": {}}
    ids = {name: i for i, name in enumerate(sorted({s["cuisine"] for s in shops}), 10)}
    snapshot["cuisineIds"] = ids
    snapshot["cuisineLinks"] = {s["slug"]: [ids[s["cuisine"]]] if full else []
                                for s in shops if full or s["referenceId"]}
    restaurants = {s["slug"]: 16+i for i, s in enumerate(shops)}
    for index, (key, spec) in enumerate(targets().items()):
        if not full and not spec["legacy"]:
            continue
        slug, kind, _ = key.split("/")
        rid = restaurants[slug]
        snapshot["rows"][key] = {
            "id": rid if kind == "restaurant" else spec["id"] or 1000+index,
            "restaurant": rid, "owner": owners[slug], "identity": spec["identity"],
            "content": spec["content"] if full else fingerprint(["previous", key]),
            "version": fingerprint([full, index]), "refs": int(spec["legacy"]),
        }
    return snapshot


class PlanTests(unittest.TestCase):
    def setUp(self):
        self.before, self.after = make_snapshot(), make_snapshot(True)
        self.baseline, self.receipt = fingerprint(self.before), fingerprint(self.after)

    def rollback(self, current):
        return decisions(self.before, current, self.baseline, self.after, self.receipt, True)

    def test_dry_run_preserves_legacy_identity_and_purity(self):
        plan = decisions(self.before, deepcopy(self.before), self.baseline)
        self.assertEqual((114, 66, 39), (len(plan), list(plan.values()).count("CREATE"),
                                       list(plan.values()).count("UPDATE")))
        self.assertEqual(self.baseline, fingerprint(self.before))
        self.assertEqual(set(range(137, 161)), {
            row["id"] for key, row in self.before["rows"].items() if "/item/" in key})
        self.assertEqual({1, 2, 3, 4}, {
            row["id"] for key, row in self.before["rows"].items() if "/combo/" in key})

    def test_rerun_needs_a_complete_approved_receipt(self):
        self.assertEqual({"KEEP"}, set(decisions(self.before, deepcopy(self.after),
            self.baseline, self.after, self.receipt).values()))
        for receipt, digest in [(None, None), (self.after, self.baseline)]:
            with self.assertRaises(ValueError):
                decisions(self.before, self.after, self.baseline, receipt, digest)
        with self.assertRaises(ValueError):
            decisions(self.before, self.before, self.baseline, rollback=True)

    def test_incomplete_evidence_and_extra_data(self):
        for field in ("owners", "rows", "excluded", "conflicts"):
            with self.subTest(field=field), self.assertRaises(ValueError):
                bad = deepcopy(self.before)
                del bad[field]
                decisions(bad, bad, fingerprint(bad))
        for key in ("bepviet/option_group/1", "micom/item/1", "micom/combo/1"):
            with self.subTest(key=key), self.assertRaises(ValueError):
                bad = deepcopy(self.before)
                del bad["rows"][key]
                decisions(bad, bad, fingerprint(bad))
        bad = dict(self.before, extra="not allowed")
        with self.assertRaises(ValueError):
            decisions(bad, bad, fingerprint(bad))
        with self.assertRaises((ValueError, KeyError)):
            check_reports({}, {})

    def test_duplicate_or_unapproved_owner(self):
        bad = deepcopy(self.before)
        bad["conflicts"] = 1
        with self.assertRaises(ValueError):
            decisions(bad, bad, fingerprint(bad))
        bad = deepcopy(self.before)
        bad["owners"]["burger"] = bad["owners"]["micom"]
        with self.assertRaises(ValueError):
            decisions(bad, bad, fingerprint(bad))
        for field, value in [("owner", self.before["owners"]["micom"]), ("restaurant", 17),
                             ("id", 139), ("identity", "a"*64), ("refs", -1)]:
            with self.subTest(field=field), self.assertRaises(ValueError):
                bad = deepcopy(self.before)
                bad["rows"]["bepviet/item/1"][field] = value
                decisions(bad, bad, fingerprint(bad))

    def test_rejected_or_conflicting_ids_never_reused(self):
        for conflict in (1, 15, 16, 17):
            bad = deepcopy(self.after)
            for key, row in bad["rows"].items():
                if key.startswith("burger/"):
                    row["restaurant"] = conflict
            bad["rows"]["burger/restaurant/1"]["id"] = conflict
            with self.subTest(conflict=conflict), self.assertRaises(ValueError):
                decisions(self.before, bad, self.baseline, bad, fingerprint(bad))

    def test_compare_and_swap_drift_at_both_gates(self):
        for field in ("version", "content"):
            current = deepcopy(self.before)
            current["rows"]["micom/category/2"][field] = "a"*64
            with self.assertRaises(ValueError):
                decisions(self.before, current, self.baseline)
            current = deepcopy(self.after)
            current["rows"]["micom/category/2"][field] = "a"*64
            with self.assertRaises(ValueError):
                decisions(self.before, current, self.baseline, self.after, self.receipt)
            rollback = self.rollback(current)
            self.assertEqual("HOLD_DRIFT", rollback["micom/item/1"])
            self.assertEqual("RESTORE_FIELDS", rollback["bepviet/item/1"])

    def test_rollback_is_selective_and_never_deletes(self):
        plan = self.rollback(deepcopy(self.after))
        self.assertEqual("REVIEW_RETIRE", plan["burger/item/1"])
        self.assertEqual("RESTORE_FIELDS", plan["bepviet/combo/1"])
        self.after["rows"]["burger/item/1"]["refs"] = 1
        self.receipt = fingerprint(self.after)
        plan = self.rollback(deepcopy(self.after))
        self.assertEqual("PRESERVE_REFERENCED", plan["burger/restaurant/1"])
        self.assertEqual("REVIEW_RETIRE", plan["bephan/restaurant/1"])
        current = deepcopy(self.after)
        current["rows"]["sushi/item/1"]["refs"] = 2
        self.assertEqual("HOLD_DRIFT", self.rollback(current)["sushi/restaurant/1"])

    def test_missing_observation_wrong_type_or_duplicate_link_is_not_an_empty_list(self):
        for links in (None, [999], [True], [1, 1], []):
            with self.subTest(links=links), self.assertRaises(ValueError):
                source = deepcopy(self.after)
                source["cuisineLinks"]["bepviet"] = links
                decisions(self.before, source, self.baseline, source, fingerprint(source))
        for key in ("cuisineIds", "cuisineLinks"):
            source = deepcopy(self.before)
            del source[key]
            with self.assertRaises(ValueError):
                decisions(source, source, fingerprint(source))

    def test_cuisine_add_only_when_confirmed_absent(self):
        plan = decisions(self.before, self.before, self.baseline)
        self.assertEqual(9, list(plan.values()).count("ADD_LINK"))
        self.assertEqual("REVIEW_LINK", self.rollback(self.after)["bepviet/cuisine/1"])
        linked = deepcopy(self.before)
        linked["cuisineLinks"]["bepviet"] = self.after["cuisineLinks"]["bepviet"]
        with self.assertRaises(ValueError):
            decisions(self.before, linked, self.baseline)
        self.assertEqual("KEEP", decisions(linked, linked, fingerprint(linked))["bepviet/cuisine/1"])
        undo = decisions(linked, self.after, fingerprint(linked), self.after, self.receipt, True)
        self.assertEqual("KEEP", undo["bepviet/cuisine/1"])
        self.assertEqual("REVIEW_LINK", undo["micom/cuisine/1"])

    def test_cuisine_registry_changed_between_snapshots(self):
        bad = deepcopy(self.after)
        bad["cuisineIds"]["Món Việt"] = 455
        for slug in ("bepviet", "micom"):
            bad["cuisineLinks"][slug] = [455]
        with self.assertRaises(ValueError):
            decisions(self.before, bad, self.baseline, bad, fingerprint(bad))

    def test_rollback_blocks_excluded_or_owner_drift(self):
        for field, key in [("owners", "sushi"), ("excluded", "1")]:
            current = deepcopy(self.after)
            current[field][key] = "c"*64
            with self.assertRaises(ValueError):
                self.rollback(current)


if __name__ == "__main__":
    unittest.main()
