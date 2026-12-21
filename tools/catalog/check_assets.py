"""Offline validation of the Goal 3 catalog. No Docker, accounts or external requests."""
import argparse
from collections import Counter
from hashlib import sha256
from io import BytesIO
import json
from pathlib import Path
import re

HERE = Path(__file__).resolve().parent
PUBLIC = HERE.parents[1] / "web/public"
IMPORT = PUBLIC / "catalog/goal3"
PLACEHOLDER = "/demo-placeholder.svg"
STORES = json.loads((HERE / "catalog.json").read_text(encoding="utf-8"))
ART = json.loads((HERE / "assets.json").read_text(encoding="utf-8"))
# Frozen reference for names, IDs, ordering, prices, components, image URLs and handoff filenames.
CP1_SHA = "04c91da29cd9f9ebaf55d65197ac9fcac4e5db78d801ca212d2e17793d9b20a2"
ART_MAPPING_SHA = "4284a4513ddfc6594ba99114aaea8c0599fe71cb74d2f4225ae666f6b8d104e3"
CP2_SHA = "78e4159e88e6d2df66e3109b960ec2765ac52b81c9e026ceaaab44ad635f2706"
V1_MAPPING_SHA = "86e1e67a1bb95e9703f79d80eef5ad3c4a2b24292d0c8164fa4223ad3a87d0f6"
V1_ART_SHA = "62a0654e59341029ede8ff4f4b2edeb2cc0abdd93916d1d0adda93a2bbfe642a"
SPECS = {
    "logo": ("PNG", {"512x512", "1024x1024"}, None),
    "cover": ("WEBP", {"1600x600"}, 400_000),
    "item": ("WEBP", {"1200x900"}, 200_000),
    "front": ("WEBP", {"1200x800"}, 250_000),
}


def check(ok, detail):
    if not ok:
        raise ValueError(detail)


def inspect_file(path, kind=None):
    """Decode actual pixels before accepting new artwork. Original logo backgrounds are grandfathered."""
    try:
        from PIL import Image
    except ImportError as exc:
        raise ValueError("Pillow with WebP support is required to decode artwork") from exc
    check(path.is_file() and not path.is_symlink(), path.name)
    if kind:
        fmt, sizes, limit = SPECS[kind]
        check(limit is None or path.stat().st_size < limit, f"Byte limit: {path.name}")
    else:
        fmt = {".png": "PNG", ".webp": "WEBP"}[path.suffix]
    data = path.read_bytes()
    try:
        with Image.open(BytesIO(data), formats=[fmt]) as img:
            size = f"{img.width}x{img.height}"
            check(not kind or size in sizes, f"Dimensions: {path.name}")
            check(img.format == fmt and getattr(img, "n_frames", 1) == 1, f"Format: {path.name}")
            img.verify()
        with Image.open(BytesIO(data), formats=[fmt]) as img:
            img.load()
            check("exif" not in img.info and "xmp" not in img.info and not img.getexif(), f"EXIF: {path.name}")
            if kind == "logo":
                low, high = img.convert("RGBA").getchannel("A").getextrema()
                check(low == 0 and high > 0, f"Missing transparent background or empty logo: {path.name}")
    except (OSError, SyntaxError) as exc:
        raise ValueError(f"Invalid {fmt} file: {path.name}") from exc
    return {"pixels": size, "bytes": len(data), "sha256": sha256(data).hexdigest()}


def validate_catalog(stores, art, decode):
    # Validate both original fixtures first, then permit only V1 photo changes.
    cp2 = (HERE / "catalog.cp2.json").read_text(encoding="utf-8")
    check(sha256(cp2.encode()).hexdigest() == CP2_SHA, "CP2 fixture changed")
    frozen = json.loads(cp2)
    baseline = (HERE / "catalog.cp1.json").read_text(encoding="utf-8")
    check(sha256(baseline.encode()).hexdigest() == CP1_SHA, "CP1 fixture changed")
    original = json.loads(baseline)
    check(len(stores) == len({s["slug"] for s in stores}) == 9, "Store count or duplicate")
    check(len({s["cuisine"] for s in stores}) == 8, "Missing cuisine")
    expected, existing = set(), []
    check(b"<svg" in (PUBLIC / PLACEHOLDER[1:]).read_bytes(), "Placeholder missing")
    for s, old in zip(frozen, original, strict=True):
        slug = s["slug"]
        check(len(s["items"]) == len(old["items"]) and len(s["combos"]) == len(old["combos"]), slug)
        expected.add((slug, s["name"], "front"))
        for kind in ("logo", "cover"):
            if s[kind] == PLACEHOLDER or kind == "logo":
                expected.add((slug, s["name"], kind))
            if s[kind] != PLACEHOLDER:
                existing.append(s[kind])
        groups, names = set(), {}
        for item, ref in zip(s["items"], old["items"], strict=True):
            for key in ("group", "description"):
                value = item.get(key)
                check(isinstance(value, str) and value.strip() and
                      not re.search(r"[?\ufffd]|\b(demo|placeholder|mô phỏng|thực đơn)\b", value, re.I), item["name"])
                ref[key] = value
            groups.add(item["group"])
            names[item["referenceId"]] = item["name"]
            if item["image"] == PLACEHOLDER:
                expected.add((slug, item["name"], "item"))
            else:
                existing.append(item["image"])
        check(len(groups) >= 2, f"Missing groups: {slug}")
        for combo, ref in zip(s["combos"], old["combos"], strict=True):
            ref["name"] = " + ".join(names.get(c["item"], "") for c in ref["components"])
            existing.append(combo["image"])
        check(s == old, f"Unapproved catalog change or combo label: {slug}")
    check(len(set(existing)) == len(existing) == 32, "Expected 32 distinct existing assets")
    hashes = set()
    for url in existing:
        check(re.fullmatch(r"/catalog/[0-9a-f]{16}/[\w-]+\.(png|webp)", url), "Invalid asset path")
        path = PUBLIC / url[1:]
        digest = inspect_file(path)["sha256"] if decode else sha256(path.read_bytes()).hexdigest()
        check(url.split("/")[2] == digest[:16], "Existing asset changed " + url)
        hashes.add(digest)
    check(expected == {(a["slug"], a["name"], a["kind"]) for a in art}, "Manifest mismatch")
    by_slug = {s["slug"]: s for s in frozen}
    for a in art:
        kind, url = a["kind"], a["url"]
        check(url == "/catalog/goal3/" + a["filename"], "Unapproved asset URL")
        check(a["mime"] == ("image/png" if kind == "logo" else "image/webp"), "Wrong MIME")
        store = by_slug[a["slug"]]
        check(a["replacement"] is (kind == "logo" and store["logo"] != PLACEHOLDER), "Wrong logo role")
        if kind in ("logo", "cover"):
            store[kind] = url
        elif kind == "item":
            item = next(i for i in store["items"] if i["name"] == a["name"])
            item["image"] = url
    check(stores == frozen, "V1 catalog changed outside approved image mapping")
    return hashes


def validate(stores, art, *, directory=IMPORT, decode=False, incoming=False, require_approved=False):
    check(len({a["filename"] for a in art}) == len(art) == 67, "Asset filename conflict")
    check(Counter(a["kind"] for a in art) == {"logo": 9, "front": 9, "item": 42, "cover": 7}, "Asset count")
    for replacements, digest in [(False, ART_MAPPING_SHA), (True, V1_MAPPING_SHA)]:
        mapping = sorted((a["slug"], a["kind"], a["name"], a["filename"]) for a in art
                         if replacements or not a["replacement"])
        check(sha256(json.dumps(mapping).encode()).hexdigest() == digest, "Handoff filename changed")
    hashes = validate_catalog(stores, art, decode)
    if directory == IMPORT and not incoming:
        index = sorted((a["filename"], a["sha256"]) for a in art)
        check(sha256(json.dumps(index).encode()).hexdigest() == V1_ART_SHA, "V1 hash list changed")
    check(directory.is_dir() and not directory.is_symlink(), "Missing or linked import directory")
    actual = {p.name for p in directory.iterdir()} - {".gitkeep"}
    check(actual <= {a["filename"] for a in art}, "Unlisted file or case mismatch in import directory")
    results = {}
    for a in art:
        filename, kind = a["filename"], a["kind"]
        if incoming and filename not in actual:
            continue
        if not incoming:
            check(not require_approved or a["state"] == "APPROVED", f"Approval missing: {filename}")
            if a["state"] == "PENDING_ART":
                check(filename not in actual, f"Unreviewed file in public directory: {filename}")
                continue
            check(a["state"] in ("PENDING_REVIEW", "APPROVED") and
                  all(isinstance(a[k], str) and a[k].strip() for k in ("source", "rights")),
                  f"Missing source, rights or state: {filename}")
            check(filename in actual, f"Missing file: {filename}")
        path = directory / filename
        if incoming or directory != IMPORT or decode or require_approved:
            result = inspect_file(path, kind)
        else:
            # Fast checks only for the exact pinned byte set, even without Pillow.
            check(path.is_file() and not path.is_symlink(), filename)
            result = {"bytes": path.stat().st_size, "sha256": sha256(path.read_bytes()).hexdigest()}
        check(result["sha256"] not in hashes, f"Reused artwork: {filename}")
        hashes.add(result["sha256"])
        if not incoming:
            check(all(a[key] == v for key, v in result.items()), f"Manifest metadata mismatch: {filename}")
        results[filename] = result
    if incoming:
        check(results, "No matching artwork supplied")
    return results


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--decode", action="store_true", help="Fully decode all 32 original assets with Pillow")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--incoming", type=Path, help="Inspect a private batch and print measured fields without writing")
    mode.add_argument("--require-approved", action="store_true", help="Require all 67 new entries to be APPROVED")
    args = parser.parse_args()
    try:
        checks = validate(STORES, ART, directory=args.incoming or IMPORT, decode=args.decode,
                          incoming=args.incoming is not None, require_approved=args.require_approved)
    except (ValueError, OSError) as exc:
        raise SystemExit(f"Catalog STOP: {ascii(str(exc))}")
    if args.incoming:
        print(json.dumps(checks, indent=2))
        print(f"Incoming files checked: {len(checks)}/67. Approval and integration pending.")
    else:
        print("Catalog valid: 9/66/4, 32 originals, asset states", dict(Counter(a["state"] for a in ART)))
