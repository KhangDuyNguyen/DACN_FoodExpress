"""
Review Analysis API Router.
Endpoint để Backend gọi phân tích sentiment của review.

Author: Trần Xuân Dưỡng
Week: Tuần 8
"""
import logging
import time
import uuid
from typing import List

from fastapi import APIRouter, HTTPException, Request
from pydantic import BaseModel, Field

from app.review_analyzer import APIError, ReviewAnalyzer, TimeoutError, get_analyzer

logger = logging.getLogger(__name__)
router = APIRouter(prefix="/ai", tags=["Review Analysis"])


class AnalyzeRequest(BaseModel):
    """Request body for review analysis."""
    text: str = Field(..., min_length=1, description="Review comment text")


class AnalyzeResponse(BaseModel):
    """Response body for review analysis."""
    status: str = Field(description="success or error")
    request_id: str = Field(description="Unique request ID for tracking")
    data: dict = Field(description="Analysis result or error details")
    latency_ms: int = Field(description="Processing time in milliseconds")


@router.post("/analyze-review", response_model=AnalyzeResponse)
async def analyze_review(request: AnalyzeRequest, http_request: Request):
    """
    Analyze sentiment and extract keywords from review text.
    
    **Request Body:**
    ```json
    {
      "text": "Món ăn rất ngon, ship nhanh"
    }
    ```
    
    **Success Response (200):**
    ```json
    {
      "status": "success",
      "request_id": "uuid-here",
      "data": {
        "sentiment": "POSITIVE",
        "keywords": ["ngon", "nhanh"],
        "confidence": 0.95
      },
      "latency_ms": 1234
    }
    ```
    
    **Error Response (400 - Validation Error):**
    ```json
    {
      "status": "error",
      "request_id": "uuid-here",
      "data": {
        "error": "Review text cannot be empty",
        "code": "VALIDATION_ERROR"
      },
      "latency_ms": 5
    }
    ```
    
    **Error Response (500 - AI Service Error):**
    ```json
    {
      "status": "error",
      "request_id": "uuid-here",
      "data": {
        "error": "AI service timeout",
        "code": "TIMEOUT_ERROR",
        "fallback": {
          "sentiment": "NEUTRAL",
          "keywords": [],
          "confidence": 0.0
        }
      },
      "latency_ms": 10234
    }
    ```
    """
    request_id = str(uuid.uuid4())
    start_time = time.time()
    
    logger.info(f"[{request_id}] Received analysis request: text_length={len(request.text)}")
    
    try:
        analyzer = get_analyzer()
        result = await analyzer.analyze_review(request.text)
        
        latency_ms = int((time.time() - start_time) * 1000)
        logger.info(f"[{request_id}] Analysis successful: sentiment={result['sentiment']}, latency={latency_ms}ms")
        
        return AnalyzeResponse(
            status="success",
            request_id=request_id,
            data=result,
            latency_ms=latency_ms
        )
    
    except ValueError as e:
        # Validation error (empty text)
        latency_ms = int((time.time() - start_time) * 1000)
        logger.warning(f"[{request_id}] Validation error: {e}")
        
        raise HTTPException(
            status_code=400,
            detail={
                "status": "error",
                "request_id": request_id,
                "data": {
                    "error": str(e),
                    "code": "VALIDATION_ERROR"
                },
                "latency_ms": latency_ms
            }
        )
    
    except (TimeoutError, APIError) as e:
        # AI service error - return fallback
        latency_ms = int((time.time() - start_time) * 1000)
        logger.error(f"[{request_id}] AI service error: {e}, latency={latency_ms}ms")
        
        return AnalyzeResponse(
            status="error",
            request_id=request_id,
            data={
                "error": str(e),
                "code": "TIMEOUT_ERROR" if isinstance(e, TimeoutError) else "API_ERROR",
                "fallback": {
                    "sentiment": "NEUTRAL",
                    "keywords": [],
                    "confidence": 0.0
                }
            },
            latency_ms=latency_ms
        )
    
    except Exception as e:
        # Unexpected error
        latency_ms = int((time.time() - start_time) * 1000)
        logger.error(f"[{request_id}] Unexpected error: {e}", exc_info=True)
        
        raise HTTPException(
            status_code=500,
            detail={
                "status": "error",
                "request_id": request_id,
                "data": {
                    "error": "Internal server error",
                    "code": "INTERNAL_ERROR"
                },
                "latency_ms": latency_ms
            }
        )


@router.get("/health")
async def health_check():
    """Health check endpoint."""
    try:
        analyzer = get_analyzer()
        return {
            "status": "healthy",
            "service": "review-analysis",
            "model": "gemini-1.5-flash"
        }
    except Exception as e:
        logger.error(f"Health check failed: {e}")
        raise HTTPException(
            status_code=503,
            detail={"status": "unhealthy", "error": str(e)}
        )
