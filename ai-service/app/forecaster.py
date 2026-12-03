"""Module du bao doanh thu 7 ngay tiep theo bang thuat toan Holt-Winters (Diep, tuan 8).

Su dung statsmodels.tsa.holtwinters.ExponentialSmoothing / SimpleExpSmoothing.
Kiem tra ky chat luong chuoi thoi gian truoc khi huan luyen:
- Dien day du ngay khong co don hang thanh 0 de bao dam chuoi lien tuc theo ngay.
- Khong ep chay mo hinh mua vu (seasonal_periods=7) tren chuoi qua ngan (< 14 ngay).
- Tra ve trang thai INSUFFICIENT_DATA neu du lieu qua it (< 7 ngay hoac < 3 ngay co doanh thu).
- Dam bao doanh thu du bao luon >= 0 va du bao dung so ngay lien tuc (mac dinh 7 ngay).
"""
from __future__ import annotations

import logging
import warnings
from datetime import date as dt_date, timedelta
from typing import Literal

import numpy as np
import pandas as pd
from pydantic import BaseModel, Field
from statsmodels.tsa.holtwinters import ExponentialSmoothing, SimpleExpSmoothing

logger = logging.getLogger("ai-service.forecaster")

MODEL_VERSION = "hw-v1"
MIN_HISTORY_DAYS = 7
MIN_NON_ZERO_DAYS = 3
SEASONAL_MIN_DAYS = 14
SEASONAL_PERIOD = 7


class DailyHistoryPoint(BaseModel):
    date: dt_date
    revenue: float = Field(ge=0)
    orders: int = Field(default=0, ge=0)


class ForecastRequest(BaseModel):
    restaurantId: int
    history: list[DailyHistoryPoint] = Field(default_factory=list)
    forecastStartDate: dt_date
    horizon: int = Field(default=7, ge=1, le=30)
    gapDaysAfterHistory: int = Field(default=0, ge=0, le=90)


class ForecastDayOut(BaseModel):
    date: dt_date
    predictedRevenue: int = Field(ge=0)
    predictedOrders: int = Field(ge=0)


class ForecastResponse(BaseModel):
    restaurantId: int
    status: Literal["SUCCESS", "INSUFFICIENT_DATA"]
    method: str
    methodLabel: str
    modelVersion: str = MODEL_VERSION
    forecastStartDate: dt_date
    forecastEndDate: dt_date
    historyDays: int
    nonZeroDays: int
    missingDaysFilled: int
    anomaliesDetected: int
    seasonalPeriod: int | None = None
    reason: str | None = None
    forecast: list[ForecastDayOut] = Field(default_factory=list)


def _count_iqr_anomalies(values: np.ndarray) -> int:
    positive = values[values > 0]
    if len(positive) < 4:
        return 0
    q1, q3 = np.percentile(positive, [25, 75])
    iqr = q3 - q1
    if iqr <= 0:
        return 0
    upper_bound = q3 + 3.0 * iqr
    return int(np.sum(values > upper_bound))


def _fit_exponential_model(
    series: pd.Series,
    steps: int,
    allow_seasonal: bool,
) -> tuple[np.ndarray, str, int | None]:
    """Chon cau hinh Holt-Winters phu hop voi do dai va tinh chat thuc te cua chuoi."""
    values = series.to_numpy(dtype=np.float64)
    std_val = float(np.std(values))

    with warnings.catch_warnings():
        warnings.simplefilter("ignore")

        if std_val <= 1e-9:
            fitted = SimpleExpSmoothing(series, initialization_method="estimated").fit(optimized=True)
            preds = fitted.forecast(steps).to_numpy(dtype=np.float64)
            if np.all(np.isfinite(preds)):
                return preds, "SIMPLE_EXP_SMOOTHING", None

        if allow_seasonal and len(series) >= SEASONAL_MIN_DAYS:
            try:
                fitted = ExponentialSmoothing(
                    series,
                    trend="add",
                    damped_trend=True,
                    seasonal="add",
                    seasonal_periods=SEASONAL_PERIOD,
                    initialization_method="estimated",
                ).fit(optimized=True)
                preds = fitted.forecast(steps).to_numpy(dtype=np.float64)
                if len(preds) == steps and np.all(np.isfinite(preds)):
                    return preds, "HOLT_WINTERS_SEASONAL", SEASONAL_PERIOD
            except Exception as exc:
                logger.info("Khong the khop mo hinh mua vu 7 ngay, chuyen sang Holt Trend: %s", type(exc).__name__)

        # Chuoi ngan (7..13 ngay) hoac khong phu hop seasonal: dung Holt Double Exponential Smoothing
        try:
            fitted = ExponentialSmoothing(
                series,
                trend="add",
                damped_trend=True,
                seasonal=None,
                initialization_method="estimated",
            ).fit(optimized=True)
            preds = fitted.forecast(steps).to_numpy(dtype=np.float64)
            if len(preds) == steps and np.all(np.isfinite(preds)):
                return preds, "HOLT_TREND_DAMPED", None
        except Exception as exc:
            logger.info("Holt Trend loi (%s), thu SimpleExpSmoothing", type(exc).__name__)

        fitted = SimpleExpSmoothing(series, initialization_method="estimated").fit(optimized=True)
        preds = fitted.forecast(steps).to_numpy(dtype=np.float64)
        if len(preds) == steps and np.all(np.isfinite(preds)):
            return preds, "SIMPLE_EXP_SMOOTHING", None

    raise ValueError("Không thể hội tụ mô hình làm mịn hàm mũ trên chuỗi dữ liệu")


def _method_label(method: str) -> str:
    return {
        "HOLT_WINTERS_SEASONAL": "Holt-Winters Exponential Smoothing (mùa vụ chu kỳ 7 ngày)",
        "HOLT_TREND_DAMPED": "Holt Double Exponential Smoothing (xu hướng giảm dần, không ép mùa vụ)",
        "SIMPLE_EXP_SMOOTHING": "Simple Exponential Smoothing (chuỗi ổn định)",
        "INSUFFICIENT_DATA": "Không đủ dữ liệu lịch sử để dự báo Holt-Winters",
    }.get(method, method)


def forecast_revenue(req: ForecastRequest) -> ForecastResponse:
    """Chuan hoa chuoi thoi gian lich su va chay Holt-Winters du bao 7 ngay tiep theo."""
    start_out = req.forecastStartDate
    end_out = start_out + timedelta(days=req.horizon - 1)

    if not req.history:
        return ForecastResponse(
            restaurantId=req.restaurantId,
            status="INSUFFICIENT_DATA",
            method="INSUFFICIENT_DATA",
            methodLabel=_method_label("INSUFFICIENT_DATA"),
            forecastStartDate=start_out,
            forecastEndDate=end_out,
            historyDays=0,
            nonZeroDays=0,
            missingDaysFilled=0,
            anomaliesDetected=0,
            seasonalPeriod=None,
            reason="Chưa có dữ liệu đơn hàng hoàn thành (DELIVERED) để tạo dự báo doanh thu.",
            forecast=[],
        )

    # Gop trung ngay neu co va sap xep tang dan
    daily_rev: dict[dt_date, float] = {}
    daily_ord: dict[dt_date, int] = {}
    for pt in req.history:
        daily_rev[pt.date] = daily_rev.get(pt.date, 0.0) + float(pt.revenue)
        daily_ord[pt.date] = daily_ord.get(pt.date, 0) + int(pt.orders)

    min_date = min(daily_rev.keys())
    max_date = max(daily_rev.keys())
    full_index = pd.date_range(start=min_date, end=max_date, freq="D")
    missing_filled = max(0, len(full_index) - len(daily_rev))

    rev_values = [daily_rev.get(ts.date(), 0.0) for ts in full_index]
    ord_values = [float(daily_ord.get(ts.date(), 0)) for ts in full_index]

    rev_series = pd.Series(rev_values, index=full_index, dtype=np.float64)
    ord_series = pd.Series(ord_values, index=full_index, dtype=np.float64)

    history_days = len(rev_series)
    non_zero_days = int((rev_series > 0).sum())
    anomalies_detected = _count_iqr_anomalies(rev_series.to_numpy(dtype=np.float64))

    if history_days < MIN_HISTORY_DAYS or non_zero_days < MIN_NON_ZERO_DAYS:
        return ForecastResponse(
            restaurantId=req.restaurantId,
            status="INSUFFICIENT_DATA",
            method="INSUFFICIENT_DATA",
            methodLabel=_method_label("INSUFFICIENT_DATA"),
            forecastStartDate=start_out,
            forecastEndDate=end_out,
            historyDays=history_days,
            nonZeroDays=non_zero_days,
            missingDaysFilled=missing_filled,
            anomaliesDetected=anomalies_detected,
            seasonalPeriod=None,
            reason=(
                f"Cần tối thiểu {MIN_HISTORY_DAYS} ngày lịch sử và ít nhất {MIN_NON_ZERO_DAYS} ngày phát sinh doanh thu "
                f"để chạy Holt-Winters (hiện có {history_days} ngày lịch sử, {non_zero_days} ngày có đơn)."
            ),
            forecast=[],
        )

    total_steps = req.gapDaysAfterHistory + req.horizon
    allow_seasonal = history_days >= SEASONAL_MIN_DAYS

    try:
        rev_preds, chosen_method, chosen_period = _fit_exponential_model(
            rev_series, steps=total_steps, allow_seasonal=allow_seasonal
        )
    except Exception as exc:
        logger.warning("Mo hinh du bao doanh thu loi restaurantId=%d: %s", req.restaurantId, exc)
        return ForecastResponse(
            restaurantId=req.restaurantId,
            status="INSUFFICIENT_DATA",
            method="INSUFFICIENT_DATA",
            methodLabel=_method_label("INSUFFICIENT_DATA"),
            forecastStartDate=start_out,
            forecastEndDate=end_out,
            historyDays=history_days,
            nonZeroDays=non_zero_days,
            missingDaysFilled=missing_filled,
            anomaliesDetected=anomalies_detected,
            seasonalPeriod=None,
            reason="Chuỗi dữ liệu doanh thu chưa đủ ổn định để khớp mô hình Holt-Winters.",
            forecast=[],
        )

    # Du bao so don hang tuong ung (khong lam hong du bao doanh thu neu so don khong hoi tu)
    try:
        ord_preds, _, _ = _fit_exponential_model(ord_series, steps=total_steps, allow_seasonal=allow_seasonal)
    except Exception:
        avg_orders = float(ord_series.tail(7).mean()) if len(ord_series) > 0 else 0.0
        ord_preds = np.full(total_steps, max(0.0, avg_orders), dtype=np.float64)

    rev_slice = rev_preds[-req.horizon :]
    ord_slice = ord_preds[-req.horizon :]

    forecast_days: list[ForecastDayOut] = []
    for i in range(req.horizon):
        target_date = start_out + timedelta(days=i)
        pred_rev = max(0, int(round(float(rev_slice[i]))))
        pred_ord = max(0, int(round(float(ord_slice[i]))))
        forecast_days.append(
            ForecastDayOut(
                date=target_date,
                predictedRevenue=pred_rev,
                predictedOrders=pred_ord,
            )
        )

    return ForecastResponse(
        restaurantId=req.restaurantId,
        status="SUCCESS",
        method=chosen_method,
        methodLabel=_method_label(chosen_method),
        forecastStartDate=start_out,
        forecastEndDate=end_out,
        historyDays=history_days,
        nonZeroDays=non_zero_days,
        missingDaysFilled=missing_filled,
        anomaliesDetected=anomalies_detected,
        seasonalPeriod=chosen_period,
        reason=None,
        forecast=forecast_days,
    )
