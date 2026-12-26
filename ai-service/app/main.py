"""Service AI (FastAPI). Spring Boot goi service nay qua HTTP (mac dinh http://localhost:8000).

Nguoi phu trach: Diep (goi y mon, chatbot, du bao), Duong (phan tich danh gia), Khang (thoi gian giao).
Cac module them vao thu muc app/ roi include_router o day.
"""
import logging
from pathlib import Path

from dotenv import load_dotenv
from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.routers import chat, eta, forecast, recommend, review_analysis

# Nap bien moi truong tu .env neu co (khong ghi de bien moi truong he thong / Docker)
_root_env = Path(__file__).resolve().parents[2] / ".env"
if _root_env.is_file():
    load_dotenv(_root_env, override=False)
load_dotenv(override=False)

# Cau hinh log co ban
logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger("ai-service")

app = FastAPI(
    title="Food Delivery AI Service",
    description="Service AI xu ly goi y mon an, chatbot va du bao nhu cau",
    version="0.1.0",
)

# Global Exception Handler de xu ly loi va khong lam crash server
@app.exception_handler(Exception)
async def global_exception_handler(request: Request, exc: Exception):
    logger.error("Request failed path=%s type=%s", request.url.path, type(exc).__name__)
    return JSONResponse(
        status_code=500,
        content={"status": "error", "message": "Loi may chu noi bo"},
    )


# Dang ky cac router
app.include_router(recommend.router)
app.include_router(chat.router)
app.include_router(forecast.router)
app.include_router(eta.router)
app.include_router(review_analysis.router)


@app.get("/health")
def health() -> dict:
    """Endpoint kiem tra tinh trang hoat dong cua AI service."""
    logger.info("Health check endpoint duoc goi")
    return {
        "status": "ok",
        "service": "ai-service",
    }
