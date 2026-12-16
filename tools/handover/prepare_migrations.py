"""Check a team checkout without Git writes. Optionally export verified Flyway resources outside the repository."""
import argparse
import hashlib
from pathlib import Path

ROUTING = "V20261215_01__routing_quota.sql"
RECEIPTS = "V20261216_01__cod_checkout_receipts.sql"
EXPECTED = {
    RECEIPTS: "05016c150f891011e4552b4a77218df597f3b896c1ff816d12429cd4c574ef77",
    ROUTING: "297b4500f68fac8531aad54ede5659407094bdffa799e1bbc8307291c41a4a67",
    "V1__init.sql": "66150b5175a5259b2cfa5fd7a49996004b60eb2b59000c8a662fda9c81bb2171",
    "V20261026_01__seed_tai_khoan_demo.sql": "bd2bfb94f253268d927fac5912cb2db6c971fe37da776f0e21b330d42d560f4b",
    "V20261106_01__update_restaurant_approval_status.sql": "d4857e8652d324e959349965f27517d61d9563df04b3a3c09637bb0df004b6ff",
    "V20261107_01__seed_quan_demo_va_mon.sql": "bb820409a69617ec5d52112e05c5846305fb48ebfad83bf4c17280c7cd12b2cd",
    "V20261107_02__seed_phi_giao_hang.sql": "8cfd9dc61fc13f8e2cd2f64fa294ced1e7667f253fa340636e2a850dc88f3855",
    "V20261107_03__dong_bo_trang_thai_quan.sql": "dc2a74abef4c4d0438f33a4d619aa907863bc8e46a4b6221305239f31c2f7723",
    "V20261108_01__seed_dia_chi_demo.sql": "9d5a116352bf56ff5f596ddc9a7729ac0906d1b440e40b8daaef53fc1b2fdf05",
    "V20261125_01__enhance_user_item_interactions.sql": "2734f048c67e445bf892762f2c344cdb516c542bc7e6dc9b5a05c619a7f0c620",
    "V20261126_01__add_notification_event_key.sql": "d8a873954751c38b28acba2378933393dfe02b9fcdff4444944c3d843c26b6e8",
    "V20261202_01__enhance_demand_forecasts.sql": "8bd5df8ecaaf222841ae228669e2549427af237964fb9ce58bf2779507f1ee00",
    "V20261209_01__combo_trong_gio_va_don.sql": "9b1e8aade1ff521be3e5604366926d9afaedd40af4fbbc3351ef910461d18f5a",
    "V20261209_02__du_doan_thoi_gian_giao.sql": "005395ffa349354620ab26ad460bdaf9917b9936ce3842d763e3634b4bf51e97",
    "V20261213_01__chat_daily_quota.sql": "d2b18165eb449ff794f77cf90996c29cd6589a19249c3c09590faba4918192f9",
    "V2__seed_cuisines_restaurants.sql": "3061b17b7130437a896f1f9a759c7e8b77808cb4e6d5180f81fbd32055611e52",
    "V3__seed_restaurant_hours.sql": "57126fce20c4cc2c2a80d16d8bef4bb7b6d8a5288011728a87ddfc3b371c1d39"
}


def digest(data):
    return hashlib.sha256(data).hexdigest()


def prepare(source, *, legacy=False, v1=False):
    if legacy and v1:
        raise ValueError("Select one historical fixture only")
    actual = {p.name for p in source.rglob("*.sql")}
    if actual != set(EXPECTED) or len(list(source.rglob("*.sql"))) != len(EXPECTED):
        raise ValueError("Require all 17 migrations including routing quota and COD receipts, each exactly once")
    verified = {}
    for name, checksum in EXPECTED.items():
        path = source / name
        if path.is_symlink() or not path.is_file():
            raise ValueError(name)
        raw = path.read_bytes()
        lf = raw.replace(b"\r\n", b"\n")
        for candidate in (raw, lf, lf.replace(b"\n", b"\r\n")):
            if digest(candidate) == checksum:
                verified[name] = candidate
                break
        else:
            raise ValueError("Content mismatch: " + name)
    # Select a historical subset only after verifying every file in the current checkout.
    if legacy or v1:
        del verified[RECEIPTS]
    if legacy:
        del verified[ROUTING]
    return verified


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path)
    parser.add_argument("--export", type=Path, help="New private directory outside the checkout, for local development only")
    args = parser.parse_args()
    source = args.source.resolve(strict=True)
    verified = prepare(source)
    print("Verified migration bytes: 17/17")
    if args.export:
        target = args.export.resolve()
        for parent in [target, *target.parents]:
            if (parent / ".git").exists() or (parent / "SOURCE_MANIFEST.json").exists() or parent == source:
                raise ValueError("Use a private destination outside all checkouts")
        target.mkdir(mode=0o700, exist_ok=False)
        for name, raw in verified.items():
            with (target / name).open("xb") as stream:
                stream.write(raw)
        if any(digest((target / name).read_bytes()) != expected for name, expected in EXPECTED.items()):
            raise ValueError("Incomplete export. Do not run Flyway.")
        print("Private export verified: 17/17. Never commit this directory.")


if __name__ == "__main__":
    main()
