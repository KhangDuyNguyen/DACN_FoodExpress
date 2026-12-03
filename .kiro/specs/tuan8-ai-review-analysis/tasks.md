# Implementation Plan: AI Review Sentiment Analysis

## Overview

This plan implements the AI Review Sentiment Analysis feature through three parallel tracks: AI Service (Python/FastAPI), Backend Service (Java/Spring Boot), and Frontend Application (TypeScript/React). The implementation follows an incremental approach with early integration points and comprehensive testing. The system will analyze Vietnamese review text using Google Gemini AI, persist results with full history tracking, provide real-time updates via Server-Sent Events, and display actionable insights to restaurant merchants.

## Tasks

- [ ] 1. Set up foundational data structures and configuration
  - Create ReviewAnalysis entity with all required fields (id, review_id, sentiment, keywords, analyzed_at, status, error_message, retry_count, last_retry_at)
  - Create Sentiment enum (POSITIVE, NEUTRAL, NEGATIVE)
  - Create AnalysisStatus enum (PENDING, PROCESSING, COMPLETED, FAILED, PERMANENTLY_FAILED)
  - Add database migration script V8__create_review_analysis.sql with indexes
  - Configure AI service URL and timeout in application.yml
  - Configure async task executor thread pool in Spring configuration
  - _Requirements: 2.1, 7.2_

- [ ]* 1.1 Write unit tests for entity and enums
  - Test ReviewAnalysis entity field access and setters
  - Test enum value validation
  - _Requirements: 8.2_

- [ ] 2. Implement AI service review analysis endpoint
  - [ ] 2.1 Create ReviewAnalyzer class in ai-service/app/review_analyzer.py
    - Implement __init__ with Gemini API key and model initialization
    - Implement analyze_review() async method with timeout (10 seconds)
    - Implement _build_prompt() for Vietnamese review analysis
    - Implement _call_gemini() with asyncio.wait_for for timeout control
    - Implement _parse_response() with JSON extraction and validation
    - Add retry logic: catch timeout/error on first attempt, retry once immediately
    - Raise ValueError for empty/None text
    - Raise TimeoutError after retry timeout
    - Raise APIError for API failures after retry
    - _Requirements: 1.1, 1.3, 1.4, 1.5, 1.6_
  
  - [ ]* 2.2 Write property test for response structure validation
    - **Property 1: AI Response Structure Validation**
    - Generate random Vietnamese review texts
    - Verify all successful responses contain valid sentiment (POSITIVE/NEUTRAL/NEGATIVE) and 3-5 keywords
    - **Validates: Requirements 1.2**
  
  - [ ]* 2.3 Write property test for input validation rejection
    - **Property 2: Input Validation Rejection**
    - Generate various invalid inputs (null, empty string, whitespace-only strings)
    - Verify all return ValueError / 400 status code
    - **Validates: Requirements 1.6**
  
  - [ ] 2.4 Create FastAPI router in ai-service/app/routers/review_analysis.py
    - Define AnalyzeRequest Pydantic model with text field
    - Define AnalyzeResponse Pydantic model with status and data fields
    - Implement POST /ai/analyze-review endpoint
    - Handle ValueError → 400 Bad Request
    - Handle TimeoutError/APIError → 500 Internal Server Error
    - Add request logging with request IDs
    - Add response logging with timing information
    - _Requirements: 1.1, 1.2, 1.5, 1.6, 7.5_
  
  - [ ] 2.5 Register review_analysis router in ai-service/app/main.py
    - Import review_analysis router
    - Add app.include_router(review_analysis.router)
    - _Requirements: 1.1_
  
  - [ ]* 2.6 Write unit tests for AI service endpoint
    - Test success case with mocked Gemini API
    - Test timeout scenario with slow mock (> 10s)
    - Test retry scenario (fail once, succeed on retry)
    - Test validation error with empty text
    - Test API error after exhausted retry
    - _Requirements: 8.1_

- [ ] 3. Checkpoint - Verify AI service works independently
  - Start AI service with `python -m uvicorn app.main:app --reload`
  - Manually test POST /ai/analyze-review with curl/Postman
  - Verify successful analysis returns correct JSON structure
  - Verify timeout handling (use very long text to trigger timeout)
  - Verify validation error with empty text
  - Ensure all tests pass with `pytest`

- [ ] 4. Implement backend review analysis repository
  - [ ] 4.1 Create ReviewAnalysisRepository.java
    - Implement save(ReviewAnalysis) using NamedParameterJdbcTemplate
    - Implement findByReviewId(Long) returning List<ReviewAnalysis> ordered by analyzed_at DESC
    - Implement findFailedAnalyses(int limit) returning up to limit FAILED records
    - Implement findRestaurantIdByReviewId(Long) joining reviews table
    - Implement findReviewTextById(Long) joining reviews table
    - Implement findByRestaurantIdWithFilters() with dynamic query building for date, sentiment, rating, keyword filters
    - Use MapSqlParameterSource for all parameterized queries
    - Add logging for all database operations
    - _Requirements: 2.1, 2.7, 3.4, 3.5, 3.6, 3.7_
  
  - [ ]* 4.2 Write property test for history management
    - **Property 5: Analysis History Management**
    - Generate random review with multiple analysis records at different timestamps
    - Verify findByReviewId returns all records ordered by analyzed_at descending
    - Verify most recent analysis is always first
    - **Validates: Requirements 2.6, 2.7**
  
  - [ ]* 4.3 Write property test for filter correctness
    - **Property 6: Filter Correctness**
    - Generate random set of reviews with varied dates, sentiments, ratings, keywords
    - Apply random filter combinations
    - Verify all returned reviews satisfy filter conditions
    - Verify no matching reviews are excluded
    - **Validates: Requirements 3.4, 3.5, 3.6, 3.7**
  
  - [ ]* 4.4 Write unit tests for repository methods
    - Test save creates new record with correct values
    - Test findByReviewId returns empty list when no records exist
    - Test findFailedAnalyses respects limit parameter
    - Test findByRestaurantIdWithFilters with each filter type individually
    - _Requirements: 8.2_

- [ ] 5. Implement backend SSE manager for real-time updates
  - [ ] 5.1 Create SseEmitterManager.java component
    - Implement ConcurrentHashMap<Long, List<SseEmitter>> for restaurant → emitters mapping
    - Implement createEmitter(Long restaurantId) returning SseEmitter with no timeout
    - Register onCompletion, onTimeout, onError callbacks to call removeEmitter
    - Implement sendEvent(Long restaurantId, String eventName, Object data)
    - Iterate through emitters, send SseEmitter.event() with name and data
    - Catch IOException, collect dead emitters, remove after iteration
    - Implement removeEmitter(Long restaurantId, SseEmitter emitter)
    - Add logging for emitter lifecycle (created, removed, event sent)
    - _Requirements: 4.2_
  
  - [ ]* 5.2 Write unit tests for SSE manager
    - Test createEmitter stores emitter in map
    - Test sendEvent delivers to all registered emitters for restaurant
    - Test dead emitters are removed after send failure
    - Test emitter cleanup on completion/timeout/error callbacks
    - _Requirements: 8.2_

- [ ] 6. Implement backend review analysis service with async processing
  - [ ] 6.1 Create ReviewAnalysisService.java
    - Inject ReviewAnalysisRepository, RestTemplate (for AI service), SseEmitterManager
    - Inject @Value("${ai.service.url}") String aiServiceUrl
    - Create ObjectMapper for JSON serialization
    - Implement @Async analyzeReviewAsync(Long reviewId, String reviewText) returning CompletableFuture<Void>
    - Create ReviewAnalysis with status PROCESSING, save to database
    - Call callAiService(reviewText) helper method
    - On success: update sentiment, keywords (as JSON string), status COMPLETED, save, send SSE event "analysis-completed"
    - On exception: update status FAILED, errorMessage, lastRetryAt, save, log error
    - Add logging with review ID for all steps
    - Implement callAiService(String text) returning AnalysisResponse
    - Build HttpEntity with JSON body {"text": text}
    - POST to aiServiceUrl + "/ai/analyze-review"
    - Parse AiServiceResponse and extract data
    - Throw RuntimeException if status != 200 or body is null
    - _Requirements: 2.2, 2.3, 2.4, 7.1, 7.6_
  
  - [ ]* 6.2 Write property test for successful analysis persistence
    - **Property 3: Successful Analysis Persistence**
    - Generate random successful AI service responses
    - Call analyzeReviewAsync for each
    - Verify all create exactly one COMPLETED record with correct sentiment, keywords, timestamp
    - **Validates: Requirements 2.3**
  
  - [ ]* 6.3 Write property test for failed analysis persistence
    - **Property 4: Failed Analysis Persistence and Queuing**
    - Mock AI service to return errors
    - Generate random failure scenarios
    - Verify all create FAILED records with error messages
    - Verify all failed records are retrievable by retry query
    - **Validates: Requirements 2.4**
  
  - [ ] 6.3 Implement scheduled retry job
    - Annotate method with @Scheduled(cron = "0 0 * * * *") for hourly execution
    - Query repository.findFailedAnalyses(50)
    - For each failed analysis:
      - Calculate cutoff = Instant.now().minus(24, ChronoUnit.HOURS)
      - If lastRetryAt before cutoff: set status PERMANENTLY_FAILED, save, log warning, continue
      - Otherwise: increment retryCount, update lastRetryAt, save
      - Fetch review text from repository
      - Call analyzeReviewAsync(reviewId, reviewText)
    - Log job start, completion, and count of processed reviews
    - _Requirements: 2.5, 7.3, 7.4_
  
  - [ ] 6.4 Implement getInsights(Long restaurantId, InsightsFilterDto filter) method
    - Call repository.findByRestaurantIdWithFilters() with all filter parameters
    - Calculate total count
    - Group by sentiment, count occurrences
    - Calculate percentages: (count / total) * 100.0
    - Create SentimentDistributionDto with positive, neutral, negative percentages
    - Parse keywords JSON from each record into List<String>
    - Aggregate keyword frequencies using HashMap<String, Long>
    - Sort by frequency descending, take top 10
    - Create List<KeywordCountDto>
    - Return ReviewInsightsDto(total, distribution, topKeywords)
    - Add logging for query timing
    - _Requirements: 3.3_
  
  - [ ]* 6.5 Write property test for response structure integrity
    - **Property 7: Response Structure Integrity**
    - Generate random sets of reviews with analyses
    - Call getInsights for each
    - Verify totalReviews matches filtered count
    - Verify sentiment percentages sum to 100.0
    - Verify topKeywords sorted descending by frequency, max 10 entries
    - **Validates: Requirements 3.3**
  
  - [ ]* 6.6 Write integration tests for service
    - Mock AI service HTTP client with WireMock
    - Test successful analysis flow: analyzeReviewAsync → AI service call → persistence → SSE event
    - Test failure flow: AI service error → FAILED status → queued for retry
    - Test retry job: create FAILED record, run scheduled method, verify re-analysis
    - Test getInsights with various filters
    - _Requirements: 8.3_

- [ ] 7. Checkpoint - Verify backend service layer works
  - Run unit tests: `mvn test`
  - Run integration tests with mocked AI service
  - Verify async analysis doesn't block main thread (add timing logs)
  - Manually trigger retry job and verify it processes FAILED records
  - Verify SSE events are sent when analysis completes

- [ ] 8. Implement backend REST API controllers
  - [ ] 8.1 Create ReviewInsightsController.java
    - Annotate with @RestController and @Tag for Swagger documentation
    - Inject ReviewAnalysisService and SseEmitterManager
    - Implement GET /api/merchant/restaurants/{id}/review-insights
    - Extract authenticated user from SecurityContextHolder
    - Verify user owns restaurant (call existing ownership verification)
    - If not owner: throw ResponseStatusException(FORBIDDEN)
    - Parse query parameters: startDate, endDate, sentiment, minRating, keyword
    - Build InsightsFilterDto
    - Call reviewAnalysisService.getInsights(restaurantId, filter)
    - Return ReviewInsightsDto
    - Add @PreAuthorize("hasRole('MERCHANT')") annotation
    - _Requirements: 3.1, 3.2, 3.8, 6.1, 6.2, 6.3_
  
  - [ ] 8.2 Implement GET /api/merchant/restaurants/{id}/review-insights/stream endpoint
    - Extract authenticated user and verify ownership (same as 8.1)
    - Call sseEmitterManager.createEmitter(restaurantId)
    - Return SseEmitter
    - Add @PreAuthorize("hasRole('MERCHANT')") annotation
    - _Requirements: 4.1_
  
  - [ ]* 8.3 Write integration tests for controllers
    - Use @WebMvcTest with mocked service
    - Test insights endpoint with valid authentication and ownership
    - Test insights endpoint returns 403 for non-owner
    - Test insights endpoint returns 401 without authentication
    - Test SSE stream endpoint establishes connection
    - Test SSE stream endpoint returns 403 for non-owner
    - _Requirements: 8.3_

- [ ] 9. Integrate review analysis into existing review creation flow
  - [ ] 9.1 Modify ReviewService.createReview() method
    - After successfully saving review to database
    - Inject ReviewAnalysisService
    - Call reviewAnalysisService.analyzeReviewAsync(review.getId(), review.getComment())
    - Do NOT await the CompletableFuture (keep it non-blocking)
    - Add logging: "Triggered async analysis for review {id}"
    - _Requirements: 2.2, 7.1_
  
  - [ ]* 9.2 Write integration test for review creation with analysis trigger
    - Mock AI service to be slow (simulate unavailability)
    - Create review via ReviewService
    - Verify review creation completes quickly (< 100ms)
    - Verify ReviewAnalysis record created with PROCESSING or FAILED status
    - _Requirements: 7.1, 8.3_

- [ ] 10. Checkpoint - Verify backend end-to-end flow
  - Start backend application: `./mvnw spring-boot:run`
  - Start AI service: `python -m uvicorn app.main:app --reload`
  - Create a test review via API
  - Verify review is created successfully
  - Check database: verify review_analysis record exists
  - Wait for async analysis to complete
  - Query insights API: verify sentiment and keywords appear
  - Test SSE stream with curl or browser EventSource
  - Verify real-time event is sent when new analysis completes

- [ ] 11. Implement frontend data types and API client
  - [ ] 11.1 Create TypeScript types in web/src/types/reviewAnalysis.ts
    - Define Sentiment type: 'POSITIVE' | 'NEUTRAL' | 'NEGATIVE'
    - Define SentimentDistribution interface: { positive: number, neutral: number, negative: number }
    - Define KeywordCount interface: { keyword: string, count: number }
    - Define ReviewInsightsData interface: { totalReviews: number, sentimentDistribution: SentimentDistribution, topKeywords: KeywordCount[] }
    - Define InsightsFilter interface: { startDate?: string, endDate?: string, sentiment?: Sentiment, minRating?: number, keyword?: string }
    - _Requirements: 3.3, 5.1_
  
  - [ ] 11.2 Create API client in web/src/api/reviewInsights.ts
    - Implement fetchInsights(restaurantId: number, filters: InsightsFilter): Promise<ReviewInsightsData>
    - Build URLSearchParams from filters
    - Fetch from `/api/merchant/restaurants/${restaurantId}/review-insights?${params}`
    - Include Authorization header with Bearer token
    - Parse JSON response
    - Handle errors: 401 → redirect to login, 403 → show unauthorized message, 500 → throw error
    - Implement createEventSource(restaurantId: number): EventSource
    - Create EventSource for SSE stream endpoint
    - Set withCredentials: true for authentication
    - Return EventSource instance
    - _Requirements: 3.1, 4.1_

- [ ] 12. Implement frontend SentimentBadge component
  - [ ] 12.1 Create web/src/components/merchant/SentimentBadge.tsx
    - Define SentimentBadgeProps: { sentiment: Sentiment, size?: 'sm' | 'md' | 'lg' }
    - Define sentimentConfig object mapping sentiment to { label, color, icon }
    - POSITIVE → { label: 'Tích cực', color: 'bg-green-100 text-green-800 border-green-200', icon: '😊' }
    - NEUTRAL → { label: 'Trung lập', color: 'bg-yellow-100 text-yellow-800 border-yellow-200', icon: '😐' }
    - NEGATIVE → { label: 'Tiêu cực', color: 'bg-red-100 text-red-800 border-red-200', icon: '😞' }
    - Define sizeClasses mapping size to Tailwind classes
    - Render span with dynamic classes: config.color + sizeClasses[size]
    - Display icon and label inside span
    - _Requirements: 5.5_
  
  - [ ]* 12.2 Write property test for sentiment badge rendering
    - **Property 8: Sentiment Badge Rendering**
    - Render component with each sentiment value
    - Verify POSITIVE renders green background
    - Verify NEUTRAL renders yellow background
    - Verify NEGATIVE renders red background
    - Verify correct label appears for each
    - **Validates: Requirements 5.5**
  
  - [ ]* 12.3 Write unit tests for SentimentBadge component
    - Test rendering with each sentiment value
    - Test size prop affects rendered classes
    - Test correct icon and label displayed
    - _Requirements: 8.4_

- [ ] 13. Implement frontend ReviewInsightsCard component
  - [ ] 13.1 Create web/src/components/merchant/ReviewInsightsCard.tsx
    - Define ReviewInsightsProps: { restaurantId: number, filters: InsightsFilter, onKeywordClick: (keyword: string) => void }
    - Add state: insights (ReviewInsightsData | null), loading (boolean)
    - Add useEffect for fetching insights when restaurantId or filters change
    - Call fetchInsights from API client, set loading states
    - Add useEffect for establishing SSE connection
    - Create EventSource with createEventSource(restaurantId)
    - Listen to 'analysis-completed' event → call fetchInsights()
    - Listen to 'insights-updated' event → setInsights(JSON.parse(e.data))
    - On onerror → close connection, implement exponential backoff reconnection (1s, 2s, 4s, 8s, 16s, 30s max)
    - Clean up: close EventSource on component unmount
    - Render loading skeleton when loading is true
    - Render empty state when insights is null
    - Render card with title showing totalReviews count
    - Render horizontal sentiment bar chart with three colored sections (green, yellow, red)
    - Each section width = `${percentage}%`, show percentage text if > 10%
    - Render legend with colored squares and percentage labels
    - Render "Từ khóa phổ biến" section with clickable chips
    - Each chip: keyword + count in badge, onClick calls onKeywordClick(keyword)
    - Style chips with hover effect and transition
    - _Requirements: 4.1, 4.3, 4.4, 5.1, 5.2, 5.3, 5.4_
  
  - [ ]* 13.2 Write unit tests for ReviewInsightsCard component
    - Test loading state renders skeleton
    - Test empty state renders message
    - Test successful data renders bar chart with correct widths
    - Test keyword click triggers onKeywordClick callback
    - Test SSE connection established on mount
    - Use Mock Service Worker (MSW) to mock API responses
    - _Requirements: 8.4_

- [ ] 14. Implement frontend MerchantReviewsPage with insights and filters
  - [ ] 14.1 Update web/src/pages/merchant/MerchantReviewsPage.tsx
    - Add state for InsightsFilter (startDate, endDate, sentiment, minRating, keyword)
    - Add ReviewInsightsCard at top of page, pass restaurantId and filters
    - Implement onKeywordClick: update keyword filter state
    - Add filter controls section below ReviewInsightsCard:
      - Date range pickers for startDate and endDate (use library like react-datepicker)
      - Sentiment dropdown: options: All, Positive, Neutral, Negative
      - Minimum rating slider: range 1-5 stars (use library like rc-slider)
      - Keyword search input with debounce (300ms)
    - On any filter change: update filter state (triggers insights refetch via useEffect)
    - Update existing reviews list rendering:
      - For each review, add SentimentBadge component
      - Query review_analysis.sentiment from backend (modify existing reviews API if needed)
      - Pass sentiment prop to SentimentBadge
    - Add empty state when no reviews match filters: "Không có đánh giá phù hợp"
    - _Requirements: 5.1, 5.4, 5.5, 5.6, 5.7, 5.8_
  
  - [ ]* 14.2 Write integration test for MerchantReviewsPage
    - Render page with MSW mocking insights and reviews APIs
    - Test filter changes trigger API calls
    - Test keyword chip click updates filter and reviews list
    - Test SSE event updates insights display
    - Test empty state displayed when no results
    - _Requirements: 8.4_

- [ ] 15. Add error handling and user feedback
  - [ ] 15.1 Add error boundaries to React components
    - Wrap ReviewInsightsCard and MerchantReviewsPage with ErrorBoundary
    - Display user-friendly error message on component crash
    - Log errors to console for debugging
    - _Requirements: 5.8_
  
  - [ ] 15.2 Add toast notifications for API errors
    - Install toast library (react-hot-toast or similar)
    - On API error: show toast with appropriate message
    - Network error: "Lỗi kết nối mạng"
    - 403 error: "Bạn không có quyền truy cập"
    - 500 error: "Lỗi hệ thống, vui lòng thử lại"
    - On SSE connection failure after 5 retries: show toast "Mất kết nối thời gian thực" with manual refresh button
    - _Requirements: 4.4_

- [ ] 16. Final checkpoint - End-to-end manual testing
  - Start all services: AI service, backend, database, frontend
  - Log in as merchant user
  - Navigate to restaurant reviews page
  - Verify ReviewInsightsCard displays with zero reviews initially
  - Create 10+ test reviews with varied Vietnamese text:
    - 5 positive reviews (e.g., "Món ăn rất ngon, shipper nhanh")
    - 3 neutral reviews (e.g., "Bình thường, không có gì đặc biệt")
    - 2 negative reviews (e.g., "Đồ ăn nguội, giao hàng chậm")
  - Wait for AI analysis to complete (watch backend logs)
  - Verify insights update in real-time (no page refresh needed)
  - Verify sentiment distribution shows approximately 50% positive, 30% neutral, 20% negative
  - Verify top keywords include "món ăn ngon", "shipper nhanh", "giao hàng chậm"
  - Click a keyword chip, verify reviews list filters
  - Test date range filter: select last 7 days, verify older reviews excluded
  - Test sentiment filter: select "Positive", verify only positive reviews shown
  - Test minimum rating filter: set to 4 stars, verify 1-3 star reviews excluded
  - Test keyword search: type "ngon", verify results contain keyword
  - Test authorization: try accessing another restaurant's insights → verify 403 error
  - Test SSE reconnection: kill backend, restart, verify frontend reconnects automatically
  - Test AI service failure: stop AI service, create review, verify review creation succeeds, verify retry queue picks it up after restart
  - Verify all browser console logs are clean (no errors)
  - _Requirements: 8.5, 8.6_

- [ ] 17. Performance optimization and caching
  - [ ] 17.1 Add caching to insights API
    - Annotate getInsights() with @Cacheable("reviewInsights")
    - Cache key: restaurantId + filter parameters
    - TTL: 5 minutes
    - Add @CacheEvict on new analysis completion
    - _Requirements: 7.8 (Performance Optimization section)_
  
  - [ ] 17.2 Optimize frontend rendering
    - Add React.memo to SentimentBadge component
    - Add useMemo for keyword frequency calculations in ReviewInsightsCard
    - Add debounce to keyword search input (300ms)
    - Lazy load MerchantReviewsPage route
    - _Requirements: 5.7_

- [ ] 18. Documentation and deployment preparation
  - [ ] 18.1 Update API documentation
    - Add Swagger annotations to ReviewInsightsController
    - Document request/response schemas
    - Add example responses
    - Document authentication requirements
    - _Requirements: 3.1, 4.1_
  
  - [ ] 18.2 Create deployment guide
    - Document environment variables needed (GEMINI_API_KEY, AI_SERVICE_URL)
    - Document database migration steps
    - Add docker-compose configuration for health checks
    - Add monitoring recommendations (metrics to track)
    - Create troubleshooting guide for common issues
    - _Requirements: 7.5, 7.6_
  
  - [ ] 18.3 Update README files
    - Update ai-service/README.md with analyze-review endpoint documentation
    - Update backend/README.md with review analysis feature description
    - Update web/README.md with new components and pages
    - Add architecture diagram to main README.md

## Notes

- Tasks marked with `*` are optional property-based tests and can be skipped for faster MVP
- Each task references specific requirements for traceability
- Checkpoints ensure incremental validation and early error detection
- Property tests validate universal correctness properties from the design document
- Integration tests verify end-to-end flows with mocked dependencies
- Manual testing ensures the feature works in realistic scenarios with actual Vietnamese text
- The implementation follows a layered approach: AI service → Backend service → Frontend UI
- Real-time updates via SSE provide a modern user experience without polling
- Async processing ensures review creation remains fast regardless of AI service performance
- The retry mechanism with 24-hour window ensures high reliability despite transient failures

## Task Dependency Graph

```json
{
  "waves": [
    { "id": 0, "tasks": ["1"] },
    { "id": 1, "tasks": ["1.1", "2.1"] },
    { "id": 2, "tasks": ["2.2", "2.3", "2.4"] },
    { "id": 3, "tasks": ["2.5"] },
    { "id": 4, "tasks": ["2.6", "3"] },
    { "id": 5, "tasks": ["4.1", "5.1"] },
    { "id": 6, "tasks": ["4.2", "4.3", "4.4", "5.2"] },
    { "id": 7, "tasks": ["6.1"] },
    { "id": 8, "tasks": ["6.2", "6.3", "6.4"] },
    { "id": 9, "tasks": ["6.5", "6.6", "7"] },
    { "id": 10, "tasks": ["8.1", "8.2"] },
    { "id": 11, "tasks": ["8.3", "9.1"] },
    { "id": 12, "tasks": ["9.2", "10"] },
    { "id": 13, "tasks": ["11.1", "11.2"] },
    { "id": 14, "tasks": ["12.1"] },
    { "id": 15, "tasks": ["12.2", "12.3"] },
    { "id": 16, "tasks": ["13.1"] },
    { "id": 17, "tasks": ["13.2"] },
    { "id": 18, "tasks": ["14.1"] },
    { "id": 19, "tasks": ["14.2", "15.1", "15.2"] },
    { "id": 20, "tasks": ["16"] },
    { "id": 21, "tasks": ["17.1", "17.2"] },
    { "id": 22, "tasks": ["18.1", "18.2", "18.3"] }
  ]
}
```
