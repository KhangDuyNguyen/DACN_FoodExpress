package vn.hutech.fooddelivery.report;

import vn.hutech.fooddelivery.common.OrderTime;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;
import vn.hutech.fooddelivery.report.dto.ForecastDayItem;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Repository SQL thuần (NamedParameterJdbcTemplate) cho dự báo doanh thu Holt-Winters
 * và lưu trữ/truy xuất bảng demand_forecasts.
 */
@Repository
public class MerchantForecastRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public MerchantForecastRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<RestaurantBasic> findRestaurantBasic(long restaurantId) {
        String sql = """
                SELECT r.id, r.name, m.owner_user_id
                FROM restaurants r
                JOIN merchants m ON m.id = r.merchant_id
                WHERE r.id = :restaurantId
                """;
        return jdbc.query(sql, Map.of("restaurantId", restaurantId), (rs, i) -> new RestaurantBasic(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getLong("owner_user_id")
        )).stream().findFirst();
    }

    /**
     * Lấy doanh thu và số đơn DELIVERED theo ngày (không bao giờ lấy đơn ở tương lai sau cutoffExclusive),
     * đồng thời tách số đơn mô phỏng (MOCK-%) và đơn thực tế để kiểm chứng nguồn dữ liệu.
     */
    public List<HistoricalDailyRevenueRow> findHistoricalDailyStats(
            long restaurantId,
            LocalDate fromDate,
            LocalDate toDateInclusive
    ) {
        String sql = """
                SELECT DATE(TIMESTAMPADD(SECOND, UNIX_TIMESTAMP(created_at) - :fromStart, :localStart)) AS report_date,
                       COALESCE(SUM(total_amount), 0) AS revenue,
                       COUNT(*) AS order_count,
                       SUM(CASE WHEN code LIKE 'MOCK-%' THEN 1 ELSE 0 END) AS mock_order_count,
                       SUM(CASE WHEN code NOT LIKE 'MOCK-%' THEN 1 ELSE 0 END) AS real_order_count,
                       MAX(updated_at) AS latest_updated_at
                FROM orders
                WHERE restaurant_id = :restaurantId
                  AND status = 'DELIVERED'
                  AND created_at >= FROM_UNIXTIME(:fromStart)
                  AND created_at < FROM_UNIXTIME(:toExclusive)
                GROUP BY report_date
                ORDER BY report_date ASC
                """;
        var params = new MapSqlParameterSource()
                .addValue("restaurantId", restaurantId)
                .addValue("localStart", fromDate.atStartOfDay())
                .addValue("fromStart", OrderTime.dayStart(fromDate))
                .addValue("toExclusive", OrderTime.dayStart(toDateInclusive.plusDays(1)));

        return jdbc.query(sql, params, (rs, i) -> {
            Date d = rs.getDate("report_date");
            Timestamp ts = rs.getTimestamp("latest_updated_at");
            return new HistoricalDailyRevenueRow(
                    d != null ? d.toLocalDate() : null,
                    Optional.ofNullable(rs.getBigDecimal("revenue")).orElse(BigDecimal.ZERO),
                    rs.getLong("order_count"),
                    rs.getLong("mock_order_count"),
                    rs.getLong("real_order_count"),
                    ts != null ? ts.toLocalDateTime() : null
            );
        });
    }

    public List<SavedForecastRow> findSavedForecasts(
            long restaurantId,
            LocalDate startDate,
            LocalDate endDate,
            String modelVersion
    ) {
        String sql = """
                SELECT forecast_date, predicted_orders, predicted_revenue,
                       forecast_method, data_source, history_days, reason,
                       created_at, updated_at
                FROM demand_forecasts
                WHERE restaurant_id = :restaurantId
                  AND model_version = :modelVersion
                  AND forecast_date BETWEEN :startDate AND :endDate
                ORDER BY forecast_date ASC
                """;
        var params = new MapSqlParameterSource()
                .addValue("restaurantId", restaurantId)
                .addValue("modelVersion", modelVersion)
                .addValue("startDate", Date.valueOf(startDate))
                .addValue("endDate", Date.valueOf(endDate));

        return jdbc.query(sql, params, (rs, i) -> {
            Date fd = rs.getDate("forecast_date");
            Timestamp created = rs.getTimestamp("created_at");
            Timestamp updated = rs.getTimestamp("updated_at");
            return new SavedForecastRow(
                    fd != null ? fd.toLocalDate() : null,
                    rs.getLong("predicted_orders"),
                    Optional.ofNullable(rs.getBigDecimal("predicted_revenue")).orElse(BigDecimal.ZERO),
                    rs.getString("forecast_method"),
                    rs.getString("data_source"),
                    rs.getInt("history_days"),
                    rs.getString("reason"),
                    created != null ? created.toLocalDateTime() : null,
                    updated != null ? updated.toLocalDateTime() : null
            );
        });
    }

    /**
     * Lưu hoặc cập nhật 7 ngày dự báo vào bảng demand_forecasts qua khóa duy nhất
     * (restaurant_id, forecast_date, model_version) để tránh lưu trùng ngoài ý muốn.
     */
    public void upsertForecasts(
            long restaurantId,
            String modelVersion,
            String method,
            String dataSource,
            int historyDays,
            String reason,
            List<ForecastDayItem> items
    ) {
        if (items == null || items.isEmpty()) {
            return;
        }
        String sql = """
                INSERT INTO demand_forecasts
                    (restaurant_id, forecast_date, predicted_orders, predicted_revenue,
                     model_version, forecast_method, data_source, history_days, reason, created_at, updated_at)
                VALUES
                    (:restaurantId, :forecastDate, :predictedOrders, :predictedRevenue,
                     :modelVersion, :method, :dataSource, :historyDays, :reason, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON DUPLICATE KEY UPDATE
                    predicted_orders = VALUES(predicted_orders),
                    predicted_revenue = VALUES(predicted_revenue),
                    forecast_method = VALUES(forecast_method),
                    data_source = VALUES(data_source),
                    history_days = VALUES(history_days),
                    reason = VALUES(reason),
                    updated_at = CURRENT_TIMESTAMP
                """;

        SqlParameterSource[] batch = items.stream()
                .map(item -> new MapSqlParameterSource()
                        .addValue("restaurantId", restaurantId)
                        .addValue("forecastDate", Date.valueOf(item.date()))
                        .addValue("predictedOrders", Math.max(0L, item.predictedOrders()))
                        .addValue("predictedRevenue", item.predictedRevenue() != null ? item.predictedRevenue().max(BigDecimal.ZERO) : BigDecimal.ZERO)
                        .addValue("modelVersion", modelVersion)
                        .addValue("method", method)
                        .addValue("dataSource", dataSource)
                        .addValue("historyDays", Math.max(0, historyDays))
                        .addValue("reason", reason))
                .toArray(SqlParameterSource[]::new);

        jdbc.batchUpdate(sql, batch);
    }

    public record RestaurantBasic(long id, String name, long ownerUserId) {
    }

    public record HistoricalDailyRevenueRow(
            LocalDate date,
            BigDecimal revenue,
            long orderCount,
            long mockOrderCount,
            long realOrderCount,
            LocalDateTime latestUpdatedAt
    ) {
    }

    public record SavedForecastRow(
            LocalDate forecastDate,
            long predictedOrders,
            BigDecimal predictedRevenue,
            String forecastMethod,
            String dataSource,
            int historyDays,
            String reason,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }
}
