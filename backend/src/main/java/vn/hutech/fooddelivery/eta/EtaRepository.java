package vn.hutech.fooddelivery.eta;

import vn.hutech.fooddelivery.common.OrderTime;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiEtaHistoryRow;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** SQL cho du doan thoi gian giao. Moc thoi gian lay theo gio MySQL (NOW()) giong cac cot thoi gian cua don. */
@Repository
public class EtaRepository {

    /** Don dang lam hoac dang giao (chua xong, chua huy). */
    static final String ACTIVE_STATUSES = "'PLACED','ACCEPTED','PREPARING','READY_FOR_PICKUP','PICKED_UP','DELIVERING'";

    /** Luc don vao bep: lan dau sang PLACED (don VNPay/MoMo sau khi tra tien), don cu khong co lich su thi lay luc tao. */
    private static final String PLACED_AT = """
            COALESCE((SELECT MIN(h.changed_at) FROM order_status_history h
                      WHERE h.order_id = o.id AND h.status = 'PLACED'), o.created_at)""";

    private static final String ITEM_COUNT =
            "(SELECT COALESCE(SUM(oi.quantity), 0) FROM order_items oi WHERE oi.order_id = o.id)";

    private final NamedParameterJdbcTemplate jdbc;

    public EtaRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Du lieu huan luyen: cac don da giao gan day (moi nhat truoc), bo don giao duoi 5 phut hoac tren 3 gio
     * (du lieu thu nghiem, nhap sai).
     */
    public List<AiEtaHistoryRow> findDeliveredHistory(int limit) {
        String sql = """
                SELECT t.distance_km, t.prep_minutes, t.item_count, t.active_orders,
                       HOUR(t.placed_at) AS hour_of_day, WEEKDAY(t.placed_at) AS week_day,
                       TIMESTAMPDIFF(SECOND, t.placed_at, t.delivered_at) / 60.0 AS actual_minutes
                FROM (
                    SELECT o.distance_km, r.prep_time_minutes AS prep_minutes, o.delivered_at,
                           %s AS placed_at,
                           %s AS item_count,
                           (SELECT COUNT(*) FROM orders o2
                             WHERE o2.restaurant_id = o.restaurant_id AND o2.id <> o.id
                               AND o2.status <> 'PENDING_PAYMENT'
                               AND o2.created_at <= o.created_at
                               AND o2.created_at > o.created_at - INTERVAL 3 HOUR
                               AND (o2.delivered_at IS NULL OR o2.delivered_at > o.created_at)
                               AND (o2.cancelled_at IS NULL OR o2.cancelled_at > o.created_at)) AS active_orders
                    FROM orders o
                    JOIN restaurants r ON r.id = o.restaurant_id
                    WHERE o.status = 'DELIVERED' AND o.delivered_at IS NOT NULL AND o.distance_km IS NOT NULL
                      AND o.delivered_at > NOW() - INTERVAL 180 DAY
                    ORDER BY o.delivered_at DESC
                    LIMIT :limit
                ) t
                WHERE TIMESTAMPDIFF(SECOND, t.placed_at, t.delivered_at) BETWEEN 300 AND 10800
                """.formatted(PLACED_AT, ITEM_COUNT);
        return jdbc.query(sql, new MapSqlParameterSource("limit", limit), (rs, i) -> new AiEtaHistoryRow(
                rs.getBigDecimal("distance_km").doubleValue(),
                rs.getInt("prep_minutes"),
                rs.getInt("item_count"),
                rs.getInt("active_orders"),
                rs.getInt("hour_of_day"),
                rs.getInt("week_day"),
                rs.getDouble("actual_minutes")));
    }

    /** Gio hien tai cua khach: quan va tong so phan. Gio trong thi empty. */
    public Optional<CartForEta> findCart(long userId) {
        String sql = """
                SELECT c.restaurant_id, SUM(ci.quantity) AS item_count
                FROM carts c
                JOIN cart_items ci ON ci.cart_id = c.id
                WHERE c.user_id = :userId
                GROUP BY c.restaurant_id
                """;
        return jdbc.query(sql, new MapSqlParameterSource("userId", userId),
                (rs, i) -> new CartForEta(rs.getLong("restaurant_id"), rs.getInt("item_count"))).stream().findFirst();
    }

    public Optional<OrderForEta> findOrder(long orderId) {
        String sql = """
                SELECT o.id, o.customer_id, o.restaurant_id, o.status, o.distance_km,
                       %s AS item_count,
                       HOUR(%s) AS hour_of_day, WEEKDAY(%s) AS week_day
                FROM orders o
                WHERE o.id = :id
                """.formatted(ITEM_COUNT, PLACED_AT, PLACED_AT);
        return jdbc.query(sql, new MapSqlParameterSource("id", orderId), (rs, i) -> new OrderForEta(
                rs.getLong("id"),
                rs.getLong("customer_id"),
                rs.getLong("restaurant_id"),
                rs.getString("status"),
                rs.getBigDecimal("distance_km"),
                rs.getInt("item_count"),
                rs.getInt("hour_of_day"),
                rs.getInt("week_day"))).stream().findFirst();
    }

    public int findPrepMinutes(long restaurantId) {
        return jdbc.query("SELECT prep_time_minutes FROM restaurants WHERE id = :id",
                        new MapSqlParameterSource("id", restaurantId), (rs, i) -> rs.getInt(1))
                .stream().findFirst().orElse(15);
    }

    /** So don khac cua quan dang lam/dang giao (tao trong 3 gio gan day). */
    public int countActiveOrders(long restaurantId, long excludeOrderId) {
        String sql = """
                SELECT COUNT(*) FROM orders
                WHERE restaurant_id = :restaurantId AND id <> :orderId
                  AND status IN (%s)
                  AND created_at > NOW() - INTERVAL 3 HOUR
                """.formatted(ACTIVE_STATUSES);
        Integer count = jdbc.queryForObject(sql, new MapSqlParameterSource()
                .addValue("restaurantId", restaurantId)
                .addValue("orderId", excludeOrderId), Integer.class);
        return count == null ? 0 : count;
    }

    /** {gio, thu} hien tai theo MySQL; thu: 0 = thu Hai. */
    public int[] currentHourAndWeekday() {
        return jdbc.queryForObject("SELECT HOUR(NOW()), WEEKDAY(NOW())", new MapSqlParameterSource(),
                (rs, i) -> new int[]{rs.getInt(1), rs.getInt(2)});
    }

    /**
     * Luu du doan cua don (moc tinh = luc don vao bep). Da co du doan thi giu ban cu.
     *
     * @return true neu vua luu
     */
    public boolean savePrediction(long orderId, EtaEstimate estimate) {
        String sql = """
                INSERT IGNORE INTO delivery_time_predictions
                    (order_id, predicted_minutes, low_minutes, high_minutes, model_version, method, method_label,
                     created_at)
                SELECT o.id, :minutes, :low, :high, :version, :method, :label, %s
                FROM orders o
                WHERE o.id = :orderId
                """.formatted(PLACED_AT);
        int inserted = jdbc.update(sql, new MapSqlParameterSource()
                .addValue("orderId", orderId)
                .addValue("minutes", estimate.minutes())
                .addValue("low", estimate.lowMinutes())
                .addValue("high", estimate.highMinutes())
                .addValue("version", truncate(estimate.modelVersion(), 50))
                .addValue("method", truncate(estimate.method(), 20))
                .addValue("label", truncate(estimate.methodLabel(), 255)));
        if (inserted > 0) {
            jdbc.update("UPDATE orders SET estimated_minutes = :minutes WHERE id = :orderId AND estimated_minutes IS NULL",
                    new MapSqlParameterSource().addValue("orderId", orderId).addValue("minutes", estimate.minutes()));
        }
        return inserted > 0;
    }

    /** Don da giao: ghi so phut thuc te (tu luc vao bep) de so voi du doan. */
    public void recordActualMinutes(long orderId) {
        jdbc.update("""
                UPDATE delivery_time_predictions p
                JOIN orders o ON o.id = p.order_id
                SET p.actual_minutes = LEAST(65535, GREATEST(0, TIMESTAMPDIFF(MINUTE, p.created_at, o.delivered_at)))
                WHERE p.order_id = :orderId AND o.delivered_at IS NOT NULL
                """, new MapSqlParameterSource("orderId", orderId));
    }

    public Optional<StoredPrediction> findPrediction(long orderId) {
        String sql = """
                SELECT p.predicted_minutes, p.low_minutes, p.high_minutes, p.method, p.method_label,
                       UNIX_TIMESTAMP(DATE_ADD(p.created_at, INTERVAL p.predicted_minutes MINUTE)) AS estimated_epoch,
                       TIMESTAMPDIFF(SECOND, NOW(), DATE_ADD(p.created_at, INTERVAL p.predicted_minutes MINUTE))
                           AS remaining_seconds,
                       COALESCE(p.actual_minutes,
                                CASE WHEN o.delivered_at IS NULL THEN NULL
                                     ELSE GREATEST(0, TIMESTAMPDIFF(MINUTE, p.created_at, o.delivered_at)) END)
                           AS actual_minutes
                FROM delivery_time_predictions p
                JOIN orders o ON o.id = p.order_id
                WHERE p.order_id = :orderId
                """;
        return jdbc.query(sql, new MapSqlParameterSource("orderId", orderId), (rs, i) -> new StoredPrediction(
                rs.getInt("predicted_minutes"),
                rs.getObject("low_minutes", Integer.class),
                rs.getObject("high_minutes", Integer.class),
                rs.getString("method"),
                rs.getString("method_label"),
                OrderTime.read(rs, "estimated_epoch"),
                rs.getLong("remaining_seconds"),
                rs.getObject("actual_minutes", Integer.class))).stream().findFirst();
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    public record CartForEta(long restaurantId, int itemCount) {}

    public record OrderForEta(long id, long customerId, long restaurantId, String status, BigDecimal distanceKm,
                              int itemCount, int hourOfDay, int weekday) {}

    public record StoredPrediction(int minutes, Integer lowMinutes, Integer highMinutes, String method,
                                   String methodLabel, LocalDateTime estimatedAt, long remainingSeconds,
                                   Integer actualMinutes) {}
}
