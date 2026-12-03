"""Router du bao doanh thu 7 ngay bang thuat toan Holt-Winters (Diep, tuan 8)."""
from fastapi import APIRouter

from app.forecaster import ForecastRequest, ForecastResponse, forecast_revenue

router = APIRouter(tags=["forecast"])


@router.post("/forecast", response_model=ForecastResponse)
def compute_revenue_forecast(req: ForecastRequest) -> ForecastResponse:
    """Du bao doanh thu va so don hang 7 ngay tiep theo cho nha hang."""
    return forecast_revenue(req)
