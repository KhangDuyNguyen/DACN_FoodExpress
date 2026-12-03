# Requirements Document: AI Review Sentiment Analysis

## Introduction

The AI Review Sentiment Analysis feature enables restaurant merchants to gain insights from customer reviews through automated sentiment analysis and keyword extraction. The system analyzes Vietnamese review text using Google Gemini AI to determine sentiment (POSITIVE, NEUTRAL, NEGATIVE) and extract key themes, providing merchants with actionable business intelligence. The feature operates asynchronously to ensure review creation remains fast and reliable, with automatic retry mechanisms for failed analyses and real-time updates to merchant dashboards.

## Glossary

- **Review_System**: The existing review management system that allows customers to rate and comment on restaurants and delivery drivers after order completion
- **AI_Service**: The Python FastAPI microservice that integrates with Google Gemini 1.5 Flash API for natural language processing tasks
- **Backend_Service**: The Spring Boot (Java 21) application that manages business logic, data persistence, and API endpoints
- **Frontend_Application**: The React 19 application that provides the user interface for merchants and customers
- **Review_Analysis**: The result of AI sentiment analysis containing sentiment classification and extracted keywords
- **Sentiment**: A classification of review emotional tone as POSITIVE, NEUTRAL, or NEGATIVE
- **Keywords**: A list of 3-5 significant words or phrases extracted from review text that represent key themes
- **Merchant_Dashboard**: The web interface where restaurant owners view their reviews and analytics
- **Analysis_Queue**: A background processing system that retries failed AI analysis requests
- **SSE_Channel**: Server-Sent Events connection that pushes real-time updates to connected frontend clients

## Requirements

### Requirement 1: AI Service Review Analysis

**User Story:** As a system component, I want to send review text to the AI service and receive sentiment classification with keywords, so that review insights can be stored and displayed to merchants.

#### Acceptance Criteria

1. WHEN the AI_Service receives a POST request to /ai/analyze-review with valid Vietnamese text THEN the AI_Service SHALL call Google Gemini 1.5 Flash API and return sentiment classification within 5 seconds at 95th percentile
2. WHEN the AI_Service successfully processes review text THEN the AI_Service SHALL return a JSON response containing sentiment (POSITIVE, NEUTRAL, or NEGATIVE) and 3 to 5 Vietnamese keywords
3. WHEN the Gemini API call exceeds 10 seconds THEN the AI_Service SHALL terminate the request and return a timeout error response
4. WHEN the Gemini API call fails on first attempt THEN the AI_Service SHALL retry once immediately before returning an error
5. WHEN the AI_Service cannot complete analysis after retry THEN the AI_Service SHALL return a 500 status code with error details
6. WHEN the request body is missing or text is empty THEN the AI_Service SHALL return a 400 status code with validation error message

### Requirement 2: Backend Review Analysis Management

**User Story:** As a backend service, I want to store and manage review analysis results with full history tracking, so that merchants can view sentiment trends over time.

#### Acceptance Criteria

1. THE Backend_Service SHALL provide a ReviewAnalysis entity with fields: id (Long), review_id (Long), sentiment (Enum), keywords (JSON String), analyzed_at (Timestamp), and status (Enum)
2. WHEN a new review is created THEN the Backend_Service SHALL asynchronously trigger AI analysis without blocking the review creation response
3. WHEN AI analysis completes successfully THEN the Backend_Service SHALL persist the ReviewAnalysis record with status COMPLETED and analyzed_at timestamp
4. WHEN AI analysis fails THEN the Backend_Service SHALL persist the ReviewAnalysis record with status FAILED and add the review to the Analysis_Queue
5. WHEN the Analysis_Queue processes failed reviews THEN the Backend_Service SHALL attempt re-analysis every hour for up to 24 hours
6. WHEN a review is re-analyzed THEN the Backend_Service SHALL create a new ReviewAnalysis record preserving the full history with timestamps
7. THE Backend_Service SHALL provide a repository method to retrieve all analysis records for a given review_id ordered by analyzed_at descending

### Requirement 3: Backend Review Insights API

**User Story:** As a restaurant merchant, I want to view aggregated sentiment statistics and top keywords for my restaurant reviews, so that I can understand customer feedback at a glance.

#### Acceptance Criteria

1. WHEN a merchant requests GET /api/merchant/restaurants/{id}/review-insights THEN the Backend_Service SHALL verify the authenticated user owns the restaurant
2. WHEN authorization fails THEN the Backend_Service SHALL return 403 Forbidden status
3. WHEN authorization succeeds THEN the Backend_Service SHALL return insights including total review count, sentiment percentages (positive, neutral, negative), and top 10 keywords with frequencies
4. WHEN the request includes date range filters (startDate, endDate) THEN the Backend_Service SHALL filter reviews by creation date within the specified range
5. WHEN the request includes sentiment filter THEN the Backend_Service SHALL return insights for only the specified sentiment type
6. WHEN the request includes minimum rating filter THEN the Backend_Service SHALL filter reviews with rating greater than or equal to the specified value
7. WHEN the request includes keyword search THEN the Backend_Service SHALL filter reviews whose keywords array contains the search term
8. THE Backend_Service SHALL return insights within 500 milliseconds at 95th percentile
9. WHEN no reviews match the filter criteria THEN the Backend_Service SHALL return zero counts and empty keyword list

### Requirement 4: Real-Time Insights Updates

**User Story:** As a restaurant merchant viewing my dashboard, I want to see new review insights automatically appear without refreshing the page, so that I can monitor customer feedback in real-time.

#### Acceptance Criteria

1. WHEN a merchant opens the review insights page THEN the Frontend_Application SHALL establish an SSE_Channel connection to /api/merchant/restaurants/{id}/review-insights/stream
2. WHEN a new ReviewAnalysis record is created for a restaurant THEN the Backend_Service SHALL push an update event through the SSE_Channel to connected merchants
3. WHEN the merchant receives an SSE update event THEN the Frontend_Application SHALL automatically refresh the insights display without page reload
4. WHEN the SSE_Channel connection is interrupted THEN the Frontend_Application SHALL attempt reconnection with exponential backoff starting at 1 second up to maximum 30 seconds
5. WHEN the merchant navigates away from insights page THEN the Frontend_Application SHALL close the SSE_Channel connection

### Requirement 5: Frontend Review Insights Dashboard

**User Story:** As a restaurant merchant, I want to view sentiment analysis results with visual indicators and filtering options, so that I can quickly identify positive feedback and areas for improvement.

#### Acceptance Criteria

1. WHEN a merchant views the MerchantReviewsPage THEN the Frontend_Application SHALL display a ReviewInsightsCard component showing sentiment percentages as a horizontal bar chart
2. THE ReviewInsightsCard SHALL display three color-coded sections: green for positive percentage, yellow for neutral percentage, and red for negative percentage
3. WHEN the ReviewInsightsCard is rendered THEN the Frontend_Application SHALL display the top 10 keywords as clickable chips with frequency counts
4. WHEN a merchant clicks a keyword chip THEN the Frontend_Application SHALL filter the reviews list to show only reviews containing that keyword
5. WHEN each review in the list is displayed THEN the Frontend_Application SHALL show a SentimentBadge component with appropriate color (green for POSITIVE, yellow for NEUTRAL, red for NEGATIVE)
6. THE MerchantReviewsPage SHALL provide filter controls for date range (start and end date pickers), sentiment dropdown (All, Positive, Neutral, Negative), minimum rating slider (1-5 stars), and keyword search input
7. WHEN a merchant applies any filter THEN the Frontend_Application SHALL update the insights and reviews list within 300 milliseconds
8. WHEN no reviews match the filters THEN the Frontend_Application SHALL display a message indicating no data available

### Requirement 6: Security and Authorization

**User Story:** As a system administrator, I want to ensure only authorized restaurant owners can view their review insights, so that sensitive business data remains protected.

#### Acceptance Criteria

1. THE Backend_Service SHALL validate JWT authentication tokens for all /api/merchant/restaurants/{id}/review-insights requests
2. WHEN a request lacks valid authentication THEN the Backend_Service SHALL return 401 Unauthorized status
3. WHEN an authenticated user requests insights for a restaurant they do not own THEN the Backend_Service SHALL return 403 Forbidden status
4. THE AI_Service SHALL read Google Gemini API key from environment variable GEMINI_API_KEY only
5. THE Backend_Service SHALL NOT expose the Gemini API key in any API response or log message
6. THE Frontend_Application SHALL NOT have direct access to the Gemini API key

### Requirement 7: Performance and Reliability

**User Story:** As a system operator, I want the review analysis feature to handle failures gracefully and meet performance targets, so that the system remains reliable under load.

#### Acceptance Criteria

1. WHEN the AI_Service is unavailable during review creation THEN the Backend_Service SHALL complete the review creation successfully and queue the analysis for later
2. WHEN concurrent review analyses are requested THEN the AI_Service SHALL process up to 10 concurrent requests without degradation
3. WHEN the Analysis_Queue contains failed reviews THEN the Backend_Service SHALL process retries in batches of 50 every hour
4. WHEN a review has failed analysis for 24 hours THEN the Backend_Service SHALL mark it as PERMANENTLY_FAILED and stop retry attempts
5. THE AI_Service SHALL log all API requests, responses, and errors with request IDs for traceability
6. THE Backend_Service SHALL log all review analysis attempts with timestamps, review IDs, and outcomes

### Requirement 8: Testing and Validation

**User Story:** As a developer, I want comprehensive test coverage for the review analysis feature, so that I can confidently deploy changes without breaking functionality.

#### Acceptance Criteria

1. THE AI_Service SHALL include unit tests for the analyze-review endpoint covering success, timeout, retry, and validation error cases
2. THE Backend_Service SHALL include unit tests for ReviewAnalysis entity, repository queries, and service methods
3. THE Backend_Service SHALL include integration tests that mock AI_Service responses and verify end-to-end flow
4. THE Frontend_Application SHALL include unit tests for ReviewInsightsCard and SentimentBadge components with various data inputs
5. WHEN manual testing is performed THEN the system SHALL successfully analyze at least 10 Vietnamese reviews demonstrating all three sentiment types
6. WHEN manual testing is performed THEN the merchant dashboard SHALL correctly display aggregated insights with real-time updates
