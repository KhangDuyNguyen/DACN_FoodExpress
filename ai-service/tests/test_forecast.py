from datetime import date, timedelta
from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def test_forecast_insufficient_data_when_too_few_days():
    start = date(2026, 11, 18)
    history = [
        {"date": (start + timedelta(days=i)).isoformat(), "revenue": 250000, "orders": 3}
        for i in range(4)
    ]
    res = client.post(
        "/forecast",
        json={
            "restaurantId": 1,
            "history": history,
            "forecastStartDate": "2026-12-03",
            "horizon": 7,
        },
    )
    assert res.status_code == 200
    data = res.json()
    assert data["status"] == "INSUFFICIENT_DATA"
    assert data["method"] == "INSUFFICIENT_DATA"
    assert data["forecast"] == []
    assert "7 ngày" in data["reason"]


def test_forecast_insufficient_data_when_too_few_nonzero_days():
    start = date(2026, 11, 10)
    history = [
        {"date": (start + timedelta(days=i)).isoformat(), "revenue": 150000 if i < 2 else 0, "orders": 2 if i < 2 else 0}
        for i in range(10)
    ]
    res = client.post(
        "/forecast",
        json={
            "restaurantId": 2,
            "history": history,
            "forecastStartDate": "2026-12-03",
            "horizon": 7,
        },
    )
    assert res.status_code == 200
    data = res.json()
    assert data["status"] == "INSUFFICIENT_DATA"
    assert data["nonZeroDays"] == 2
    assert data["forecast"] == []


def test_forecast_short_series_uses_non_seasonal_holt_trend():
    start = date(2026, 11, 20)
    revenues = [400000, 420000, 450000, 480000, 500000, 520000, 550000, 570000, 590000, 610000]
    history = [
        {"date": (start + timedelta(days=i)).isoformat(), "revenue": rev, "orders": 8 + i}
        for i, rev in enumerate(revenues)
    ]
    res = client.post(
        "/forecast",
        json={
            "restaurantId": 3,
            "history": history,
            "forecastStartDate": "2026-12-03",
            "horizon": 7,
        },
    )
    assert res.status_code == 200
    data = res.json()
    assert data["status"] == "SUCCESS"
    assert data["method"] == "HOLT_TREND_DAMPED"
    assert data["seasonalPeriod"] is None
    assert len(data["forecast"]) == 7
    assert data["forecast"][0]["date"] == "2026-12-03"
    assert data["forecast"][6]["date"] == "2026-12-09"
    assert all(day["predictedRevenue"] >= 0 for day in data["forecast"])
    assert all(day["predictedOrders"] >= 0 for day in data["forecast"])


def test_forecast_42_days_seasonal_weekly_and_fills_gaps():
    # Mo phong du lieu 42 ngay giong seed_mock_orders.sql (cuoi tuan cao hon ngay thuong)
    start = date(2026, 10, 11)
    history = []
    for i in range(42):
        curr = start + timedelta(days=i)
        # Bo ngay thu 10 de test dien ngay thieu thanh 0
        if i == 10:
            continue
        wd = curr.weekday()
        base = 1_800_000 if wd in (5, 6) else (1_300_000 if wd == 4 else 1_000_000)
        trend = i * 10_000
        history.append({"date": curr.isoformat(), "revenue": base + trend, "orders": 20 if wd in (5, 6) else 12})

    res = client.post(
        "/forecast",
        json={
            "restaurantId": 1,
            "history": history,
            "forecastStartDate": "2026-12-03",
            "horizon": 7,
            "gapDaysAfterHistory": 11,
        },
    )
    assert res.status_code == 200
    data = res.json()
    assert data["status"] == "SUCCESS"
    assert data["method"] == "HOLT_WINTERS_SEASONAL"
    assert data["seasonalPeriod"] == 7
    assert data["historyDays"] == 42
    assert data["missingDaysFilled"] == 1
    assert len(data["forecast"]) == 7
    assert data["forecast"][0]["date"] == "2026-12-03"
    assert data["forecast"][6]["date"] == "2026-12-09"
    assert all(isinstance(day["predictedRevenue"], int) and day["predictedRevenue"] >= 0 for day in data["forecast"])

    # Thu 7 / Chu nhat (2026-12-05, 2026-12-06) phai cao hon thu 5 (2026-12-03)
    by_date = {d["date"]: d["predictedRevenue"] for d in data["forecast"]}
    assert by_date["2026-12-05"] > by_date["2026-12-03"]
    assert by_date["2026-12-06"] > by_date["2026-12-03"]


def test_forecast_never_negative_on_declining_series():
    start = date(2026, 11, 1)
    revenues = [1_000_000 - i * 65_000 for i in range(15)]
    revenues = [max(0, r) for r in revenues]
    history = [
        {"date": (start + timedelta(days=i)).isoformat(), "revenue": rev, "orders": max(0, 15 - i)}
        for i, rev in enumerate(revenues)
    ]
    res = client.post(
        "/forecast",
        json={
            "restaurantId": 5,
            "history": history,
            "forecastStartDate": "2026-11-16",
            "horizon": 7,
        },
    )
    assert res.status_code == 200
    data = res.json()
    assert data["status"] == "SUCCESS"
    assert len(data["forecast"]) == 7
    assert all(day["predictedRevenue"] >= 0 for day in data["forecast"])
    assert all(day["predictedOrders"] >= 0 for day in data["forecast"])
