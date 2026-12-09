"""Router du doan thoi gian giao hang (tuan 8)."""
from fastapi import APIRouter

from app.eta import EtaRequest, EtaResponse, predict_eta

router = APIRouter(tags=["eta"])


@router.post("/eta", response_model=EtaResponse)
def estimate_delivery_time(req: EtaRequest) -> EtaResponse:
    """Du doan so phut tu luc don vao bep den luc giao xong, kem khoang dao dong."""
    return predict_eta(req)
