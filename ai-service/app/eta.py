"""Du doan thoi gian giao hang (so phut tu luc don vao bep den luc giao xong) - tuan 8.

Cach lam (backend gui kem lich su cac don DA GIAO trong moi request, service khong doc DB):
- Lich su >= MIN_TRAINING_ORDERS don: huan luyen hoi quy Ridge (scikit-learn) tren 6 dac trung
  (quang duong, thoi gian chuan bi cua quan, so mon, so don quan dang lam, gio cao diem, cuoi tuan).
  Danh gia bang kiem dinh cheo 5 phan (MAE). Mo hinh chi duoc dung khi sai so nho hon cong thuc.
- Thieu du lieu hoac mo hinh khong tot hon: dung cong thuc
  chuan bi + 2 phut/don dang cho + quang duong o 20 km/h + 5 phut lay va ban giao (+5 phut gio cao diem).
- Khoang dao dong tra ve = du doan +- MAE (toi thieu 5 phut).
"""
from __future__ import annotations

import logging
from typing import Literal

import numpy as np
from pydantic import BaseModel, Field
from sklearn.linear_model import Ridge
from sklearn.metrics import mean_absolute_error
from sklearn.model_selection import KFold, cross_val_predict
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler

logger = logging.getLogger("ai-service.eta")

MIN_TRAINING_ORDERS = 30
SPEED_KMH = 20.0
HANDOVER_MINUTES = 5
RUSH_HOUR_EXTRA = 5
QUEUE_MINUTES_PER_ORDER = 2
MIN_MINUTES = 5
MAX_MINUTES = 180
MIN_BAND = 5
CV_FOLDS = 5

RIDGE_VERSION = "eta-ridge-v1"
HEURISTIC_VERSION = "eta-heuristic-v1"


class EtaFeatures(BaseModel):
    distanceKm: float = Field(ge=0, le=100)
    prepMinutes: int = Field(default=15, ge=0, le=180)
    itemCount: int = Field(default=1, ge=0, le=500)
    # So don khac quan dang lam (chua giao xong) luc don nay vao bep
    activeOrders: int = Field(default=0, ge=0, le=500)
    hour: int = Field(ge=0, le=23)
    # 0 = thu Hai ... 6 = Chu nhat (giong WEEKDAY() cua MySQL)
    weekday: int = Field(ge=0, le=6)


class EtaHistoryRow(EtaFeatures):
    actualMinutes: float = Field(gt=0, le=600)


class EtaRequest(BaseModel):
    order: EtaFeatures
    history: list[EtaHistoryRow] = Field(default_factory=list, max_length=5000)


class EtaResponse(BaseModel):
    minutes: int
    lowMinutes: int
    highMinutes: int
    method: Literal["RIDGE", "HEURISTIC"]
    methodLabel: str
    modelVersion: str
    trainingSize: int
    # Sai so trung binh (phut) cua cach dang dung tren lich su; None khi chua co lich su
    maeMinutes: float | None = None
    heuristicMaeMinutes: float | None = None


def is_rush_hour(hour: int) -> bool:
    """Gio cao diem bua trua 11:00-12:59 va bua toi 17:00-19:59."""
    return 11 <= hour <= 12 or 17 <= hour <= 19


def heuristic_minutes(f: EtaFeatures) -> float:
    travel = f.distanceKm / SPEED_KMH * 60
    queue = QUEUE_MINUTES_PER_ORDER * f.activeOrders
    rush = RUSH_HOUR_EXTRA if is_rush_hour(f.hour) else 0
    return f.prepMinutes + queue + travel + HANDOVER_MINUTES + rush


def _row(f: EtaFeatures) -> list[float]:
    return [
        f.distanceKm,
        float(f.prepMinutes),
        float(f.itemCount),
        float(f.activeOrders),
        1.0 if is_rush_hour(f.hour) else 0.0,
        1.0 if f.weekday >= 5 else 0.0,
    ]


def _clamp(minutes: float) -> int:
    return int(round(min(max(minutes, MIN_MINUTES), MAX_MINUTES)))


def _band(mae: float | None) -> int:
    return max(MIN_BAND, int(round(mae))) if mae is not None else MIN_BAND


def _response(minutes: float, mae: float | None, method: str, label: str, version: str,
              n: int, heuristic_mae: float | None) -> EtaResponse:
    value = _clamp(minutes)
    band = _band(mae)
    return EtaResponse(
        minutes=value,
        lowMinutes=max(1, value - band),
        highMinutes=value + band,
        method=method,
        methodLabel=label,
        modelVersion=version,
        trainingSize=n,
        maeMinutes=None if mae is None else round(mae, 1),
        heuristicMaeMinutes=None if heuristic_mae is None else round(heuristic_mae, 1),
    )


def predict_eta(req: EtaRequest) -> EtaResponse:
    order = req.order
    history = req.history
    n = len(history)
    guess = heuristic_minutes(order)

    if n < MIN_TRAINING_ORDERS:
        label = (f"Ước tính theo thời gian chuẩn bị của quán và quãng đường "
                 f"(cần ít nhất {MIN_TRAINING_ORDERS} đơn đã giao để huấn luyện mô hình, hiện có {n})")
        return _response(guess, None, "HEURISTIC", label, HEURISTIC_VERSION, n, None)

    x = np.array([_row(r) for r in history])
    y = np.array([r.actualMinutes for r in history])
    heuristic_mae = float(mean_absolute_error(y, [heuristic_minutes(r) for r in history]))

    model = make_pipeline(StandardScaler(), Ridge(alpha=1.0))
    folds = KFold(n_splits=CV_FOLDS, shuffle=True, random_state=42)
    model_mae = float(mean_absolute_error(y, cross_val_predict(model, x, y, cv=folds)))

    if model_mae < heuristic_mae:
        model.fit(x, y)
        predicted = float(model.predict(np.array([_row(order)]))[0])
        label = (f"Mô hình hồi quy Ridge học từ {n} đơn đã giao, "
                 f"sai số trung bình khoảng {int(round(model_mae))} phút")
        logger.info("ETA ridge: n=%d mae=%.1f heuristic_mae=%.1f -> %.1f phut", n, model_mae, heuristic_mae, predicted)
        return _response(predicted, model_mae, "RIDGE", label, RIDGE_VERSION, n, heuristic_mae)

    label = (f"Ước tính theo thời gian chuẩn bị và quãng đường: sai số {int(round(heuristic_mae))} phút, "
             f"chính xác hơn mô hình học từ {n} đơn đã giao")
    logger.info("ETA heuristic tot hon: n=%d mae=%.1f heuristic_mae=%.1f", n, model_mae, heuristic_mae)
    return _response(guess, heuristic_mae, "HEURISTIC", label, HEURISTIC_VERSION, n, heuristic_mae)
