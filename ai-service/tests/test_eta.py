import random

from fastapi.testclient import TestClient

from app.eta import heuristic_minutes, EtaFeatures
from app.main import app

client = TestClient(app)

ORDER = {"distanceKm": 3.0, "prepMinutes": 15, "itemCount": 2, "activeOrders": 1, "hour": 15, "weekday": 2}


def _history(n: int, actual, seed: int = 7) -> list[dict]:
    """Lich su gia lap: actual(row) -> so phut thuc te."""
    rnd = random.Random(seed)
    rows = []
    for _ in range(n):
        row = {
            "distanceKm": round(rnd.uniform(0.5, 8.0), 2),
            "prepMinutes": rnd.choice([10, 15, 20, 25]),
            "itemCount": rnd.randint(1, 6),
            "activeOrders": rnd.randint(0, 5),
            "hour": rnd.randint(7, 22),
            "weekday": rnd.randint(0, 6),
        }
        row["actualMinutes"] = actual(row, rnd)
        rows.append(row)
    return rows


def test_without_history_uses_prep_time_and_distance():
    res = client.post("/eta", json={"order": ORDER})
    assert res.status_code == 200
    data = res.json()
    # 15 chuan bi + 2 hang doi + 3 km o 20 km/h (9 phut) + 5 ban giao
    assert data["minutes"] == 31
    assert (data["lowMinutes"], data["highMinutes"]) == (26, 36)
    assert data["method"] == "HEURISTIC"
    assert data["trainingSize"] == 0
    assert data["maeMinutes"] is None
    assert "30 đơn" in data["methodLabel"]


def test_rush_hour_adds_five_minutes():
    lunch = client.post("/eta", json={"order": {**ORDER, "hour": 12}}).json()
    afternoon = client.post("/eta", json={"order": ORDER}).json()
    assert lunch["minutes"] - afternoon["minutes"] == 5


def test_too_little_history_still_uses_formula():
    history = _history(29, lambda r, rnd: 40.0)
    data = client.post("/eta", json={"order": ORDER, "history": history}).json()
    assert data["method"] == "HEURISTIC"
    assert data["trainingSize"] == 29


def test_learns_from_delivered_orders_when_better_than_formula():
    # Quan that cham hon cong thuc: 1 km mat 6 phut, moi mon them 1 phut, cuoi tuan them 8 phut
    def actual(r, rnd):
        return (10 + 6 * r["distanceKm"] + r["itemCount"] + 3 * r["activeOrders"]
                + (8 if r["weekday"] >= 5 else 0) + rnd.gauss(0, 2))

    history = _history(300, actual)
    near = client.post("/eta", json={"order": {**ORDER, "distanceKm": 1.0}, "history": history}).json()
    far = client.post("/eta", json={"order": {**ORDER, "distanceKm": 7.0}, "history": history}).json()
    weekend = client.post("/eta", json={"order": {**ORDER, "distanceKm": 1.0, "weekday": 6}, "history": history}).json()

    assert near["method"] == "RIDGE"
    assert near["modelVersion"] == "eta-ridge-v1"
    assert near["trainingSize"] == 300
    assert near["maeMinutes"] < near["heuristicMaeMinutes"]
    assert near["maeMinutes"] < 3
    # 6 km xa hon ~ 36 phut, cuoi tuan ~ 8 phut
    assert 30 <= far["minutes"] - near["minutes"] <= 42
    assert 5 <= weekend["minutes"] - near["minutes"] <= 11
    assert near["highMinutes"] - near["minutes"] == 5  # sai so nho thi khoang toi thieu 5 phut


def test_model_learns_rush_hour_delay():
    # Gio cao diem thuc te cham them 12 phut (cong thuc chi cong 5 phut)
    def actual(r, rnd):
        rush = 11 <= r["hour"] <= 12 or 17 <= r["hour"] <= 19
        return 12 + 4 * r["distanceKm"] + (12 if rush else 0) + rnd.gauss(0, 2)

    history = _history(300, actual)
    calm = client.post("/eta", json={"order": {**ORDER, "hour": 15}, "history": history}).json()
    lunch = client.post("/eta", json={"order": {**ORDER, "hour": 12}, "history": history}).json()

    assert calm["method"] == "RIDGE"
    assert 9 <= lunch["minutes"] - calm["minutes"] <= 15


def test_keeps_formula_when_it_is_already_more_accurate():
    def actual(r, rnd):
        return heuristic_minutes(EtaFeatures(**r)) + rnd.choice([-0.5, 0.5])

    history = _history(120, actual)
    data = client.post("/eta", json={"order": ORDER, "history": history}).json()
    assert data["method"] == "HEURISTIC"
    assert data["minutes"] == 31
    assert data["heuristicMaeMinutes"] == 0.5
    assert "chính xác hơn mô hình" in data["methodLabel"]


def test_noisy_history_gives_wider_range():
    history = _history(200, lambda r, rnd: max(8.0, rnd.gauss(35, 12)))
    data = client.post("/eta", json={"order": ORDER, "history": history}).json()
    assert data["method"] == "RIDGE"
    assert data["highMinutes"] - data["lowMinutes"] >= 16
    assert data["lowMinutes"] < data["minutes"] < data["highMinutes"]


def test_prediction_is_clamped():
    data = client.post("/eta", json={"order": {**ORDER, "distanceKm": 90, "prepMinutes": 180}}).json()
    assert data["minutes"] == 180


def test_invalid_input_is_rejected():
    assert client.post("/eta", json={}).status_code == 422
    assert client.post("/eta", json={"order": {**ORDER, "hour": 24}}).status_code == 422
    bad_row = {**ORDER, "actualMinutes": 0}
    assert client.post("/eta", json={"order": ORDER, "history": [bad_row]}).status_code == 422
