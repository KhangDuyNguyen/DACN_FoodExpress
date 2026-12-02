"""Router Chatbot tu van mon an bang tieng Viet (Diep, tuan 8)."""
from fastapi import APIRouter, HTTPException

from app.chatbot import (
    ChatEngineRequest,
    ChatEngineResponse,
    LlmUpstreamError,
    load_llm_settings,
    process_chat,
)

router = APIRouter(tags=["chat"])


@router.get("/chat/status")
def chat_status() -> dict:
    """Kiem tra trang thai cau hinh chatbot (tuyet doi khong tra API key)."""
    settings = load_llm_settings()
    return {
        "mode": "MOCK" if settings.is_mock else "LLM",
        "provider": settings.provider,
        "model": settings.model,
        "apiKeyConfigured": bool(settings.api_key),
    }


@router.post("/chat", response_model=ChatEngineResponse)
async def chat_with_assistant(req: ChatEngineRequest) -> ChatEngineResponse:
    """Nhan cau hoi + menu ung vien tu Spring Boot, tra loi tu van mon bang tieng Viet."""
    try:
        return await process_chat(req)
    except LlmUpstreamError as exc:
        raise HTTPException(
            status_code=exc.status_code,
            detail=exc.user_message,
        ) from exc
