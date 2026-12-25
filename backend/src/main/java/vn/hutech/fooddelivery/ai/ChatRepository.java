package vn.hutech.fooddelivery.ai;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import vn.hutech.fooddelivery.ai.dto.ChatMessageDTO;
import vn.hutech.fooddelivery.order.DeliveryFeeRule;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Truy vấn SQL thuần (NamedParameterJdbcTemplate) phục vụ Chatbot tư vấn món ăn
 * và lưu trữ lịch sử hội thoại qua bảng ai_chat_sessions, ai_chat_messages.
 */
@Repository
public class ChatRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public ChatRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Lấy danh sách món ăn thuộc các nhóm đang bật và nhà hàng đang hoạt động (APPROVED/ACTIVE).
     * Bao gồm cờ is_available để backend và chatbot biết rõ món nào đang bán / đã ngừng bán.
     * Tuyệt đối không truy vấn thông tin nhạy cảm của chủ quán hoặc khách hàng.
     */
    public List<ChatMenuItemRecord> findMenuItemsForChat(Long restaurantId) {
        String sql = """
                SELECT mi.id, mi.name, mi.description, mi.price, mi.image_url,
                       CAST(mi.is_available AS UNSIGNED) AS is_available,
                       mc.name AS category_name,
                       r.id AS restaurant_id, r.name AS restaurant_name,
                       r.open_status AS restaurant_open_status, r.avg_rating AS restaurant_avg_rating,
                       c.name AS cuisine_name
                FROM menu_items mi
                JOIN menu_categories mc ON mc.id = mi.category_id
                JOIN restaurants r ON r.id = mc.restaurant_id
                LEFT JOIN restaurant_cuisines rc ON rc.restaurant_id = r.id
                LEFT JOIN cuisines c ON c.id = rc.cuisine_id
                WHERE mc.is_active = 1
                  AND r.status IN ('APPROVED', 'ACTIVE')
                  AND (:restaurantId IS NULL OR r.id = :restaurantId)
                ORDER BY (r.open_status = 'OPEN') DESC, r.avg_rating DESC, mi.sort_order ASC, mi.id ASC
                """;
        var params = new MapSqlParameterSource().addValue("restaurantId", restaurantId);
        List<Map<String, Object>> rows = jdbc.queryForList(sql, params);

        Map<Long, ChatMenuItemBuilder> grouped = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            long itemId = ((Number) row.get("id")).longValue();
            ChatMenuItemBuilder builder = grouped.computeIfAbsent(itemId, id -> new ChatMenuItemBuilder(
                    id,
                    (String) row.get("name"),
                    (String) row.get("description"),
                    ((Number) row.get("price")).longValue(),
                    (String) row.get("image_url"),
                    toBool(row.get("is_available")),
                    (String) row.get("category_name"),
                    ((Number) row.get("restaurant_id")).longValue(),
                    (String) row.get("restaurant_name"),
                    (String) row.get("restaurant_open_status"),
                    row.get("restaurant_avg_rating") != null ? ((Number) row.get("restaurant_avg_rating")).doubleValue() : 0.0
            ));
            String cuisine = (String) row.get("cuisine_name");
            if (cuisine != null && !cuisine.isBlank() && !builder.cuisines.contains(cuisine)) {
                builder.cuisines.add(cuisine);
            }
        }
        return grouped.values().stream().map(ChatMenuItemBuilder::build).toList();
    }

    public long createChatSession(long userId) {
        String sql = "INSERT INTO ai_chat_sessions (user_id) VALUES (:userId)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(sql, new MapSqlParameterSource("userId", userId), keyHolder, new String[]{"id"});
        return Objects.requireNonNull(keyHolder.getKey()).longValue();
    }

    public Optional<Long> findSessionOwnerId(long sessionId) {
        String sql = "SELECT user_id FROM ai_chat_sessions WHERE id = :sessionId";
        return jdbc.query(sql, Map.of("sessionId", sessionId), (rs, i) -> rs.getLong("user_id"))
                .stream()
                .findFirst();
    }

    public void insertChatMessage(long sessionId, String role, String content) {
        String sql = """
                INSERT INTO ai_chat_messages (session_id, role, content)
                VALUES (:sessionId, :role, :content)
                """;
        var params = new MapSqlParameterSource()
                .addValue("sessionId", sessionId)
                .addValue("role", role)
                .addValue("content", content);
        jdbc.update(sql, params);
    }

    public List<ChatMessageDTO> findMessagesBySessionId(long sessionId, int limit) {
        String sql = """
                SELECT id, role, content, created_at
                FROM (
                    SELECT id, role, content, created_at
                    FROM ai_chat_messages
                    WHERE session_id = :sessionId
                    ORDER BY id DESC
                    LIMIT :limit
                ) recent
                ORDER BY id ASC
                """;
        var params = new MapSqlParameterSource()
                .addValue("sessionId", sessionId)
                .addValue("limit", Math.max(1, limit));
        return jdbc.query(sql, params, (rs, i) -> {
            Timestamp ts = rs.getTimestamp("created_at");
            LocalDateTime createdAt = ts != null ? ts.toLocalDateTime() : null;
            return new ChatMessageDTO(
                    rs.getLong("id"),
                    rs.getString("role"),
                    rs.getString("content"),
                    createdAt
            );
        });
    }

    /** Đơn khách đang quan tâm nhất: đơn chưa xong trước, rồi tới đơn mới nhất. Chỉ đọc đơn của chính khách đó. */
    public Optional<LatestOrder> findLatestOrder(long userId) {
        String sql = """
                SELECT o.code, o.status, r.name AS restaurant_name, o.total_amount
                FROM orders o
                JOIN restaurants r ON r.id = o.restaurant_id
                WHERE o.customer_id = :userId
                ORDER BY (o.status NOT IN ('DELIVERED', 'CANCELLED', 'REJECTED')) DESC, o.id DESC
                LIMIT 1
                """;
        return jdbc.query(sql, Map.of("userId", userId), (rs, i) -> new LatestOrder(
                rs.getString("code"),
                rs.getString("status"),
                rs.getString("restaurant_name"),
                rs.getBigDecimal("total_amount")
        )).stream().findFirst();
    }

    /** Quy tắc phí giao đang bật, giống quy tắc dùng khi đặt hàng (OrderRepository.findActiveFeeRule). */
    public Optional<DeliveryFeeRule> findActiveFeeRule() {
        String sql = """
                SELECT base_fee, base_distance_km, per_km_fee
                FROM delivery_fee_rules
                WHERE is_active = 1
                ORDER BY id DESC
                LIMIT 1
                """;
        return jdbc.query(sql, Map.of(), (rs, i) -> new DeliveryFeeRule(
                rs.getBigDecimal("base_fee"),
                rs.getBigDecimal("base_distance_km"),
                rs.getBigDecimal("per_km_fee")
        )).stream().findFirst();
    }

    public record LatestOrder(String code, String status, String restaurantName, BigDecimal totalAmount) {
    }

    private static boolean toBool(Object val) {
        if (val == null) return false;
        if (val instanceof Boolean b) return b;
        return ((Number) val).intValue() != 0;
    }

    public record ChatMenuItemRecord(
            long itemId,
            String itemName,
            String description,
            long price,
            String imageUrl,
            boolean isAvailable,
            String categoryName,
            long restaurantId,
            String restaurantName,
            String restaurantOpenStatus,
            double restaurantAvgRating,
            List<String> cuisines
    ) {
    }

    private static final class ChatMenuItemBuilder {
        final long itemId;
        final String itemName;
        final String description;
        final long price;
        final String imageUrl;
        final boolean isAvailable;
        final String categoryName;
        final long restaurantId;
        final String restaurantName;
        final String restaurantOpenStatus;
        final double restaurantAvgRating;
        final List<String> cuisines = new ArrayList<>();

        ChatMenuItemBuilder(long itemId, String itemName, String description, long price, String imageUrl,
                            boolean isAvailable, String categoryName, long restaurantId, String restaurantName,
                            String restaurantOpenStatus, double restaurantAvgRating) {
            this.itemId = itemId;
            this.itemName = itemName;
            this.description = description;
            this.price = price;
            this.imageUrl = imageUrl;
            this.isAvailable = isAvailable;
            this.categoryName = categoryName;
            this.restaurantId = restaurantId;
            this.restaurantName = restaurantName;
            this.restaurantOpenStatus = restaurantOpenStatus;
            this.restaurantAvgRating = restaurantAvgRating;
        }

        ChatMenuItemRecord build() {
            return new ChatMenuItemRecord(
                    itemId, itemName, description, price, imageUrl, isAvailable, categoryName,
                    restaurantId, restaurantName, restaurantOpenStatus, restaurantAvgRating,
                    List.copyOf(cuisines)
            );
        }
    }
}
