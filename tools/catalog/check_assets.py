"""Offline validation of local catalog and asset handoff, no accounts or Docker needed."""
from collections import Counter
from hashlib import sha256
from pathlib import Path
import json
import re
import struct

HERE = Path(__file__).resolve().parent
PUBLIC = HERE.parents[1] / "web/public"
PLACEHOLDER = "/demo-placeholder.svg"
STORES = json.loads((HERE / "catalog.json").read_text(encoding="utf-8"))
ART = json.loads((HERE / "assets.json").read_text(encoding="utf-8"))


def check(ok, detail):
    if not ok:
        raise ValueError(detail)


def inspect_file(path):
    data = path.read_bytes()
    if data.startswith(b"\x89PNG\r\n\x1a\n") and path.suffix == ".png":
        width, height = struct.unpack(">II", data[16:24])
    elif data[8:12] == b"WEBP" and data[:4] == b"RIFF" and path.suffix == ".webp":
        if data[12:16] == b"VP8X":
            width, height = [int.from_bytes(data[i:i+3], "little") + 1 for i in (24, 27)]
        elif data[12:16] == b"VP8L":
            value = int.from_bytes(data[21:25], "little")
            width, height = (value & 16383) + 1, ((value >> 14) & 16383) + 1
        elif data[12:16] == b"VP8 ":
            width, height = [n & 16383 for n in struct.unpack("<HH", data[26:30])]
        else:
            raise ValueError(path.name)
    else:
        raise ValueError(path.name)
    return f"{width}x{height}", len(data), sha256(data).hexdigest()


def validate(stores, art):
    check(len(stores) == len({s["slug"] for s in stores}) == 9, "Store count or duplicate")
    check(len({s["cuisine"] for s in stores}) == 8, "Missing cuisine")
    check(len({a["filename"] for a in art}) == len(art) == 65, "Asset filename conflict")
    check(Counter(a["kind"] for a in art) == {"logo": 7, "front": 9, "item": 42, "cover": 7}, "Asset count")
    expected, existing = set(), []
    check(b"<svg" in (PUBLIC / PLACEHOLDER[1:]).read_bytes(), "Placeholder missing")
    for s in stores:
        slug = s["slug"]
        check(re.fullmatch("[a-z0-9]+", slug), "Invalid slug")
        old = s["referenceId"] is not None
        check(len(s["items"]) == len({i["name"] for i in s["items"]}) == (12 if old else 6), slug)
        check(len(s["combos"]) == (2 if old else 0), slug)
        expected.add((slug, s["name"], "front"))
        ids = {i["referenceId"] for i in s["items"]}
        if old:
            check(len(ids) == 12 and None not in ids, "Existing IDs missing")
        for kind in ("logo", "cover"):
            if old:
                existing.append(s[kind])
            else:
                check(s[kind] == PLACEHOLDER, slug)
                expected.add((slug, s["name"], kind))
        for item in s["items"] + s["combos"]:
            check(item["price"] > 0 and item["description"].strip(), item["name"])
            if old:
                existing.append(item["image"])
            else:
                check(item["image"] == PLACEHOLDER, slug)
                expected.add((slug, item["name"], "item"))
        for c in s["combos"]:
            check(len(c["components"]) == 2, c["name"])
            check(all(i["item"] in ids and i["quantity"] == 1 for i in c["components"]), "Combo mismatch")
    check(len(set(existing)) == len(existing) == 32, "Expected 32 distinct existing assets")
    for url in existing:
        check(re.fullmatch(r"/catalog/[0-9a-f]{16}/[\w-]+\.(png|webp)", url), "Invalid asset path")
        _, _, digest = inspect_file(PUBLIC / url[1:])
        check(url.split("/")[2] == digest[:16], "Existing asset changed " + url)
    check(expected == {(a["slug"], a["name"], a["kind"]) for a in art}, "Manifest mismatch")
    for a in art:
        filename, kind = a["filename"], a["kind"]
        check(re.fullmatch(r"[a-z0-9-]+\.(png|webp)", filename) and filename.startswith(a["slug"]+"-"), filename)
        if a["state"] == "PENDING_ART":
            continue
        check(a["state"] in ("PENDING_REVIEW", "APPROVED") and a["source"] and a["rights"], filename)
        size, length, digest = inspect_file(PUBLIC / "catalog/goal3" / filename)
        check((size, length, digest) == (a["pixels"], a["bytes"], a["sha256"]), filename)
        if kind == "logo":
            check(size in ("512x512", "1024x1024") and filename.endswith(".png"), filename)
        else:
            required, kb = {"cover": ("1600x600", 400), "item": ("1200x900", 200), "front": ("1200x800", 250)}[kind]
            check(size == required and length < kb * 1000 and filename.endswith(".webp"), filename)


if __name__ == "__main__":
    validate(STORES, ART)
    print("Catalog valid: 9/66/4, 32 original image paths, asset states", dict(Counter(a["state"] for a in ART)))
