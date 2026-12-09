package vn.hutech.fooddelivery.restaurant;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import vn.hutech.fooddelivery.restaurant.dto.ComboDTO;
import vn.hutech.fooddelivery.restaurant.dto.ComboItemDTO;
import vn.hutech.fooddelivery.restaurant.dto.ComboItemRequest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** SQL cho combo cua quan (bang combos, combo_items tu V1). */
@Repository
public class ComboRepository {

    /**
     * Mon trong combo dat duoc: combo con it nhat 1 mon (xoa mon khoi menu thi combo_items bi xoa theo)
     * va khong co mon nao het hang / nam trong nhom mon bi tat.
     * Bang combos phai dat alias "c". Gio hang (module cart) dung lai dieu kien nay.
     */
    public static final String ITEMS_AVAILABLE_SQL = """
            (EXISTS (SELECT 1 FROM combo_items y WHERE y.combo_id = c.id)
             AND NOT EXISTS (SELECT 1 FROM combo_items x
                        JOIN menu_items m ON m.id = x.menu_item_id
                        JOIN menu_categories mc ON mc.id = m.category_id
                        WHERE x.combo_id = c.id AND (m.is_available = 0 OR mc.is_active = 0)))
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public ComboRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Moi combo cua quan kem danh sach mon, xep theo id. */
    public List<ComboDTO> findByRestaurant(long restaurantId) {
        Map<Long, List<ComboItemDTO>> items = findItemsByRestaurant(restaurantId);
        String sql = """
                SELECT c.id, c.name, c.description, c.price, c.image_url, c.is_available,
                       """ + ITEMS_AVAILABLE_SQL + """
                        AS items_available
                FROM combos c
                WHERE c.restaurant_id = :restaurantId
                ORDER BY c.id
                """;
        return jdbc.query(sql, Map.of("restaurantId", restaurantId), (rs, i) -> {
            boolean enabled = rs.getBoolean("is_available");
            return new ComboDTO(
                    rs.getLong("id"),
                    rs.getString("name"),
                    rs.getString("description"),
                    rs.getBigDecimal("price"),
                    rs.getString("image_url"),
                    enabled,
                    enabled && rs.getBoolean("items_available"),
                    items.getOrDefault(rs.getLong("id"), List.of()));
        });
    }

    private Map<Long, List<ComboItemDTO>> findItemsByRestaurant(long restaurantId) {
        String sql = """
                SELECT x.combo_id, x.menu_item_id, m.name, x.quantity
                FROM combo_items x
                JOIN combos c ON c.id = x.combo_id
                JOIN menu_items m ON m.id = x.menu_item_id
                JOIN menu_categories mc ON mc.id = m.category_id
                WHERE c.restaurant_id = :restaurantId
                ORDER BY x.combo_id, mc.sort_order, mc.id, m.sort_order, m.id
                """;
        Map<Long, List<ComboItemDTO>> result = new LinkedHashMap<>();
        jdbc.query(sql, Map.of("restaurantId", restaurantId), rs -> {
            result.computeIfAbsent(rs.getLong("combo_id"), k -> new ArrayList<>())
                    .add(new ComboItemDTO(rs.getLong("menu_item_id"), rs.getString("name"), rs.getInt("quantity")));
        });
        return result;
    }

    public Optional<ComboDTO> findInRestaurant(long restaurantId, long comboId) {
        return findByRestaurant(restaurantId).stream().filter(c -> c.id() == comboId).findFirst();
    }

    /** So mon trong danh sach thuoc quan nay (de kiem tra combo chi gom mon cua chinh quan). */
    public int countItemsOfRestaurant(long restaurantId, Collection<Long> menuItemIds) {
        if (menuItemIds.isEmpty()) return 0;
        String sql = """
                SELECT COUNT(*)
                FROM menu_items m
                JOIN menu_categories mc ON mc.id = m.category_id
                WHERE mc.restaurant_id = :restaurantId AND m.id IN (:ids)
                """;
        Integer count = jdbc.queryForObject(sql, new MapSqlParameterSource()
                .addValue("restaurantId", restaurantId).addValue("ids", menuItemIds), Integer.class);
        return count == null ? 0 : count;
    }

    public long insert(long restaurantId, String name, String description, BigDecimal price, String imageUrl, boolean enabled) {
        String sql = """
                INSERT INTO combos (restaurant_id, name, description, price, image_url, is_available)
                VALUES (:restaurantId, :name, :description, :price, :imageUrl, :enabled)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("restaurantId", restaurantId).addValue("name", name).addValue("description", description)
                .addValue("price", price).addValue("imageUrl", imageUrl).addValue("enabled", enabled), keyHolder, new String[]{"id"});
        return keyHolder.getKey().longValue();
    }

    public int update(long restaurantId, long comboId, String name, String description, BigDecimal price, String imageUrl, boolean enabled) {
        String sql = """
                UPDATE combos SET name = :name, description = :description, price = :price,
                                  image_url = :imageUrl, is_available = :enabled
                WHERE id = :comboId AND restaurant_id = :restaurantId
                """;
        return jdbc.update(sql, new MapSqlParameterSource()
                .addValue("restaurantId", restaurantId).addValue("comboId", comboId).addValue("name", name)
                .addValue("description", description).addValue("price", price).addValue("imageUrl", imageUrl)
                .addValue("enabled", enabled));
    }

    public void replaceItems(long comboId, List<ComboItemRequest> items) {
        jdbc.update("DELETE FROM combo_items WHERE combo_id = :comboId", Map.of("comboId", comboId));
        String sql = "INSERT INTO combo_items (combo_id, menu_item_id, quantity) VALUES (:comboId, :menuItemId, :quantity)";
        for (ComboItemRequest item : items) {
            jdbc.update(sql, Map.of("comboId", comboId, "menuItemId", item.menuItemId(), "quantity", item.quantity()));
        }
    }

    public int delete(long restaurantId, long comboId) {
        return jdbc.update("DELETE FROM combos WHERE id = :comboId AND restaurant_id = :restaurantId",
                Map.of("comboId", comboId, "restaurantId", restaurantId));
    }
}
