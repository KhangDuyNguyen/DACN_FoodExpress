package vn.hutech.fooddelivery.driver.order;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.hutech.fooddelivery.driver.DriverReadTime;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import vn.hutech.fooddelivery.order.dto.OrderItemOptionResponse;

/** Chi SELECT; khong khoa ban ghi va khong can thay doi cac repository Driver/Assignment hien co. */
@Repository
public class DriverOrderRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public DriverOrderRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // An - Tuan 5C [MODIFY]: Dung chung anh xa danh tinh cho hai API doc, giu nguyen SQL cua GET current.
    public Optional<Long> findDriverId(long userId) {
        return jdbc.query("SELECT id FROM drivers WHERE user_id = :userId", Map.of("userId", userId),
                (rs, index) -> rs.getLong("id")).stream().findFirst();
    }

    public long countDeliveredHistory(long driverId) {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM orders WHERE driver_id = :driverId AND status = 'DELIVERED'
                """, Map.of("driverId", driverId), Long.class);
        return count == null ? 0 : count;
    }

    public List<DriverOrderHistoryItem> findDeliveredHistory(long driverId, int limit, long offset) {
        return jdbc.query("""
                SELECT o.id, o.code, r.id AS restaurant_id, r.name AS restaurant_name, o.status,
                       UNIX_TIMESTAMP(o.delivered_at) AS delivered_at_epoch, r.logo_url, e.amount + e.bonus AS income
                FROM orders o JOIN restaurants r ON r.id = o.restaurant_id
                LEFT JOIN driver_earnings e ON e.order_id = o.id AND e.driver_id = o.driver_id
                WHERE o.driver_id = :driverId AND o.status = 'DELIVERED'
                ORDER BY o.delivered_at DESC, o.id DESC
                LIMIT :limit OFFSET :offset
                """, Map.of("driverId", driverId, "limit", limit, "offset", offset), (rs, i) ->
                new DriverOrderHistoryItem(rs.getLong("id"), rs.getString("code"), rs.getLong("restaurant_id"),
                        rs.getString("restaurant_name"), rs.getString("status"),
                        DriverReadTime.vietnamTime(rs, "delivered_at_epoch"),
                        rs.getString("logo_url"), rs.getBigDecimal("income")));
    }

    Optional<DeliveredReceipt> findReceipt(long driverId, long orderId) {
        return jdbc.query("""
                SELECT o.id, o.code, r.name, r.logo_url, UNIX_TIMESTAMP(o.delivered_at) AS delivered,
                       o.subtotal, o.delivery_fee, o.discount_amount, o.total_amount, o.payment_method,
                       e.amount, e.bonus, UNIX_TIMESTAMP(e.created_at) AS earned
                FROM orders o JOIN restaurants r ON r.id = o.restaurant_id
                LEFT JOIN driver_earnings e ON e.order_id = o.id AND e.driver_id = o.driver_id
                WHERE o.driver_id = :driver AND o.id = :id AND o.status = 'DELIVERED'
                """, Map.of("driver", driverId, "id", orderId), (rs, i) -> new DeliveredReceipt(
                        rs.getLong("id"), rs.getString("code"), rs.getString("name"), rs.getString("logo_url"),
                        DriverReadTime.vietnamTime(rs, "delivered"), rs.getBigDecimal("subtotal"),
                        rs.getBigDecimal("delivery_fee"), rs.getBigDecimal("discount_amount"),
                        rs.getBigDecimal("total_amount"), rs.getString("payment_method"),
                        rs.getBigDecimal("amount"), rs.getBigDecimal("bonus"),
                        DriverReadTime.vietnamTime(rs, "earned"), List.of())).stream().findFirst();
    }

    List<DriverCurrentOrderResponse.CurrentOrder> findCurrentOrders(long driverId) {
        // Cung quy tac voi AssignmentOfferRepository.hasActiveOrder, ke ca PENDING_PAYMENT da gan driver.
        // LIMIT 2 de Service phat hien nhieu don, khong am tham chon don dau tien.
        String sql = """
                SELECT o.id AS order_id, o.code AS order_code, o.status, o.created_at, o.updated_at,
                       r.id AS restaurant_id, r.name AS restaurant_name, r.address AS restaurant_address,
                       r.phone AS restaurant_phone, r.lat AS pickup_lat, r.lng AS pickup_lng,
                       o.receiver_name, o.receiver_phone, o.delivery_address, o.delivery_lat, o.delivery_lng, o.note
                FROM orders o
                JOIN restaurants r ON r.id = o.restaurant_id
                WHERE o.driver_id = :driverId
                  AND o.status NOT IN ('DELIVERED', 'CANCELLED', 'REJECTED')
                ORDER BY o.id
                LIMIT 2
                """;
        return jdbc.query(sql, Map.of("driverId", driverId), (rs, index) -> new DriverCurrentOrderResponse.CurrentOrder(
                rs.getLong("order_id"), rs.getString("order_code"), rs.getString("status"),
                rs.getTimestamp("created_at").toLocalDateTime(), rs.getTimestamp("updated_at").toLocalDateTime(),
                rs.getLong("restaurant_id"), rs.getString("restaurant_name"), rs.getString("restaurant_address"),
                rs.getString("restaurant_phone"), rs.getBigDecimal("pickup_lat"), rs.getBigDecimal("pickup_lng"),
                rs.getString("receiver_name"), rs.getString("receiver_phone"), rs.getString("delivery_address"),
                rs.getBigDecimal("delivery_lat"), rs.getBigDecimal("delivery_lng"), rs.getString("note")));
    }

    record DetailsHeader(long id, String status, LocalDateTime updatedAt, String method,
                         BigDecimal subtotal, BigDecimal deliveryFee, BigDecimal discount, BigDecimal total,
                         String paymentMethod, String paymentStatus, BigDecimal paymentAmount, String refundStatus,
                         long paymentCount, long successfulPayments, long refundCount) {}

    List<DetailsHeader> findDetailsHeaders(long driverId) {
        return jdbc.query("""
                SELECT o.id, o.status, o.updated_at, o.payment_method, o.subtotal, o.delivery_fee,
                       o.discount_amount, o.total_amount, p.method AS paid_method, p.status AS paid_status,
                       p.amount AS paid_amount, r.status AS refund_status,
                       (SELECT COUNT(*) FROM payments pc WHERE pc.order_id = o.id) AS payment_count,
                       (SELECT COUNT(*) FROM payments ps WHERE ps.order_id = o.id AND ps.status IN ('SUCCESS', 'REFUNDED')) AS success_count,
                       (SELECT COUNT(*) FROM refunds ra JOIN payments pa ON pa.id = ra.payment_id
                        WHERE pa.order_id = o.id) AS refund_count
                FROM orders o
                LEFT JOIN payments p ON p.id = (SELECT MAX(pl.id) FROM payments pl WHERE pl.order_id = o.id)
                LEFT JOIN refunds r ON r.id = (SELECT MAX(rl.id) FROM refunds rl WHERE rl.payment_id = p.id)
                WHERE o.driver_id = :driverId AND o.status NOT IN ('DELIVERED', 'CANCELLED', 'REJECTED')
                ORDER BY o.id LIMIT 2
                """, Map.of("driverId", driverId), (rs, n) -> new DetailsHeader(rs.getLong("id"),
                rs.getString("status"), rs.getTimestamp("updated_at").toLocalDateTime(), rs.getString("payment_method"),
                rs.getBigDecimal("subtotal"), rs.getBigDecimal("delivery_fee"), rs.getBigDecimal("discount_amount"),
                rs.getBigDecimal("total_amount"), rs.getString("paid_method"), rs.getString("paid_status"),
                rs.getBigDecimal("paid_amount"), rs.getString("refund_status"), rs.getLong("payment_count"),
                rs.getLong("success_count"), rs.getLong("refund_count")));
    }

    List<DriverOrderDetailsResponse.Item> findDetailsItems(long orderId) {
        var rows = new LinkedHashMap<Long, DriverOrderDetailsResponse.Item>();
        jdbc.query("""
                SELECT i.id, i.menu_item_id, i.item_name, i.quantity, i.unit_price, i.note,
                       CASE WHEN i.menu_item_id IS NULL THEN c.image_url
                            WHEN i.combo_id IS NULL AND mc.id IS NOT NULL THEN m.image_url
                       END AS image_url,
                       io.id AS option_row_id, io.option_name, io.extra_price
                FROM order_items i
                JOIN orders o ON o.id = i.order_id
                LEFT JOIN order_item_options io ON io.order_item_id = i.id
                LEFT JOIN menu_items m ON m.id = i.menu_item_id
                LEFT JOIN menu_categories mc ON mc.id = m.category_id AND mc.restaurant_id = o.restaurant_id
                LEFT JOIN combos c ON c.id = i.combo_id AND c.restaurant_id = o.restaurant_id
                WHERE i.order_id = :orderId ORDER BY i.id, io.id
                """, Map.of("orderId", orderId), (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
            long id = rs.getLong("id");
            var item = rows.get(id);
            if (item == null) {
                var unit = rs.getBigDecimal("unit_price");
                int quantity = rs.getInt("quantity");
                item = new DriverOrderDetailsResponse.Item(id, rs.getObject("menu_item_id", Long.class),
                        rs.getString("item_name"), quantity, unit,
                        unit == null ? null : unit.multiply(BigDecimal.valueOf(quantity)), rs.getString("image_url"),
                        rs.getString("note"), new ArrayList<>());
                rows.put(id, item);
            }
            if (rs.getObject("option_row_id") != null) {
                item.options().add(new OrderItemOptionResponse(rs.getString("option_name"), rs.getBigDecimal("extra_price")));
            }
        });
        return rows.values().stream().map(i -> new DriverOrderDetailsResponse.Item(i.orderItemId(), i.menuItemId(),
                i.name(), i.quantity(), i.unitPrice(), i.lineTotal(), i.imageUrl(), i.note(), List.copyOf(i.options()))).toList();
    }
}
