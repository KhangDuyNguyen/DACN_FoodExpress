package vn.hutech.fooddelivery.review_analysis;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Repository cho review_analysis.
 *
 * @author Trần Xuân Dưỡng
 * @week Tuần 8
 */
@Repository
public class ReviewAnalysisRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public ReviewAnalysisRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Lưu kết quả phân tích mới.
     */
    public Long save(ReviewAnalysis analysis) {
        String sql = """
                INSERT INTO review_analysis (review_id, sentiment, keywords, analyzed_at)
                VALUES (:reviewId, :sentiment, :keywords, :analyzedAt)
                """;

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("reviewId", analysis.reviewId())
                .addValue("sentiment", analysis.sentiment().name())
                .addValue("keywords", analysis.keywords())
                .addValue("analyzedAt", analysis.analyzedAt());

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(sql, params, keyHolder);

        return keyHolder.getKey().longValue();
    }

    /**
     * Tìm analysis theo review ID.
     */
    public Optional<ReviewAnalysis> findByReviewId(Long reviewId) {
        String sql = """
                SELECT id, review_id, sentiment, keywords, analyzed_at
                FROM review_analysis
                WHERE review_id = :reviewId
                """;

        MapSqlParameterSource params = new MapSqlParameterSource("reviewId", reviewId);

        List<ReviewAnalysis> results = jdbc.query(sql, params, this::mapRow);
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    /**
     * Lấy tất cả analysis của quán (join với bảng reviews).
     */
    public List<ReviewAnalysis> findByRestaurantId(Long restaurantId) {
        String sql = """
                SELECT ra.id, ra.review_id, ra.sentiment, ra.keywords, ra.analyzed_at
                FROM review_analysis ra
                INNER JOIN reviews r ON ra.review_id = r.id
                WHERE r.restaurant_id = :restaurantId
                ORDER BY ra.analyzed_at DESC
                """;

        MapSqlParameterSource params = new MapSqlParameterSource("restaurantId", restaurantId);
        return jdbc.query(sql, params, this::mapRow);
    }

    /**
     * Đếm số lượng theo sentiment cho một quán.
     */
    public SentimentCounts countBySentiment(Long restaurantId) {
        String sql = """
                SELECT
                    SUM(CASE WHEN ra.sentiment = 'POSITIVE' THEN 1 ELSE 0 END) as positive,
                    SUM(CASE WHEN ra.sentiment = 'NEUTRAL' THEN 1 ELSE 0 END) as neutral,
                    SUM(CASE WHEN ra.sentiment = 'NEGATIVE' THEN 1 ELSE 0 END) as negative,
                    COUNT(*) as total
                FROM review_analysis ra
                INNER JOIN reviews r ON ra.review_id = r.id
                WHERE r.restaurant_id = :restaurantId
                """;

        MapSqlParameterSource params = new MapSqlParameterSource("restaurantId", restaurantId);

        return jdbc.queryForObject(sql, params, (rs, rowNum) ->
                new SentimentCounts(
                        rs.getLong("positive"),
                        rs.getLong("neutral"),
                        rs.getLong("negative"),
                        rs.getLong("total")
                )
        );
    }

    private ReviewAnalysis mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new ReviewAnalysis(
                rs.getLong("id"),
                rs.getLong("review_id"),
                ReviewAnalysis.Sentiment.valueOf(rs.getString("sentiment")),
                rs.getString("keywords"),
                rs.getTimestamp("analyzed_at").toLocalDateTime()
        );
    }

    public record SentimentCounts(long positive, long neutral, long negative, long total) {
    }
}
