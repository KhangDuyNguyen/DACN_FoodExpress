import copy
import unittest

from check_assets import ART, STORES, validate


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


if __name__ == "__main__":
    unittest.main()
