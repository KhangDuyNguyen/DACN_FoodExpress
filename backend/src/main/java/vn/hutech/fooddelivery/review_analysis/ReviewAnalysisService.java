package vn.hutech.fooddelivery.review_analysis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.hutech.fooddelivery.ai.AiServiceClient;
import vn.hutech.fooddelivery.review.ReviewRepository;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Service xử lý phân tích sentiment của review bằng AI.
 *
 * @author Trần Xuân Dưỡng
 * @week Tuần 8
 */
@Service
public class ReviewAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(ReviewAnalysisService.class);

    private final ReviewAnalysisRepository analysisRepo;
    private final ReviewRepository reviewRepo;
    private final AiServiceClient aiClient;

    @Value("${app.ai-service-url:http://localhost:8000}")
    private String aiServiceUrl;

    public ReviewAnalysisService(
            ReviewAnalysisRepository analysisRepo,
            ReviewRepository reviewRepo,
            AiServiceClient aiClient) {
        this.analysisRepo = analysisRepo;
        this.reviewRepo = reviewRepo;
        this.aiClient = aiClient;
    }

    /**
     * Phân tích review bằng AI (async, không block review creation).
     */
    @Async
    @Transactional
    public CompletableFuture<Void> analyzeReviewAsync(Long reviewId) {
        log.info("Starting analysis for review {}", reviewId);

        try {
            // 1. Lấy review comment từ DB
            String comment = reviewRepo.findCommentById(reviewId)
                    .orElseThrow(() -> new IllegalArgumentException("Review not found: " + reviewId));

            if (comment == null || comment.trim().isEmpty()) {
                log.warn("Review {} has empty comment, skipping analysis", reviewId);
                return CompletableFuture.completedFuture(null);
            }

            // 2. Gọi AI service
            var aiResponse = aiClient.analyzeReview(comment);

            // 3. Parse và lưu kết quả
            if (aiResponse != null && "success".equals(aiResponse.status()) && aiResponse.data() != null) {
                var data = aiResponse.data();
                String sentiment = data.get("sentiment") != null
                        ? String.valueOf(data.get("sentiment")) : "NEUTRAL";
                @SuppressWarnings("unchecked")
                List<String> keywords = data.get("keywords") instanceof List
                        ? (List<String>) data.get("keywords") : List.of();

                // Convert keywords to JSON string
                String keywordsJson = keywords.isEmpty() ? "[]" : 
                        "[" + keywords.stream()
                                .map(k -> "\"" + k + "\"")
                                .collect(Collectors.joining(",")) + "]";

                ReviewAnalysis analysis = ReviewAnalysis.create(
                        reviewId,
                        ReviewAnalysis.Sentiment.valueOf(sentiment),
                        keywordsJson
                );

                analysisRepo.save(analysis);
                log.info("Analysis saved for review {}: sentiment={}, keywords={}",
                        reviewId, sentiment, keywords.size());
            } else {
                log.warn("AI service returned error for review {}: {}",
                        reviewId, aiResponse != null ? aiResponse.data() : "null response");
            }

        } catch (Exception e) {
            log.error("Failed to analyze review {}: {}", reviewId, e.getMessage(), e);
        }

        return CompletableFuture.completedFuture(null);
    }

    /**
     * Lấy insights tổng hợp cho quán.
     */
    @Transactional(readOnly = true)
    public ReviewInsightsDTO getInsights(Long restaurantId, LocalDate from, LocalDate to) {
        log.info("Getting insights for restaurant {} from {} to {}", restaurantId, from, to);

        // 1. Đếm sentiment
        var counts = analysisRepo.countBySentiment(restaurantId);

        // 2. Tính phần trăm
        double total = counts.total();
        Map<String, Double> percentages = new HashMap<>();
        percentages.put("positive", total > 0 ? (counts.positive() / total) * 100 : 0);
        percentages.put("neutral", total > 0 ? (counts.neutral() / total) * 100 : 0);
        percentages.put("negative", total > 0 ? (counts.negative() / total) * 100 : 0);

        // 3. Lấy top keywords
        List<ReviewAnalysis> allAnalyses = analysisRepo.findByRestaurantId(restaurantId);
        List<KeywordCount> topKeywords = extractTopKeywords(allAnalyses, 10);

        return new ReviewInsightsDTO(
                restaurantId,
                new ReviewInsightsDTO.Period(from.toString(), to.toString()),
                (int) total,
                (int) total, // analyzedReviews = total for now
                Map.of(
                        "positive", (int) counts.positive(),
                        "neutral", (int) counts.neutral(),
                        "negative", (int) counts.negative()
                ),
                percentages,
                topKeywords
        );
    }

    /**
     * Trích top keywords từ danh sách analysis.
     */
    private List<KeywordCount> extractTopKeywords(List<ReviewAnalysis> analyses, int limit) {
        Map<String, Integer> keywordFreq = new HashMap<>();

        for (ReviewAnalysis analysis : analyses) {
            if (analysis.keywords() == null || analysis.keywords().isEmpty()) continue;

            // Parse JSON array: ["ngon", "nhanh"]
            String json = analysis.keywords();
            if (json.startsWith("[") && json.endsWith("]")) {
                json = json.substring(1, json.length() - 1);
                String[] keywords = json.split(",");
                for (String kw : keywords) {
                    String keyword = kw.trim().replace("\"", "");
                    if (!keyword.isEmpty()) {
                        keywordFreq.merge(keyword, 1, Integer::sum);
                    }
                }
            }
        }

        return keywordFreq.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(limit)
                .map(e -> new KeywordCount(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }

    public record KeywordCount(String keyword, int count) {}
}
