import copy
import json
import unittest

from importlib.util import find_spec
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

from check_assets import ART, PUBLIC, SPECS, STORES, inspect_file, validate


class CatalogTests(unittest.TestCase):
    def setUp(self):
        self.stores = copy.deepcopy(STORES)
        self.art = copy.deepcopy(ART)

    def test_reference(self):
        validate(self.stores, self.art)

    def test_cross_store_combo_rejected(self):
        self.stores[0]["combos"][0]["components"][0]["item"] = self.stores[1]["items"][0]["referenceId"]
        with self.assertRaises(ValueError):
            validate(self.stores, self.art)

    def test_missing_asset_rejected(self):
        self.art.pop()
        with self.assertRaises(ValueError):
            validate(self.stores, self.art)

    def test_reused_item_rejected(self):
        self.stores[3]["items"][1] = self.stores[3]["items"][0]
        with self.assertRaises(ValueError):
            validate(self.stores, self.art)

    def test_unreviewed_rights_rejected(self):
        self.art[0].update(state="APPROVED", rights=None)
        with self.assertRaises(ValueError):
            validate(self.stores, self.art)

    def test_wrong_content_hash_rejected(self):
        self.stores[0]["items"][0]["image"] = "/catalog/0000000000000000/invalid.webp"
        with self.assertRaises((ValueError, FileNotFoundError)):
            validate(self.stores, self.art)


    def test_cp1_cp2_fixture_isolation(self):
        import local

        def profile(cp2, v1=False):
            local.select_fixture(cp2, v1)
            return (local.NAME, local.VOLUME, local.PORT, local.PRIVATE, local.DB_ENV,
                    local.ID, local.LABEL, local.CATALOG)
        cp1 = profile(False)
        cp2 = profile(True)
        self.assertTrue(all(a != b for a, b in zip(cp1, cp2)))
        self.assertEqual(("13327", "13328"), (cp1[2], cp2[2]))
        self.assertEqual(("catalog.cp1.json", "catalog.cp2.json"), (cp1[-1].name, cp2[-1].name))
        v1 = profile(False, True)
        self.assertTrue(all(a != b and b != c and a != c for a, b, c in zip(cp1, cp2, v1)))
        self.assertEqual(("13329", "catalog.json"), (v1[2], v1[-1].name))
        self.assertEqual(cp1, profile(False))

    def test_v1_asset_identity(self):
        self.assertEqual(67, len(validate(self.stores, self.art)))
        self.assertEqual(2, sum(a["replacement"] for a in self.art))
        self.assertTrue(all(a["state"] == "APPROVED" for a in self.art))
        for field, invalid in (("url", "/elsewhere"), ("sha256", "0"*64), ("mime", "image/jpeg"),
                               ("replacement", True)):
            with self.subTest(field=field), self.assertRaises(ValueError):
                changed = copy.deepcopy(self.art)
                changed[0][field] = invalid
                validate(self.stores, changed)

    def test_v1_opaque_logo_rollback_requires_old_fixture(self):
        old = json.loads(Path(__file__).with_name("catalog.cp2.json").read_text(encoding="utf-8"))
        self.stores[0]["logo"] = old[0]["logo"]
        with self.assertRaisesRegex(ValueError, "image mapping"):
            validate(self.stores, self.art)

    def test_price_id_quantity_and_images_frozen(self):
        for key, value in (("price", 35001), ("referenceId", 999), ("image", self.stores[0]["items"][1]["image"])):
            with self.subTest(key=key), self.assertRaises(ValueError):
                stores = copy.deepcopy(self.stores)
                stores[0]["items"][0][key] = value
                validate(stores, self.art)
        self.stores[0]["combos"][0]["components"][0]["quantity"] = 2
        with self.assertRaises(ValueError):
            validate(self.stores, self.art)

    def test_same_store_combo_substitution_rejected(self):
        self.stores[0]["combos"][0]["components"][0]["item"] = 138
        with self.assertRaises(ValueError):
            validate(self.stores, self.art)

    def test_combo_name_must_match_components(self):
        self.stores[0]["combos"][0]["name"] = "Combo demo 1"
        with self.assertRaises(ValueError):
            validate(self.stores, self.art)

    def test_internal_copy_and_corruption_rejected(self):
        for key, bad in (("group", "Thực đơn"), ("description", "th?c ??n"), ("description", "Ảnh placeholder")):
            with self.subTest(key=key), self.assertRaises(ValueError):
                stores = copy.deepcopy(self.stores)
                stores[3]["items"][0][key] = bad
                validate(stores, self.art)

    def test_manifest_swap_within_store_rejected(self):
        a, b = self.art[2:4]
        a["filename"], b["filename"] = b["filename"], a["filename"]
        with self.assertRaises(ValueError):
            validate(self.stores, self.art)

    def test_public_placeholder_is_not_approval(self):
        for row in self.art:
            row["state"] = "PENDING_ART"
        with self.assertRaisesRegex(ValueError, "Approval missing"):
            validate(self.stores, self.art, require_approved=True)

    def test_unlisted_or_unreviewed_file_rejected(self):
        for row in self.art:
            row["state"] = "PENDING_ART"
        with TemporaryDirectory() as tmp:
            batch = Path(tmp)
            path = batch / self.art[0]["filename"]
            path.touch()
            with self.assertRaisesRegex(ValueError, "Unreviewed file"):
                validate(self.stores, self.art, directory=batch)
            path.with_suffix(".jpg").touch()
            with self.assertRaisesRegex(ValueError, "Unlisted file"):
                validate(self.stores, self.art, directory=batch, incoming=True)

    def test_batch_metadata_must_match_before_approval(self):
        for row in self.art:
            row["state"] = "PENDING_ART"
        # Exercise state transitions with synthetic metadata only. Actual pixel checks below.
        with TemporaryDirectory() as tmp, patch("check_assets.inspect_file") as inspect:
            batch = Path(tmp)
            a = self.art[0]
            (batch / a["filename"]).touch()
            fields = dict(pixels="1200x800", bytes=12345, sha256="f"*64)
            inspect.return_value = fields
            result = validate(self.stores, self.art, directory=batch, incoming=True)
            self.assertEqual({a["filename"]: fields}, result)
            self.assertEqual("PENDING_ART", a["state"])
            a.update(fields, state="PENDING_REVIEW", source="Owner", rights=" ")
            with self.assertRaisesRegex(ValueError, "Missing source"):
                validate(self.stores, self.art, directory=batch)
            a.update(rights="Permission on file")
            validate(self.stores, self.art, directory=batch)
            a.update(state="APPROVED", sha256="0"*64)
            with self.assertRaisesRegex(ValueError, "metadata mismatch"):
                validate(self.stores, self.art, directory=batch)

    def test_asset_limits(self):
        self.assertEqual(SPECS["front"], ("WEBP", {"1200x800"}, 250000))
        self.assertEqual(SPECS["cover"], ("WEBP", {"1600x600"}, 400000))
        self.assertEqual(SPECS["item"], ("WEBP", {"1200x900"}, 200000))
        self.assertEqual(SPECS["logo"], ("PNG", {"512x512", "1024x1024"}, None))


@unittest.skipUnless(find_spec("PIL"), "Install Pillow with WebP support for full pixel checks")
class DecoderTests(unittest.TestCase):
    def test_all_originals_decode(self):
        validate(STORES, ART, decode=True)

    def test_wrong_format_wrong_size_and_opaque_logo(self):
        old = json.loads(Path(__file__).with_name("catalog.cp2.json").read_text(encoding="utf-8"))
        logo = PUBLIC / old[0]["logo"][1:]
        inspect_file(PUBLIC / STORES[0]["logo"][1:], "logo")
        cover = PUBLIC / STORES[0]["cover"][1:]
        self.assertEqual(inspect_file(cover, "cover")["pixels"], "1600x600")
        with self.assertRaisesRegex(ValueError, "transparent"):
            inspect_file(logo, "logo")
        with self.assertRaisesRegex(ValueError, "Invalid WEBP"):
            inspect_file(logo, "item")
        with self.assertRaisesRegex(ValueError, "Dimensions"):
            inspect_file(cover, "front")

    def test_truncated_and_exact_size_limit_rejected(self):
        with TemporaryDirectory() as tmp:
            path = Path(tmp) / "sample.webp"
            path.write_bytes((PUBLIC / STORES[0]["cover"][1:]).read_bytes()[:40])
            with self.assertRaises(ValueError):
                inspect_file(path, "cover")
            path.write_bytes(bytes(200_000))
            with self.assertRaisesRegex(ValueError, "Byte limit"):
                inspect_file(path, "item")

    def test_exif_rejected(self):
        with patch("PIL.Image.Image.getexif", return_value={1: "test"}), self.assertRaisesRegex(ValueError, "EXIF"):
            inspect_file(PUBLIC / STORES[0]["cover"][1:], "cover")

    def test_incoming_wrong_or_reused_photo_rejected(self):
        with TemporaryDirectory() as tmp:
            batch = Path(tmp)
            filename = next(a["filename"] for a in ART if a["kind"] == "cover")
            (batch / filename).write_bytes((PUBLIC / STORES[0]["cover"][1:]).read_bytes())
            with self.assertRaisesRegex(ValueError, "Reused artwork"):
                validate(STORES, ART, directory=batch, incoming=True)


if __name__ == "__main__":
    unittest.main()
