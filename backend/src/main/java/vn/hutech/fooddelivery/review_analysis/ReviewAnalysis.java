package vn.hutech.fooddelivery.review_analysis;

import java.time.LocalDateTime;

/**
 * Entity cho bảng review_analysis.
 * Lưu kết quả phân tích sentiment của review bằng AI.
 *
 * @author Trần Xuân Dưỡng
 * @week Tuần 8
 */
public record ReviewAnalysis(
        Long id,
        Long reviewId,
        Sentiment sentiment,
        String keywords, // JSON array string: ["ngon", "nhanh"]
        LocalDateTime analyzedAt
) {
    public enum Sentiment {
        POSITIVE, NEUTRAL, NEGATIVE
    }

    // Factory method for creating new analysis
    public static ReviewAnalysis create(Long reviewId, Sentiment sentiment, String keywords) {
        return new ReviewAnalysis(null, reviewId, sentiment, keywords, LocalDateTime.now());
    }
}
