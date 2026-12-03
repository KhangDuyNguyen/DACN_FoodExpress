# TUẦN 8 - AI REVIEW SENTIMENT ANALYSIS

**Student**: Trần Xuân Dưỡng (2380614779)  
**Deadline**: 05/12/2026  
**Status**: 🟡 In Progress (30%)

---

## ✅ Completed (Phase 1)

### 1. Specification Documents
- ✅ `requirements.md` (504 lines) - Full requirements with user stories
- ✅ `design.md` (40KB) - Technical architecture and API design
- ✅ `tasks.md` (26KB) - Detailed implementation tasks

### 2. AI Service (Python/FastAPI)
- ✅ `review_analyzer.py` - ReviewAnalyzer class with:
  - Gemini 1.5 Flash API integration
  - Async analysis with 10s timeout
  - Retry logic (1 retry with 2s delay)
  - Fallback to NEUTRAL on error
  - JSON parsing and validation
- ✅ `routers/review_analysis.py` - FastAPI endpoint:
  - `POST /ai/analyze-review`
  - Request/Response models
  - Error handling (400/500)
  - Request ID tracking
  - Latency logging

### 3. Backend (Spring Boot)
- ✅ `ReviewAnalysis.java` - Entity record
- ✅ `ReviewAnalysisRepository.java` - Repository with:
  - `save()` - Insert analysis result
  - `findByReviewId()` - Get analysis for review
  - `findByRestaurantId()` - Get all analysis for restaurant
  - `countBySentiment()` - Aggregate stats

---

## 🔄 In Progress (Phase 2)

### 4. Backend Service Layer
- ⏳ `ReviewAnalysisService.java` - Business logic:
  - `analyzeReview()` - Call AI service async
  - `getInsights()` - Aggregate stats and keywords
- ⏳ `AiServiceClient.java` - HTTP client for AI service
- ⏳ Update `ReviewService.java` - Trigger analysis after review creation

### 5. Backend API
- ⏳ `ReviewInsightsController.java`:
  - `GET /api/merchant/restaurants/{id}/review-insights`
  - Authorization check (owner only)
  - Date range filtering

---

## 📋 TODO (Phase 3)

### 6. Frontend Components
- ⏳ `ReviewInsightsCard.tsx` - Dashboard card:
  - Sentiment distribution (% bars)
  - Top keywords display
  - Date range filter (7d/30d/90d)
- ⏳ `SentimentBadge.tsx` - Badge component (green/yellow/red)
- ⏳ Update `MerchantReviewsPage.tsx`:
  - Add InsightsCard at top
  - Show badges on each review
  - Add sentiment filter dropdown

### 7. Testing
- ⏳ Unit tests for AI service
- ⏳ Unit tests for backend service
- ⏳ Integration tests (API)
- ⏳ Manual testing with demo data

### 8. Demo Preparation
- ⏳ Create Gemini API key
- ⏳ Seed 15+ demo reviews
- ⏳ Test full flow end-to-end
- ⏳ Record demo video

---

## 🛠️ Technical Stack

| Component | Technology | Status |
|-----------|-----------|--------|
| AI Model | Google Gemini 1.5 Flash | ✅ Integrated |
| AI Service | Python 3.11 + FastAPI | ✅ Implemented |
| Backend | Spring Boot 3 + Java 21 | 🟡 50% Done |
| Frontend | React 19 + TypeScript | ⏳ Not Started |
| Database | MySQL 8.4 (table exists) | ✅ Ready |

---

## 📊 Progress Breakdown

```
Specification:  ████████████████████████████████████████ 100% ✅
AI Service:     ████████████████████████████████████████ 100% ✅
Backend:        ████████████████████░░░░░░░░░░░░░░░░░░░░  50% 🟡
Frontend:       ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░   0% ⏳
Testing:        ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░   0% ⏳

Overall:        ████████░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░  30% 🟡
```

---

## 🚧 Blockers & Dependencies

### Blocked:
- ❌ Gemini API Key chưa có → Cần tạo tại https://ai.google.dev/
- ❌ Demo data chưa seed → Cần 15+ reviews để test

### Next Steps (Prioritized):
1. **Get Gemini API Key** (5 mins) - Critical blocker
2. **Complete Backend Service** (3 hours)
3. **Complete Backend API** (2 hours)
4. **Build Frontend Components** (4 hours)
5. **Testing & Demo** (2 hours)

**Estimated Remaining Time**: 11 hours  
**Can Complete By**: 04/12/2026 (1 day before deadline)

---

## 📁 Files Created

### Specifications
- `.kiro/specs/tuan8-ai-review-analysis/requirements.md`
- `.kiro/specs/tuan8-ai-review-analysis/design.md`
- `.kiro/specs/tuan8-ai-review-analysis/tasks.md`

### AI Service
- `ai-service/app/review_analyzer.py`
- `ai-service/app/routers/review_analysis.py`

### Backend
- `backend/src/main/java/vn/hutech/fooddelivery/review_analysis/ReviewAnalysis.java`
- `backend/src/main/java/vn/hutech/fooddelivery/review_analysis/ReviewAnalysisRepository.java`

---

## 🎯 Success Criteria

- [ ] AI service phân tích được review tiếng Việt
- [ ] Review mới tự động được phân tích (async)
- [ ] Dashboard hiển thị sentiment % và keywords
- [ ] Review list có sentiment badges
- [ ] API key không bị expose ra frontend
- [ ] Demo với 15+ reviews thành công

---

**Last Updated**: 03/12/2026 20:50  
**Next Session**: Complete Backend Service & API
