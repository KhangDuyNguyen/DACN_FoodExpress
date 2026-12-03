package vn.hutech.fooddelivery.review_analysis;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * Service kiểm tra authorization cho insights.
 *
 * @author Trần Xuân Dưỡng
 * @week Tuần 8
 */
@Service
public class ReviewInsightsService {

    private final NamedParameterJdbcTemplate jdbc;
    private final ReviewAnalysisService analysisService;

    public ReviewInsightsService(NamedParameterJdbcTemplate jdbc, ReviewAnalysisService analysisService) {
        this.jdbc = jdbc;
        this.analysisService = analysisService;
    }

    /**
     * Kiểm tra user có phải owner của restaurant không.
     */
    public boolean isRestaurantOwner(Long userId, Long restaurantId) {
        String sql = "SELECT COUNT(*) FROM restaurants WHERE id = :restaurantId AND merchant_id = :userId";
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("restaurantId", restaurantId)
                .addValue("userId", userId);

        Integer count = jdbc.queryForObject(sql, params, Integer.class);
        return count != null && count > 0;
    }

    /**
     * Lấy insights (delegate to ReviewAnalysisService).
     */
    public ReviewInsightsDTO getInsights(Long restaurantId, LocalDate from, LocalDate to) {
        return analysisService.getInsights(restaurantId, from, to);
    }
}
