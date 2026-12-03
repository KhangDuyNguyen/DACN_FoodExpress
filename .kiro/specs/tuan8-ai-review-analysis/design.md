# Design Document: AI Review Sentiment Analysis

## Overview

The AI Review Sentiment Analysis feature extends the existing food delivery platform with intelligent sentiment analysis capabilities. The system processes customer reviews asynchronously through three main components: a Python FastAPI AI service that interfaces with Google Gemini 1.5 Flash, a Spring Boot backend that manages data persistence and business logic, and a React frontend that provides real-time insights to restaurant merchants.

The architecture prioritizes reliability and performance through asynchronous processing, automatic retry mechanisms, and real-time updates via Server-Sent Events. The system gracefully handles AI service failures without impacting the core review functionality, maintaining a 24-hour retry window for failed analyses.

## Architecture

### System Components

```
┌─────────────────┐
│  React Frontend │
│   (TypeScript)  │
└────────┬────────┘
         │ HTTPS/SSE
         ↓
┌─────────────────┐         ┌──────────────────┐
│  Spring Boot    │  HTTP   │  Python FastAPI  │
│    Backend      │←───────→│   AI Service     │
│    (Java 21)    │         │                  │
└────────┬────────┘         └────────┬─────────┘
         │                           │
         │ JDBC                      │ HTTPS
         ↓                           ↓
┌─────────────────┐         ┌──────────────────┐
│  MySQL Database │         │  Google Gemini   │
│  review_analysis│         │  1.5 Flash API   │
└─────────────────┘         └──────────────────┘
```

### Component Responsibilities

**AI Service (Python FastAPI)**
- Receives review text analysis requests via POST /ai/analyze-review
- Manages Google Gemini API communication with timeout and retry logic
- Returns structured sentiment and keyword data
- Handles request validation and error responses

**Backend Service (Spring Boot)**
- Manages ReviewAnalysis entity lifecycle and persistence
- Triggers asynchronous AI analysis after review creation
- Implements retry queue for failed analyses using Spring @Scheduled
- Provides REST API for merchant insights with filtering
- Streams real-time updates via Server-Sent Events
- Enforces authentication and authorization

**Frontend Application (React)**
- Displays ReviewInsightsCard with sentiment distribution
- Renders SentimentBadge for individual reviews
- Manages SSE connection for real-time updates
- Provides advanced filtering UI (date, sentiment, rating, keywords)
- Handles reconnection with exponential backoff

**Database (MySQL)**
- Stores ReviewAnalysis records with full history
- Supports efficient aggregation queries for insights
- Maintains referential integrity with existing reviews table

## Data Models

### ReviewAnalysis Entity (Java)

```java
@Entity
@Table(name = "review_analysis")
public class ReviewAnalysis {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "review_id", nullable = false)
    private Long reviewId;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Sentiment sentiment;
    
    @Column(columnDefinition = "JSON", nullable = false)
    private String keywords;  // JSON array: ["keyword1", "keyword2", ...]
    
    @Column(name = "analyzed_at", nullable = false)
    private Instant analyzedAt;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AnalysisStatus status;
    
    @Column(name = "error_message")
    private String errorMessage;
    
    @Column(name = "retry_count", nullable = false)
    private Integer retryCount = 0;
    
    @Column(name = "last_retry_at")
    private Instant lastRetryAt;
}
```

### Sentiment Enum (Java)

```java
public enum Sentiment {
    POSITIVE,
    NEUTRAL,
    NEGATIVE
}
```

### AnalysisStatus Enum (Java)

```java
public enum AnalysisStatus {
    PENDING,      // Queued for analysis
    PROCESSING,   // Currently being analyzed
    COMPLETED,    // Successfully analyzed
    FAILED,       // Temporary failure, will retry
    PERMANENTLY_FAILED  // Failed for 24 hours, no more retries
}
```

### Database Schema

```sql
CREATE TABLE review_analysis (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    review_id BIGINT NOT NULL,
    sentiment ENUM('POSITIVE', 'NEUTRAL', 'NEGATIVE') NOT NULL,
    keywords JSON NOT NULL,
    analyzed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status ENUM('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED', 'PERMANENTLY_FAILED') NOT NULL,
    error_message TEXT,
    retry_count INT NOT NULL DEFAULT 0,
    last_retry_at TIMESTAMP NULL,
    INDEX idx_review_id (review_id),
    INDEX idx_status (status),
    INDEX idx_analyzed_at (analyzed_at),
    FOREIGN KEY (review_id) REFERENCES reviews(id) ON DELETE CASCADE
);
```

## API Contracts

### AI Service API

#### POST /ai/analyze-review

**Request:**
```json
{
  "text": "Món ăn rất ngon, shipper giao hàng nhanh và nhiệt tình!"
}
```

**Success Response (200 OK):**
```json
{
  "status": "success",
  "data": {
    "sentiment": "POSITIVE",
    "keywords": ["món ăn ngon", "shipper nhanh", "nhiệt tình"]
  }
}
```

**Validation Error Response (400 Bad Request):**
```json
{
  "status": "error",
  "message": "Text không được để trống"
}
```

**Timeout/Error Response (500 Internal Server Error):**
```json
{
  "status": "error",
  "message": "Không thể phân tích đánh giá",
  "detail": "Gemini API timeout after 10 seconds"
}
```

### Backend REST API

#### GET /api/merchant/restaurants/{id}/review-insights

**Query Parameters:**
- `startDate` (optional): ISO 8601 date string (e.g., "2024-01-01")
- `endDate` (optional): ISO 8601 date string
- `sentiment` (optional): POSITIVE | NEUTRAL | NEGATIVE
- `minRating` (optional): Integer 1-5
- `keyword` (optional): String to search in keywords array

**Headers:**
- `Authorization: Bearer <JWT_TOKEN>`

**Success Response (200 OK):**
```json
{
  "totalReviews": 150,
  "sentimentDistribution": {
    "positive": 72.0,
    "neutral": 18.0,
    "negative": 10.0
  },
  "topKeywords": [
    {"keyword": "món ăn ngon", "count": 45},
    {"keyword": "shipper nhanh", "count": 38},
    {"keyword": "giá hợp lý", "count": 32},
    {"keyword": "đóng gói cẩn thận", "count": 28},
    {"keyword": "phục vụ tốt", "count": 25},
    {"keyword": "nhiệt tình", "count": 22},
    {"keyword": "chất lượng", "count": 18},
    {"keyword": "giao hàng đúng giờ", "count": 15},
    {"keyword": "vệ sinh", "count": 12},
    {"keyword": "tươi ngon", "count": 10}
  ]
}
```

**Authorization Error Response (403 Forbidden):**
```json
{
  "error": "Bạn không có quyền xem thống kê của quán này"
}
```

#### GET /api/merchant/restaurants/{id}/review-insights/stream

**Server-Sent Events Stream**

Event format:
```
event: analysis-completed
data: {"reviewId": 123, "sentiment": "POSITIVE"}

event: insights-updated
data: {"totalReviews": 151, "sentimentDistribution": {...}}
```

## Component Design

### AI Service: ReviewAnalyzer

**Location:** `ai-service/app/review_analyzer.py`

**Key Methods:**

```python
class ReviewAnalyzer:
    def __init__(self, gemini_api_key: str):
        self.api_key = gemini_api_key
        self.model = genai.GenerativeModel('gemini-1.5-flash')
        self.timeout = 10  # seconds
        
    async def analyze_review(self, text: str) -> AnalysisResult:
        """
        Analyzes Vietnamese review text for sentiment and keywords.
        
        Args:
            text: Review text in Vietnamese
            
        Returns:
            AnalysisResult with sentiment and 3-5 keywords
            
        Raises:
            ValueError: If text is empty or None
            TimeoutError: If API call exceeds 10 seconds
            APIError: If API call fails after retry
        """
        if not text or not text.strip():
            raise ValueError("Text cannot be empty")
            
        prompt = self._build_prompt(text)
        
        # First attempt
        try:
            result = await asyncio.wait_for(
                self._call_gemini(prompt),
                timeout=self.timeout
            )
            return self._parse_response(result)
        except asyncio.TimeoutError:
            logger.warning("First attempt timed out, retrying...")
            
        # Retry once
        try:
            result = await asyncio.wait_for(
                self._call_gemini(prompt),
                timeout=self.timeout
            )
            return self._parse_response(result)
        except asyncio.TimeoutError:
            raise TimeoutError("Gemini API timeout after retry")
        except Exception as e:
            raise APIError(f"Gemini API error: {str(e)}")
    
    def _build_prompt(self, text: str) -> str:
        """Constructs prompt for Gemini API"""
        return f"""Phân tích đánh giá nhà hàng sau bằng tiếng Việt:

"{text}"

Trả về JSON với định dạng:
{{
  "sentiment": "POSITIVE|NEUTRAL|NEGATIVE",
  "keywords": ["keyword1", "keyword2", "keyword3"]
}}

Yêu cầu:
- sentiment: POSITIVE (tích cực), NEUTRAL (trung lập), hoặc NEGATIVE (tiêu cực)
- keywords: 3-5 từ khóa quan trọng bằng tiếng Việt mô tả nội dung đánh giá
"""
    
    async def _call_gemini(self, prompt: str) -> dict:
        """Makes API call to Gemini"""
        response = await self.model.generate_content_async(prompt)
        return response.text
        
    def _parse_response(self, response_text: str) -> AnalysisResult:
        """Parses Gemini response and validates structure"""
        # Extract JSON from response (may contain markdown code blocks)
        json_str = self._extract_json(response_text)
        data = json.loads(json_str)
        
        # Validate structure
        if 'sentiment' not in data or 'keywords' not in data:
            raise ValueError("Invalid response structure")
            
        if data['sentiment'] not in ['POSITIVE', 'NEUTRAL', 'NEGATIVE']:
            raise ValueError(f"Invalid sentiment: {data['sentiment']}")
            
        keywords = data['keywords']
        if not isinstance(keywords, list) or len(keywords) < 3 or len(keywords) > 5:
            raise ValueError(f"Keywords must be array of 3-5 items, got {len(keywords)}")
            
        return AnalysisResult(
            sentiment=data['sentiment'],
            keywords=keywords
        )
```

**Router Integration:**

```python
# ai-service/app/routers/review_analysis.py
from fastapi import APIRouter, HTTPException
from pydantic import BaseModel

router = APIRouter(prefix="/ai", tags=["review-analysis"])

class AnalyzeRequest(BaseModel):
    text: str

class AnalyzeResponse(BaseModel):
    status: str
    data: dict

@router.post("/analyze-review")
async def analyze_review(request: AnalyzeRequest) -> AnalyzeResponse:
    """Analyzes review text for sentiment and keywords"""
    try:
        result = await review_analyzer.analyze_review(request.text)
        return AnalyzeResponse(
            status="success",
            data={
                "sentiment": result.sentiment,
                "keywords": result.keywords
            }
        )
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e))
    except (TimeoutError, APIError) as e:
        logger.error(f"Analysis failed: {e}")
        raise HTTPException(status_code=500, detail="Không thể phân tích đánh giá")
```

### Backend: ReviewAnalysisService

**Location:** `backend/src/main/java/vn/hutech/fooddelivery/reviewanalysis/ReviewAnalysisService.java`

**Key Methods:**

```java
@Service
public class ReviewAnalysisService {
    private final ReviewAnalysisRepository repository;
    private final RestTemplate aiServiceClient;
    private final SseEmitterManager sseManager;
    
    @Value("${ai.service.url}")
    private String aiServiceUrl;
    
    @Async
    @Transactional
    public CompletableFuture<Void> analyzeReviewAsync(Long reviewId, String reviewText) {
        logger.info("Starting async analysis for review {}", reviewId);
        
        // Create pending record
        ReviewAnalysis analysis = new ReviewAnalysis();
        analysis.setReviewId(reviewId);
        analysis.setStatus(AnalysisStatus.PROCESSING);
        analysis.setAnalyzedAt(Instant.now());
        repository.save(analysis);
        
        try {
            // Call AI service
            AnalysisResponse response = callAiService(reviewText);
            
            // Update with results
            analysis.setSentiment(response.getSentiment());
            analysis.setKeywords(objectMapper.writeValueAsString(response.getKeywords()));
            analysis.setStatus(AnalysisStatus.COMPLETED);
            repository.save(analysis);
            
            // Notify connected clients via SSE
            Long restaurantId = repository.findRestaurantIdByReviewId(reviewId);
            sseManager.sendEvent(restaurantId, "analysis-completed", 
                Map.of("reviewId", reviewId, "sentiment", response.getSentiment()));
            
            logger.info("Successfully analyzed review {}", reviewId);
            
        } catch (Exception e) {
            logger.error("Failed to analyze review {}: {}", reviewId, e.getMessage());
            
            // Mark as failed and queue for retry
            analysis.setStatus(AnalysisStatus.FAILED);
            analysis.setErrorMessage(e.getMessage());
            analysis.setLastRetryAt(Instant.now());
            repository.save(analysis);
        }
        
        return CompletableFuture.completedFuture(null);
    }
    
    private AnalysisResponse callAiService(String text) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        
        Map<String, String> body = Map.of("text", text);
        HttpEntity<Map<String, String>> request = new HttpEntity<>(body, headers);
        
        ResponseEntity<AiServiceResponse> response = aiServiceClient.postForEntity(
            aiServiceUrl + "/ai/analyze-review",
            request,
            AiServiceResponse.class
        );
        
        if (response.getStatusCode() != HttpStatus.OK || response.getBody() == null) {
            throw new RuntimeException("AI service returned error");
        }
        
        return response.getBody().getData();
    }
    
    @Scheduled(cron = "0 0 * * * *")  // Every hour
    @Transactional
    public void retryFailedAnalyses() {
        logger.info("Starting retry job for failed analyses");
        
        Instant cutoff = Instant.now().minus(24, ChronoUnit.HOURS);
        List<ReviewAnalysis> failedAnalyses = repository.findFailedAnalyses(50);
        
        for (ReviewAnalysis analysis : failedAnalyses) {
            // Check if too old
            if (analysis.getLastRetryAt().isBefore(cutoff)) {
                analysis.setStatus(AnalysisStatus.PERMANENTLY_FAILED);
                repository.save(analysis);
                logger.warn("Marking review {} as permanently failed", analysis.getReviewId());
                continue;
            }
            
            // Retry analysis
            String reviewText = repository.findReviewTextById(analysis.getReviewId());
            analysis.setRetryCount(analysis.getRetryCount() + 1);
            analysis.setLastRetryAt(Instant.now());
            repository.save(analysis);
            
            analyzeReviewAsync(analysis.getReviewId(), reviewText);
        }
        
        logger.info("Retry job completed, processed {} reviews", failedAnalyses.size());
    }
    
    public ReviewInsightsDto getInsights(Long restaurantId, InsightsFilterDto filter) {
        // Verify ownership (handled by controller)
        
        List<ReviewAnalysisProjection> analyses = repository.findByRestaurantIdWithFilters(
            restaurantId,
            filter.getStartDate(),
            filter.getEndDate(),
            filter.getSentiment(),
            filter.getMinRating(),
            filter.getKeyword()
        );
        
        // Calculate statistics
        long total = analyses.size();
        Map<Sentiment, Long> sentimentCounts = analyses.stream()
            .collect(Collectors.groupingBy(
                ReviewAnalysisProjection::getSentiment,
                Collectors.counting()
            ));
        
        SentimentDistributionDto distribution = new SentimentDistributionDto(
            sentimentCounts.getOrDefault(Sentiment.POSITIVE, 0L) * 100.0 / total,
            sentimentCounts.getOrDefault(Sentiment.NEUTRAL, 0L) * 100.0 / total,
            sentimentCounts.getOrDefault(Sentiment.NEGATIVE, 0L) * 100.0 / total
        );
        
        // Extract and count keywords
        Map<String, Long> keywordFrequency = new HashMap<>();
        for (ReviewAnalysisProjection analysis : analyses) {
            List<String> keywords = objectMapper.readValue(
                analysis.getKeywords(), 
                new TypeReference<List<String>>() {}
            );
            for (String keyword : keywords) {
                keywordFrequency.merge(keyword, 1L, Long::sum);
            }
        }
        
        List<KeywordCountDto> topKeywords = keywordFrequency.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .limit(10)
            .map(e -> new KeywordCountDto(e.getKey(), e.getValue()))
            .collect(Collectors.toList());
        
        return new ReviewInsightsDto(total, distribution, topKeywords);
    }
}
```

### Backend: SSE Manager

**Location:** `backend/src/main/java/vn/hutech/fooddelivery/reviewanalysis/SseEmitterManager.java`

```java
@Component
public class SseEmitterManager {
    private final Map<Long, List<SseEmitter>> restaurantEmitters = new ConcurrentHashMap<>();
    
    public SseEmitter createEmitter(Long restaurantId) {
        SseEmitter emitter = new SseEmitter(0L);  // No timeout
        
        restaurantEmitters.computeIfAbsent(restaurantId, k -> new CopyOnWriteArrayList<>())
            .add(emitter);
        
        emitter.onCompletion(() -> removeEmitter(restaurantId, emitter));
        emitter.onTimeout(() -> removeEmitter(restaurantId, emitter));
        emitter.onError(e -> removeEmitter(restaurantId, emitter));
        
        logger.info("Created SSE emitter for restaurant {}", restaurantId);
        return emitter;
    }
    
    public void sendEvent(Long restaurantId, String eventName, Object data) {
        List<SseEmitter> emitters = restaurantEmitters.get(restaurantId);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }
        
        List<SseEmitter> deadEmitters = new ArrayList<>();
        
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(data));
            } catch (IOException e) {
                deadEmitters.add(emitter);
                logger.warn("Failed to send SSE event to emitter: {}", e.getMessage());
            }
        }
        
        // Clean up dead emitters
        emitters.removeAll(deadEmitters);
    }
    
    private void removeEmitter(Long restaurantId, SseEmitter emitter) {
        List<SseEmitter> emitters = restaurantEmitters.get(restaurantId);
        if (emitters != null) {
            emitters.remove(emitter);
            if (emitters.isEmpty()) {
                restaurantEmitters.remove(restaurantId);
            }
        }
        logger.info("Removed SSE emitter for restaurant {}", restaurantId);
    }
}
```

### Frontend: ReviewInsightsCard Component

**Location:** `web/src/components/merchant/ReviewInsightsCard.tsx`

```typescript
interface ReviewInsightsProps {
  restaurantId: number;
  filters: InsightsFilter;
  onKeywordClick: (keyword: string) => void;
}

interface InsightsData {
  totalReviews: number;
  sentimentDistribution: {
    positive: number;
    neutral: number;
    negative: number;
  };
  topKeywords: Array<{
    keyword: string;
    count: number;
  }>;
}

export const ReviewInsightsCard: React.FC<ReviewInsightsProps> = ({
  restaurantId,
  filters,
  onKeywordClick
}) => {
  const [insights, setInsights] = useState<InsightsData | null>(null);
  const [loading, setLoading] = useState(true);
  
  useEffect(() => {
    fetchInsights();
  }, [restaurantId, filters]);
  
  useEffect(() => {
    // Establish SSE connection
    const eventSource = new EventSource(
      `/api/merchant/restaurants/${restaurantId}/review-insights/stream`,
      { withCredentials: true }
    );
    
    eventSource.addEventListener('analysis-completed', (e) => {
      console.log('New analysis completed:', e.data);
      fetchInsights();  // Refresh insights
    });
    
    eventSource.addEventListener('insights-updated', (e) => {
      const data = JSON.parse(e.data);
      setInsights(data);
    });
    
    eventSource.onerror = (error) => {
      console.error('SSE error:', error);
      eventSource.close();
      
      // Reconnect with exponential backoff
      setTimeout(() => {
        // Reconnection logic handled by useEffect cleanup/rerun
      }, getBackoffDelay());
    };
    
    return () => {
      eventSource.close();
    };
  }, [restaurantId]);
  
  const fetchInsights = async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams();
      if (filters.startDate) params.append('startDate', filters.startDate);
      if (filters.endDate) params.append('endDate', filters.endDate);
      if (filters.sentiment) params.append('sentiment', filters.sentiment);
      if (filters.minRating) params.append('minRating', filters.minRating.toString());
      if (filters.keyword) params.append('keyword', filters.keyword);
      
      const response = await fetch(
        `/api/merchant/restaurants/${restaurantId}/review-insights?${params}`,
        {
          headers: {
            'Authorization': `Bearer ${getAuthToken()}`
          }
        }
      );
      
      if (!response.ok) {
        throw new Error('Failed to fetch insights');
      }
      
      const data = await response.json();
      setInsights(data);
    } catch (error) {
      console.error('Error fetching insights:', error);
    } finally {
      setLoading(false);
    }
  };
  
  if (loading) return <Skeleton height={200} />;
  if (!insights) return <EmptyState message="Không có dữ liệu" />;
  
  const { sentimentDistribution } = insights;
  
  return (
    <Card className="p-6">
      <h3 className="text-lg font-semibold mb-4">
        Phân tích cảm xúc ({insights.totalReviews} đánh giá)
      </h3>
      
      {/* Sentiment Bar Chart */}
      <div className="flex h-8 rounded-lg overflow-hidden mb-6">
        <div
          className="bg-green-500 flex items-center justify-center text-white text-sm font-medium"
          style={{ width: `${sentimentDistribution.positive}%` }}
        >
          {sentimentDistribution.positive > 10 && `${sentimentDistribution.positive.toFixed(1)}%`}
        </div>
        <div
          className="bg-yellow-500 flex items-center justify-center text-white text-sm font-medium"
          style={{ width: `${sentimentDistribution.neutral}%` }}
        >
          {sentimentDistribution.neutral > 10 && `${sentimentDistribution.neutral.toFixed(1)}%`}
        </div>
        <div
          className="bg-red-500 flex items-center justify-center text-white text-sm font-medium"
          style={{ width: `${sentimentDistribution.negative}%` }}
        >
          {sentimentDistribution.negative > 10 && `${sentimentDistribution.negative.toFixed(1)}%`}
        </div>
      </div>
      
      {/* Legend */}
      <div className="flex gap-4 mb-6 text-sm">
        <div className="flex items-center gap-2">
          <div className="w-3 h-3 bg-green-500 rounded" />
          <span>Tích cực ({sentimentDistribution.positive.toFixed(1)}%)</span>
        </div>
        <div className="flex items-center gap-2">
          <div className="w-3 h-3 bg-yellow-500 rounded" />
          <span>Trung lập ({sentimentDistribution.neutral.toFixed(1)}%)</span>
        </div>
        <div className="flex items-center gap-2">
          <div className="w-3 h-3 bg-red-500 rounded" />
          <span>Tiêu cực ({sentimentDistribution.negative.toFixed(1)}%)</span>
        </div>
      </div>
      
      {/* Top Keywords */}
      <div>
        <h4 className="text-sm font-medium mb-3">Từ khóa phổ biến</h4>
        <div className="flex flex-wrap gap-2">
          {insights.topKeywords.map(({ keyword, count }) => (
            <button
              key={keyword}
              onClick={() => onKeywordClick(keyword)}
              className="px-3 py-1 bg-blue-100 hover:bg-blue-200 text-blue-800 rounded-full text-sm transition-colors"
            >
              {keyword} <span className="font-semibold">({count})</span>
            </button>
          ))}
        </div>
      </div>
    </Card>
  );
};
```

### Frontend: SentimentBadge Component

**Location:** `web/src/components/merchant/SentimentBadge.tsx`

```typescript
interface SentimentBadgeProps {
  sentiment: 'POSITIVE' | 'NEUTRAL' | 'NEGATIVE';
  size?: 'sm' | 'md' | 'lg';
}

const sentimentConfig = {
  POSITIVE: {
    label: 'Tích cực',
    color: 'bg-green-100 text-green-800 border-green-200',
    icon: '😊'
  },
  NEUTRAL: {
    label: 'Trung lập',
    color: 'bg-yellow-100 text-yellow-800 border-yellow-200',
    icon: '😐'
  },
  NEGATIVE: {
    label: 'Tiêu cực',
    color: 'bg-red-100 text-red-800 border-red-200',
    icon: '😞'
  }
};

export const SentimentBadge: React.FC<SentimentBadgeProps> = ({
  sentiment,
  size = 'md'
}) => {
  const config = sentimentConfig[sentiment];
  
  const sizeClasses = {
    sm: 'px-2 py-0.5 text-xs',
    md: 'px-3 py-1 text-sm',
    lg: 'px-4 py-2 text-base'
  };
  
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full border font-medium ${config.color} ${sizeClasses[size]}`}
    >
      <span>{config.icon}</span>
      <span>{config.label}</span>
    </span>
  );
};
```

## Data Flow

### Review Creation and Analysis Flow

```
1. Customer creates review
   ↓
2. Backend ReviewService.createReview()
   ↓
3. Backend saves review to database
   ↓
4. Backend returns success response (non-blocking)
   ↓
5. Backend triggers @Async analyzeReviewAsync()
   ↓
6. Backend creates ReviewAnalysis with PROCESSING status
   ↓
7. Backend calls AI Service POST /ai/analyze-review
   ↓
8a. Success path:
    - AI Service calls Gemini API
    - Parses sentiment + keywords
    - Returns 200 OK with data
    - Backend updates ReviewAnalysis to COMPLETED
    - Backend sends SSE event to connected merchants
   ↓
8b. Failure path:
    - AI Service timeout/error
    - Returns 500 error
    - Backend updates ReviewAnalysis to FAILED
    - Backend queues for retry
```

### Retry Flow

```
1. Spring @Scheduled runs every hour
   ↓
2. Query ReviewAnalysis with status = FAILED
   ↓
3. For each failed analysis:
   - Check if older than 24 hours
     → If yes: mark PERMANENTLY_FAILED
     → If no: continue
   ↓
4. Increment retry_count
   ↓
5. Trigger analyzeReviewAsync() again
   ↓
6. Follow same success/failure path as initial analysis
```

### Real-Time Updates Flow

```
1. Merchant opens review insights page
   ↓
2. Frontend establishes EventSource connection
   GET /api/merchant/restaurants/{id}/review-insights/stream
   ↓
3. Backend creates SseEmitter and stores in SseEmitterManager
   ↓
4. When new analysis completes:
   - Backend calls sseManager.sendEvent()
   - Sends "analysis-completed" event
   ↓
5. Frontend receives event
   ↓
6. Frontend calls fetchInsights() to refresh data
   ↓
7. Frontend re-renders ReviewInsightsCard with new data
```

## Error Handling

### AI Service Errors

**Timeout (> 10 seconds):**
- First attempt times out
- Immediate retry once
- If retry times out: return 500 error
- Backend marks analysis as FAILED for later retry

**Gemini API Error:**
- Catch exception
- Immediate retry once
- If retry fails: return 500 error
- Backend marks analysis as FAILED

**Invalid Response:**
- If Gemini returns malformed JSON
- If sentiment is invalid
- If keywords count is not 3-5
- Return 500 error
- Backend marks analysis as FAILED

### Backend Errors

**AI Service Unavailable:**
- RestTemplate throws exception
- Catch and log error
- Mark analysis as FAILED
- Queue for retry
- Do not impact review creation

**Database Errors:**
- Transaction rollback on persistence failure
- Log error with review ID
- Return 500 to client if in synchronous path
- For async analysis: mark as FAILED and retry

**Authorization Errors:**
- JWT validation failure: return 401
- Ownership verification failure: return 403
- Clear error messages without exposing sensitive data

### Frontend Errors

**SSE Connection Failure:**
- EventSource fires onerror event
- Close existing connection
- Implement exponential backoff (1s, 2s, 4s, 8s, 16s, 30s max)
- Display "Connecting..." status to user
- After 5 failed attempts: show manual refresh button

**API Request Failure:**
- Network error: show toast "Lỗi kết nối mạng"
- 403 error: redirect to unauthorized page
- 500 error: show toast "Lỗi hệ thống, vui lòng thử lại"
- Display error state in component
- Provide retry button

**Data Validation Errors:**
- If API returns unexpected data structure
- Log to console
- Display fallback UI with "Dữ liệu không hợp lệ"
- Do not crash component

## Security Considerations

### Authentication & Authorization

- All API endpoints require valid JWT token
- Token validation in Spring Security filter chain
- Restaurant ownership verified in service layer before returning data
- SSE streams authenticated via cookie-based session

### API Key Protection

- Gemini API key stored in environment variable only
- Never logged or exposed in API responses
- Backend service acts as proxy between frontend and AI service
- API key rotation supported via environment variable update

### Input Validation

- Review text length limit: 2000 characters
- SQL injection prevented via parameterized queries
- XSS prevented via React's automatic escaping
- JSON deserialization limited to expected structure

### Rate Limiting

- AI Service: max 10 concurrent requests
- Backend API: rate limit per user (100 req/min)
- SSE connections: max 5 per restaurant
- Failed analysis retries: max 24 attempts over 24 hours

## Performance Optimization

### Async Processing

- Review analysis runs asynchronously via @Async
- Uses separate thread pool (10 threads)
- Review creation remains fast (< 100ms)
- Non-blocking for customer experience

### Database Indexing

- Index on review_analysis.review_id for fast lookups
- Index on review_analysis.status for retry query
- Index on review_analysis.analyzed_at for date filtering
- Composite index on (restaurant_id, analyzed_at) for insights query

### Caching Strategy

- Insights data cached for 5 minutes per restaurant
- Cache invalidated on new analysis completion
- Uses Spring @Cacheable annotation
- Reduces database load for frequent page views

### SSE Optimization

- Emitter timeout disabled (long-lived connection)
- Dead emitter cleanup on error/close
- Event batching: group multiple updates within 1 second
- Maximum 5 concurrent connections per restaurant

### Query Optimization

- Use projections to fetch only needed fields
- JOIN reviews and review_analysis in single query
- Keyword aggregation done in application layer (not DB)
- Pagination for large result sets

## Testing Strategy

### Unit Tests

**AI Service (Python):**
- `test_analyze_review_success()` - Valid input returns correct structure
- `test_analyze_review_empty_text()` - Empty text raises ValueError
- `test_analyze_review_timeout()` - Timeout after 10 seconds
- `test_analyze_review_retry()` - Retry once on failure
- `test_parse_response_invalid_sentiment()` - Invalid sentiment raises error
- `test_parse_response_wrong_keyword_count()` - Validates 3-5 keywords

**Backend (Java):**
- `testReviewAnalysisEntity()` - Entity creation and field access
- `testRepositoryFindByReviewId()` - Query returns correct records
- `testRepositoryFindFailedAnalyses()` - Returns failed analyses for retry
- `testServiceAnalyzeReviewAsync()` - Async method completes without blocking
- `testServiceRetryFailedAnalyses()` - Scheduled job processes failures
- `testServiceGetInsights()` - Aggregation calculations correct
- `testSseManagerSendEvent()` - Events sent to correct emitters

**Frontend (TypeScript):**
- `ReviewInsightsCard.test.tsx` - Renders with mock data
- `ReviewInsightsCard.test.tsx` - Handles loading and error states
- `ReviewInsightsCard.test.tsx` - Keyword click triggers filter
- `SentimentBadge.test.tsx` - Renders correct color for each sentiment
- `SentimentBadge.test.tsx` - Displays correct label for each sentiment

### Integration Tests

**AI Service:**
- Mock Gemini API responses
- Test endpoint with various Vietnamese texts
- Verify timeout behavior with slow mock
- Verify retry with flaky mock

**Backend:**
- Mock AI Service HTTP client
- Test full flow: review creation → analysis → persistence
- Test retry job with time mocking
- Test SSE event delivery
- Test insights API with filters

**Frontend:**
- Use React Testing Library with MSW (Mock Service Worker)
- Test SSE connection establishment
- Test real-time update on SSE event
- Test filter changes trigger API calls

### Manual Testing

1. Create 10+ Vietnamese reviews with varied content
2. Verify all reviews are analyzed automatically
3. Check sentiment distribution accuracy
4. Verify top keywords reflect review content
5. Test all filters (date, sentiment, rating, keyword)
6. Verify real-time updates when new review arrives
7. Test SSE reconnection by killing connection
8. Verify authorization (non-owner cannot access)
9. Test with AI service down (should queue for retry)
10. Verify retry job picks up failed analyses

## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system—essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

### Property 1: AI Response Structure Validation

*For any* valid Vietnamese review text submitted to the AI service, the successful response SHALL contain exactly one sentiment value from the set {POSITIVE, NEUTRAL, NEGATIVE} and an array of 3 to 5 Vietnamese keywords.

**Validates: Requirements 1.2**

### Property 2: Input Validation Rejection

*For any* input text that is null, empty string, or contains only whitespace characters, the AI service SHALL reject the request and return a 400 status code with validation error message.

**Validates: Requirements 1.6**

### Property 3: Successful Analysis Persistence

*For any* review analysis that completes successfully, the Backend Service SHALL persist exactly one ReviewAnalysis record with status COMPLETED, a valid analyzed_at timestamp, the returned sentiment value, and the returned keywords array as JSON string.

**Validates: Requirements 2.3**

### Property 4: Failed Analysis Persistence and Queuing

*For any* review analysis that fails due to timeout or API error, the Backend Service SHALL persist exactly one ReviewAnalysis record with status FAILED, store the error message, and ensure the record is retrievable by the retry queue query.

**Validates: Requirements 2.4**

### Property 5: Analysis History Management

*For any* review that undergoes multiple analysis attempts, the Backend Service SHALL maintain all analysis records ordered by analyzed_at timestamp in descending order, such that querying by review_id returns the complete history with the most recent analysis first.

**Validates: Requirements 2.6, 2.7**

### Property 6: Filter Correctness

*For any* combination of filters applied to the insights API (date range, sentiment, minimum rating, keyword search), all reviews included in the aggregation SHALL satisfy every specified filter condition, and no review that satisfies all conditions SHALL be excluded.

**Validates: Requirements 3.4, 3.5, 3.6, 3.7**

### Property 7: Response Structure Integrity

*For any* successful insights API request, the response SHALL contain a totalReviews count matching the number of filtered reviews, sentimentDistribution percentages that sum to 100.0, and topKeywords array sorted by frequency in descending order with at most 10 entries.

**Validates: Requirements 3.3**

### Property 8: Sentiment Badge Rendering

*For any* review displayed in the frontend with sentiment value POSITIVE, NEUTRAL, or NEGATIVE, the SentimentBadge component SHALL render with the corresponding color (green for POSITIVE, yellow for NEUTRAL, red for NEGATIVE) and appropriate label.

**Validates: Requirements 5.5**

## Deployment Considerations

### Environment Variables

**AI Service (.env):**
```
GEMINI_API_KEY=your_actual_api_key_here
LOG_LEVEL=INFO
TIMEOUT_SECONDS=10
MAX_CONCURRENT_REQUESTS=10
```

**Backend (application.yml):**
```yaml
ai:
  service:
    url: http://localhost:8000
    timeout: 15000  # 15 seconds (includes network + processing)

spring:
  task:
    execution:
      pool:
        core-size: 10
        max-size: 20
        queue-capacity: 100
```

### Database Migration

```sql
-- V8__create_review_analysis.sql
CREATE TABLE IF NOT EXISTS review_analysis (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    review_id BIGINT NOT NULL,
    sentiment ENUM('POSITIVE', 'NEUTRAL', 'NEGATIVE') NOT NULL,
    keywords JSON NOT NULL,
    analyzed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status ENUM('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED', 'PERMANENTLY_FAILED') NOT NULL,
    error_message TEXT,
    retry_count INT NOT NULL DEFAULT 0,
    last_retry_at TIMESTAMP NULL,
    INDEX idx_review_id (review_id),
    INDEX idx_status (status),
    INDEX idx_analyzed_at (analyzed_at),
    FOREIGN KEY (review_id) REFERENCES reviews(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

### Docker Compose Integration

Update existing docker-compose.yml:

```yaml
services:
  ai-service:
    environment:
      - GEMINI_API_KEY=${GEMINI_API_KEY}
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8000/health"]
      interval: 30s
      timeout: 5s
      retries: 3
  
  backend:
    environment:
      - AI_SERVICE_URL=http://ai-service:8000
    depends_on:
      ai-service:
        condition: service_healthy
```

### Monitoring

**Metrics to Track:**
- AI service response time (p50, p95, p99)
- AI service success/failure rate
- Retry queue size
- SSE active connections count
- Review analysis completion rate
- Average time from review creation to analysis completion

**Logging:**
- All AI service requests with request IDs
- Analysis success/failure with review IDs
- Retry attempts with timestamps
- SSE connection lifecycle events
- API authorization failures

## Future Enhancements

1. **Multi-language Support**: Extend beyond Vietnamese to English, Chinese
2. **Sentiment Trends**: Dashboard showing sentiment changes over time
3. **Comparative Analytics**: Compare sentiment with competitor restaurants
4. **Alert System**: Notify merchant when negative sentiment exceeds threshold
5. **Keyword Clustering**: Group related keywords using NLP techniques
6. **Review Response Suggestions**: AI-generated response templates based on sentiment
7. **Export Reports**: PDF/Excel export of insights for business analysis
8. **A/B Testing**: Test different AI prompts to improve accuracy
