"""
Review Sentiment Analyzer using Google Gemini API.
Phân tích cảm xúc và trích từ khóa từ đánh giá khách hàng (tiếng Việt).

Author: Trần Xuân Dưỡng
Week: Tuần 8
"""
import asyncio
import json
import logging
import os
from typing import Dict, List

import google.generativeai as genai

logger = logging.getLogger(__name__)


class ReviewAnalysisError(Exception):
    """Base exception for review analysis errors."""
    pass


class TimeoutError(ReviewAnalysisError):
    """Raised when AI service times out."""
    pass


class APIError(ReviewAnalysisError):
    """Raised when Gemini API returns an error."""
    pass


class ReviewAnalyzer:
    """
    Analyze review sentiment using Google Gemini API.
    
    Attributes:
        model: Gemini generative model instance
        timeout: Maximum seconds to wait for AI response
    """
    
    PROMPT_TEMPLATE = """
Phân tích cảm xúc của đánh giá khách hàng sau (tiếng Việt):

"{text}"

Trả lời theo định dạng JSON (chỉ JSON, không giải thích thêm):
{{
  "sentiment": "POSITIVE hoặc NEUTRAL hoặc NEGATIVE",
  "keywords": ["từ", "khóa", "quan", "trọng"],
  "confidence": 0.95
}}

Quy tắc phân loại:
- POSITIVE: khách hài lòng (4-5 sao equivalent)
- NEUTRAL: bình thường (3 sao equivalent)  
- NEGATIVE: không hài lòng (1-2 sao equivalent)

Keywords: Chọn 3-5 từ quan trọng nhất (danh từ hoặc tính từ, tiếng Việt)
Confidence: độ chắc chắn (0.0-1.0)
"""
    
    def __init__(self):
        """Initialize Gemini API client with API key from environment."""
        api_key = os.getenv("GEMINI_API_KEY")
        if not api_key:
            raise ValueError("GEMINI_API_KEY environment variable not set")
        
        genai.configure(api_key=api_key)
        self.model = genai.GenerativeModel('gemini-1.5-flash')
        self.timeout = 10  # seconds
        self.retry_delay = 2  # seconds
        
        logger.info("ReviewAnalyzer initialized with Gemini 1.5 Flash")
    
    async def analyze_review(self, text: str) -> Dict:
        """
        Analyze review sentiment and extract keywords.
        
        Args:
            text: Review comment text (Vietnamese)
            
        Returns:
            Dict with keys: sentiment, keywords, confidence
            
        Raises:
            ValueError: If text is empty or None
            TimeoutError: If AI call times out after retry
            APIError: If API fails after retry
        """
        if not text or not text.strip():
            raise ValueError("Review text cannot be empty")
        
        logger.info(f"Analyzing review: length={len(text)}")
        
        # Try once, then retry if failed
        for attempt in range(2):
            try:
                result = await self._call_gemini_with_timeout(text)
                logger.info(f"Analysis successful on attempt {attempt + 1}")
                return result
            except asyncio.TimeoutError:
                logger.warning(f"Timeout on attempt {attempt + 1}")
                if attempt == 0:
                    await asyncio.sleep(self.retry_delay)
                else:
                    raise TimeoutError("AI service timed out after retry")
            except Exception as e:
                logger.error(f"API error on attempt {attempt + 1}: {e}")
                if attempt == 0:
                    await asyncio.sleep(self.retry_delay)
                else:
                    raise APIError(f"Gemini API failed: {str(e)}")
    
    async def _call_gemini_with_timeout(self, text: str) -> Dict:
        """Call Gemini API with timeout control."""
        prompt = self._build_prompt(text)
        
        # Run in executor to avoid blocking
        loop = asyncio.get_event_loop()
        response = await asyncio.wait_for(
            loop.run_in_executor(None, self._call_gemini_sync, prompt),
            timeout=self.timeout
        )
        
        return self._parse_response(response)
    
    def _build_prompt(self, text: str) -> str:
        """Build analysis prompt from template."""
        return self.PROMPT_TEMPLATE.format(text=text)
    
    def _call_gemini_sync(self, prompt: str):
        """Synchronous call to Gemini API (runs in executor)."""
        return self.model.generate_content(prompt)
    
    def _parse_response(self, response) -> Dict:
        """
        Parse Gemini response and validate structure.
        
        Returns:
            Dict with sentiment, keywords (max 5), confidence
        """
        try:
            # Extract text from response
            text = response.text.strip()
            
            # Remove markdown code blocks if present
            if text.startswith("```json"):
                text = text[7:]
            if text.startswith("```"):
                text = text[3:]
            if text.endswith("```"):
                text = text[:-3]
            text = text.strip()
            
            # Parse JSON
            result = json.loads(text)
            
            # Validate sentiment
            sentiment = result.get("sentiment", "NEUTRAL").upper()
            if sentiment not in ["POSITIVE", "NEUTRAL", "NEGATIVE"]:
                logger.warning(f"Invalid sentiment '{sentiment}', defaulting to NEUTRAL")
                sentiment = "NEUTRAL"
            
            # Validate keywords (limit to 5)
            keywords = result.get("keywords", [])
            if not isinstance(keywords, list):
                keywords = []
            keywords = [str(kw).strip() for kw in keywords[:5] if kw]
            
            # Validate confidence
            confidence = float(result.get("confidence", 0.5))
            confidence = max(0.0, min(1.0, confidence))
            
            return {
                "sentiment": sentiment,
                "keywords": keywords,
                "confidence": confidence
            }
            
        except json.JSONDecodeError as e:
            logger.error(f"Failed to parse JSON response: {e}")
            logger.error(f"Raw response: {response.text[:200]}")
            # Return neutral fallback
            return {
                "sentiment": "NEUTRAL",
                "keywords": [],
                "confidence": 0.0
            }
        except Exception as e:
            logger.error(f"Unexpected error parsing response: {e}")
            return {
                "sentiment": "NEUTRAL",
                "keywords": [],
                "confidence": 0.0
            }


# Singleton instance
_analyzer_instance = None

def get_analyzer() -> ReviewAnalyzer:
    """Get singleton ReviewAnalyzer instance."""
    global _analyzer_instance
    if _analyzer_instance is None:
        _analyzer_instance = ReviewAnalyzer()
    return _analyzer_instance
