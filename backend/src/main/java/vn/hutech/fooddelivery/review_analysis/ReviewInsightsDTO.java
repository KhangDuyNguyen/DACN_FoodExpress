package vn.hutech.fooddelivery.review_analysis;

import java.util.List;
import java.util.Map;

/**
 * DTO cho review insights API response.
 *
 * @author Trần Xuân Dưỡng
 * @week Tuần 8
 */
public record ReviewInsightsDTO(
        Long restaurantId,
        Period period,
        int totalReviews,
        int analyzedReviews,
        Map<String, Integer> sentimentDistribution,
        Map<String, Double> sentimentPercentage,
        List<ReviewAnalysisService.KeywordCount> topKeywords
) {
    public record Period(String from, String to) {}
}
