"""Offline V1 catalog comparison. No DB client, network, account data or SQL generation."""
import argparse
from collections import Counter
from hashlib import sha256
import json
from pathlib import Path
import re

HERE = Path(__file__).resolve().parent
EVIDENCE = HERE.parents[1] / "reports/goal3/v1"


def check(ok, message):
    if not ok:
        raise ValueError(message)


def load(path):
    def unique(pairs):
        result = {}
        for key, value in pairs:
            check(key not in result, "duplicate JSON field")
            result[key] = value
        return result

    return json.loads(path.read_text(encoding="utf-8-sig"), object_pairs_hook=unique)


def fingerprint(value):
    payload = json.dumps(value, sort_keys=True, ensure_ascii=False, separators=(",", ":"), allow_nan=False)
    return sha256(payload.encode()).hexdigest()


def token(value):
    return isinstance(value, str) and bool(re.fullmatch("[a-f0-9]{64}", value))


def catalog():
    path = HERE / "catalog.json"
    text = path.read_text(encoding="utf-8")
    check(sha256(text.encode()).hexdigest() == "d2c1d2e782dc01462066e00b6bdb9c0c7019bfd16ba9833b7b11c5a057c0f35d",
          "reviewed V1 catalog changed")
    return load(path)


def check_reports(baseline, vps):
    """Only corroborate the original snapshot. These summaries are insufficient for a write."""
    stores = catalog()[:2]
    check(sorted(vps["stores"]) == [["APPROVED", "OPEN", "2"], ["REJECTED", "OPEN", "15"]],
          "unexpected restaurant population")
    check(not baseline["demoConflict"] and not vps["demoIdentifiers"], "identifier collision")
    check(sorted(baseline["approved"]) == [[str(r["referenceId"]), "APPROVED", "OPEN", "12", "4", "2"]
                                         for r in stores], "restaurant summary drift")
    menu, combos = [], []
    for r in stores:
        rid = str(r["referenceId"])
        for item in r["items"]:
            menu.append([rid, str(item["referenceId"]), str(item["price"]), "1",
                         *(sha256(item[k].encode()).hexdigest()[:12] for k in ("name", "image"))])
        for combo in r["combos"]:
            combos.append([str(combo["referenceId"]), rid, str(combo["price"])])
    check(sorted(menu) == sorted(baseline["menu"]), "legacy item drift")
    check(sorted(combos) == sorted(baseline["combo"]), "legacy combo drift")


def check_crosscheck(data):
    """Pin historical membership, aggregate ownership checks and toppings."""
    check(sorted(data["owners"]) == [[str(i), "APPROVED", "MERCHANT", "ACTIVE", "1", "1"]
                                    for i in (16, 17)], "unapproved original owner")
    check(sorted(data["excluded"]) == sorted([[str(i)] for i in range(1, 16)]), "excluded ID drift")
    parts, groups = [], []
    for shop in catalog()[:2]:
        for combo in shop["combos"]:
            parts.extend([str(combo["referenceId"]), str(part["item"]), str(part["quantity"])]
                         for part in combo["components"])
        for n, group in enumerate(dict.fromkeys(i["group"] for i in shop["items"])):
            members = ",".join(str(i["referenceId"]) for i in shop["items"] if i["group"] == group)
            groups.append([str(shop["referenceId"]), str(50 + len(groups)), str(n), members])
    check(sorted(data["components"]) == sorted(parts), "combo component or quantity drift")
    check(sorted(data["categories"]) == sorted(groups), "category membership drift")
    check(sorted(data["topping"]) == [["138", "0", "1", "0", price, "1", sha256(name.encode()).hexdigest()[:12]]
                                      for price, name in [("5000", "Thêm rau"), ("7000", "Thêm trứng")]],
          "legacy topping drift")


def check_cuisine_report(data):
    check(sorted(data["cuisine_count"]) == [["16", "0"], ["17", "0"]] and data["links"] == [],
          "historical links differ")
    check(data["restaurant_duplicate_flags"] == [["0"]], "name collision")
    check(data["optionGroups"] == [["2", "0", "1", "0", sha256("Thêm phần".encode()).hexdigest()[:12]]],
          "historical topping group differs")
    ids = {name: int(cid) for cid, name in data["cuisines"]}
    check(len(data["cuisines"]) == 8 and set(ids) == {s["cuisine"] for s in catalog()}
          and len(set(ids.values())) == 8 and ids["Món Việt"] == 1, "historical cuisines differ")
    return ids


def targets():
    """Each logical key has invariant facts and an exact desired field projection."""
    rows = {}

    def add(kind, n, ref, immutable, desired):
        key = f"{slug}/{kind}/{n}"
        rows[key] = {"legacy": legacy, "id": ref, "identity": fingerprint([key, immutable]),
                     "content": fingerprint(desired)}

    for shop in catalog():
        slug = shop["slug"]
        legacy = shop["referenceId"] is not None
        add("restaurant", 1, shop["referenceId"], [shop["cover"], "APPROVED", "OPEN"],
            [shop["name"], shop["logo"]])
        groups = list(dict.fromkeys(i["group"] for i in shop["items"]))
        for n, group in enumerate(groups, 1):
            category_id = 49 + 4 * (shop["referenceId"] - 16) + n if legacy else None
            add("category", n, category_id, ["active"], [group, n-1])
        for n, item in enumerate(shop["items"], 1):
            add("item", n, item["referenceId"], [item["name"], item["price"], item["image"], "available"],
                [item["description"], groups.index(item["group"])+1, n-1])
        if slug == "bepviet":
            add("option_group", 1, 2, [138, "Thêm phần", False, [["Thêm rau", 5000], ["Thêm trứng", 7000]]],
                [0, 2])
        for n, combo in enumerate(shop["combos"], 1):
            parts = sorted([i["item"], i["quantity"]] for i in combo["components"])
            add("combo", n, combo["referenceId"], [combo["price"], combo["image"], parts, "available"],
                [combo["name"], combo["description"]])
    return rows


def validate(snapshot, full, *, check_content=True):
    spec = targets()
    expected = {k for k, v in spec.items() if full or v["legacy"]}
    check(set(snapshot) == {"owners", "excluded", "conflicts", "rows", "cuisineIds", "cuisineLinks"},
          "missing or extraneous snapshot data")
    check(type(snapshot["conflicts"]) is int and snapshot["conflicts"] == 0, "duplicate or ambiguous mapping")
    excluded = snapshot["excluded"]
    check(isinstance(excluded, dict) and set(excluded) == {str(i) for i in range(1, 16)}
          and all(token(v) for v in excluded.values()), "require all 15 excluded identities")
    owners = snapshot["owners"]
    check(isinstance(owners, dict) and set(owners) == {r["slug"] for r in catalog()}
          and all(token(x) for x in owners.values()) and len(set(owners.values())) == 9,
          "require distinct reviewed owner bindings")
    cuisines, links = snapshot["cuisineIds"], snapshot["cuisineLinks"]
    shops = catalog()
    check(isinstance(cuisines, dict) and set(cuisines) == {s["cuisine"] for s in shops}
          and all(type(i) is int and i > 0 for i in cuisines.values()) and len(set(cuisines.values())) == 8,
          "require eight unique reviewed cuisine bindings")
    required = {s["slug"]: cuisines[s["cuisine"]] for s in shops if full or s["referenceId"]}
    check(isinstance(links, dict) and set(links) == set(required), "missing cuisine observations")
    for slug, cid in required.items():
        observed = links[slug]
        check((not full and observed == []) or
              (observed == [cid] and type(observed[0]) is int), "unexpected cuisine link")
    rows = snapshot["rows"]
    check(isinstance(rows, dict) and set(rows) == expected, "incomplete or unknown row set")
    used = set()
    for key, row in rows.items():
        slug, kind, _ = key.split("/")
        target = spec[key]
        check(set(row) == {"id", "restaurant", "owner", "identity", "content", "version", "refs"},
              "incomplete row")
        check(all(type(row[k]) is int and row[k] > 0 for k in ("id", "restaurant"))
              and type(row["refs"]) is int and row["refs"] >= 0, "invalid numeric field")
        check((kind, row["id"]) not in used, "duplicate target ID")
        used.add((kind, row["id"]))
        check(row["owner"] == owners[slug] and row["restaurant"] == rows[slug + "/restaurant/1"]["id"]
              and row["restaurant"] > 15, "ownership mismatch or excluded restaurant")
        check(target["id"] is None or target["id"] == row["id"], "legacy ID changed")
        check(row["identity"] == target["identity"], "invariant mismatch")
        check(token(row["content"]) and token(row["version"]), "invalid content or version fingerprint")
        if full and check_content:
            check(row["content"] == target["content"], "receipt differs from V1")


def decisions(before, current, approved_sha, receipt=None, receipt_sha=None, rollback=False):
    validate(before, False)
    check(fingerprint(before) == approved_sha, "baseline fingerprint mismatch")
    if receipt is None:
        check(not rollback and receipt_sha is None, "verified receipt required")
        validate(current, False)
        check(current == before, "drift since preflight")
        plan = {key: ("CREATE" if key not in before["rows"] else
                      "KEEP" if before["rows"][key]["content"] == spec["content"] else "UPDATE")
                for key, spec in targets().items()}
        for shop in catalog():
            slug = shop["slug"]
            plan[slug + "/cuisine/1"] = "KEEP" if before["cuisineLinks"].get(slug) else "ADD_LINK"
        return plan

    validate(receipt, True)
    check(fingerprint(receipt) == receipt_sha, "receipt fingerprint mismatch")
    validate(current, True, check_content=not rollback)
    for field in ("excluded", "owners", "cuisineIds"):
        check(before[field] == receipt[field] == current[field], "owner or excluded record changed")
    for key, row in before["rows"].items():
        check(receipt["rows"][key]["id"] == row["id"], "receipt remapped existing record")
    if not rollback:
        check(receipt == current, "drift since release")
        return {key: "KEEP" for key in [*targets(), *(s + "/cuisine/1" for s in receipt["cuisineLinks"])]}

    held = {}
    for key, row in receipt["rows"].items():
        slug = key.split("/")[0]
        if row != current["rows"][key]:
            held[slug] = "HOLD_DRIFT"
        elif key not in before["rows"] and row["refs"]:
            held.setdefault(slug, "PRESERVE_REFERENCED")
    plan = {}
    for key in reversed(targets()):
        if key.endswith("/restaurant/1"):
            slug = key.split("/")[0]
            link = "KEEP" if before["cuisineLinks"].get(slug) else "REVIEW_LINK"
            plan[slug + "/cuisine/1"] = held.get(slug, link)
        prior = before["rows"].get(key)
        if not prior:
            action = "REVIEW_RETIRE"
        elif prior["content"] == receipt["rows"][key]["content"]:
            action = "KEEP"
        else:
            action = "RESTORE_FIELDS"
        plan[key] = held.get(key.split("/")[0], action)
    return plan


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--reports", type=Path, default=EVIDENCE)
    parser.add_argument("--before", type=Path)
    parser.add_argument("--current", type=Path)
    parser.add_argument("--approved-sha")
    parser.add_argument("--receipt", type=Path)
    parser.add_argument("--receipt-sha")
    parser.add_argument("--rollback", action="store_true")
    args = parser.parse_args()
    try:
        check_reports(load(args.reports / "catalog-baseline.json"), load(args.reports / "vps-readonly.json"))
        check_crosscheck(load(args.reports / "catalog-crosscheck.json"))
        cuisines = check_cuisine_report(load(args.reports / "catalog-verify.json"))
        print("Historical summaries matched 2 restaurants, 8 groups, 24 items, 4 combos, toppings and 15 excluded IDs.")
        if not (args.before and args.current and args.approved_sha):
            raise SystemExit("BLOCKED: missing reviewed full preflight metadata or current snapshot")
        baseline = load(args.before)
        check(baseline["cuisineIds"] == cuisines and baseline["cuisineLinks"] == {"bepviet": [], "micom": []},
              "cuisine changes require another reviewed baseline")
        actions = decisions(baseline, load(args.current), args.approved_sha,
                            load(args.receipt) if args.receipt else None, args.receipt_sha, args.rollback)
    except (ValueError, KeyError, TypeError, OSError, RecursionError):
        raise SystemExit("BLOCKED: malformed, incomplete, unapproved or conflicting metadata") from None
    print(json.dumps({"offlineOnly": True, "actions": actions, "counts": Counter(actions.values())}, indent=2))
    if any(action.startswith(("HOLD", "PRESERVE", "REVIEW")) for action in actions.values()):
        raise SystemExit("BLOCKED: review affected records independently. No changes performed.")


if __name__ == "__main__":
    main()
