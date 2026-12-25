"""Router Chatbot tu van mon an bang tieng Viet (Diep, tuan 8)."""
from fastapi import APIRouter, HTTPException, Request

from app.chatbot import (
    ChatEngineRequest,
    ChatEngineResponse,
    LlmUpstreamError,
    load_llm_settings,
    production_chat,
    process_chat,
)
from app.local_chat import local_reply

router = APIRouter(tags=["chat"])


@router.get("/chat/status")
def chat_status() -> dict:
    """Kiem tra trang thai cau hinh chatbot (tuyet doi khong tra API key)."""
    try:
        settings = load_llm_settings()
    except LlmUpstreamError as exc:
        raise HTTPException(status_code=exc.status_code, detail=exc.user_message) from None
    is_local = settings.provider == "local"
    # Mo hinh tu train khong ton tien goi API nen khong can han muc
    if production_chat() and not is_local:
        from app.chat_quota import _connect, subject_id
        try:
            subject_id("user:1")
            with _connect() as db, db.cursor() as cur:
                cur.execute("SELECT used_count FROM chat_daily_quota LIMIT 1")
        except Exception:
            raise HTTPException(status_code=503, detail="Không xác minh được hạn mức AI.") from None
    return {
        "mode": "LOCAL" if is_local else "MOCK" if settings.is_mock else "LLM",
        "provider": settings.provider,
        "model": settings.model,
        "apiKeyConfigured": bool(settings.api_key),
    }


# exclude_none: cac che do LLM/MOCK khong co "intent" thi JSON giu nguyen nhu cu
@router.post("/chat", response_model=ChatEngineResponse, response_model_exclude_none=True)
async def chat_with_assistant(req: ChatEngineRequest, request: Request) -> ChatEngineResponse:
    """Nhan cau hoi + menu ung vien tu Spring Boot, tra loi tu van mon bang tieng Viet."""
    try:
        if load_llm_settings().provider == "local":
            return local_reply(req)
        return await process_chat(req, request.headers.get("X-FoodExpress-Subject"))
    except LlmUpstreamError as exc:
        raise HTTPException(
            status_code=exc.status_code,
            detail=exc.user_message,
        ) from exc
