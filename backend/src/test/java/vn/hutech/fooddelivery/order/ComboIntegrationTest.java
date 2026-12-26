package vn.hutech.fooddelivery.order;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test tich hop combo (tuan 8) tren MySQL that trong Docker, dung du lieu seed "Com Nha Demo - Quan 1"
 * (chu quan 0922000001) va "Bun Cha Demo" (chu quan 0922000002):
 * quan tao combo -> menu cong khai co combo -> khach them vao gio -> dat COD -> don luu mon trong combo.
 * Moi test tu xoa gio truoc va xoa combo da tao trong finally. Can Docker dang chay.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=combo_test_secret_dai_hon_32_ky_tu_abcdefgh",
        "app.admin.phone=",
        "app.admin.password="
})
@AutoConfigureMockMvc
@Testcontainers
class ComboIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    static final String Q1 = "Cơm Nhà Demo - Chi nhánh Quận 1";
    static final String BUN_CHA = "Bún Chả Demo";
    // Giao ngay tai chi nhanh Quan 1: 0 km, phi ship 15.000d
    static final double Q1_LAT = 10.7812;
    static final double Q1_LNG = 106.7008;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    NamedParameterJdbcTemplate jdbc;

    // ----- Ham tien ich -----

    private String login(String phone) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"%s\",\"password\":\"Demo@12345\"}".formatted(phone)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(response).get("token").asText();
    }

    private long restaurantId(String name) {
        return jdbc.queryForObject("SELECT id FROM restaurants WHERE name = :name", Map.of("name", name), Long.class);
    }

    private long itemId(String restaurantName, String itemName) {
        return jdbc.queryForObject("""
                SELECT mi.id FROM menu_items mi
                JOIN menu_categories mc ON mc.id = mi.category_id
                JOIN restaurants r ON r.id = mc.restaurant_id
                WHERE r.name = :restaurantName AND mi.name = :itemName
                """, Map.of("restaurantName", restaurantName, "itemName", itemName), Long.class);
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private static String comboBody(String name, int price, Boolean isAvailable, long... itemAndQuantity) {
        StringBuilder items = new StringBuilder();
        for (int i = 0; i < itemAndQuantity.length; i += 2) {
            if (i > 0) items.append(',');
            items.append("{\"menuItemId\":%d,\"quantity\":%d}".formatted(itemAndQuantity[i], itemAndQuantity[i + 1]));
        }
        String available = isAvailable == null ? "" : ",\"isAvailable\":" + isAvailable;
        return "{\"name\":\"%s\",\"price\":%d%s,\"items\":[%s]}".formatted(name, price, available, items);
    }

    private ResultActions postCombo(String token, long restaurantId, String body) throws Exception {
        return mockMvc.perform(post("/api/merchant/restaurants/" + restaurantId + "/combos")
                .header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createCombo(String token, long restaurantId, String body, List<Long> created) throws Exception {
        long id = json(postCombo(token, restaurantId, body).andExpect(status().isCreated())).get("id").asLong();
        created.add(id);
        return id;
    }

    private void deleteCombos(String token, long restaurantId, List<Long> ids) throws Exception {
        for (long id : ids) {
            mockMvc.perform(delete("/api/merchant/restaurants/" + restaurantId + "/combos/" + id)
                    .header("Authorization", token));
        }
    }

    private ResultActions addToCart(String token, String body) throws Exception {
        return mockMvc.perform(post("/api/cart/items").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void clearCart(String token) throws Exception {
        mockMvc.perform(delete("/api/cart").header("Authorization", token)).andExpect(status().isNoContent());
    }

    private ResultActions placeOrder(String token) throws Exception {
        String body = """
                {"receiverName":"Khách Demo","receiverPhone":"0911000001",
                 "deliveryAddress":"12 Nguyễn Thị Minh Khai, Quận 1","deliveryLat":%s,"deliveryLng":%s,
                 "paymentMethod":"COD"}
                """.formatted(Q1_LAT, Q1_LNG);
        return mockMvc.perform(post("/api/orders").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private JsonNode publicCombo(long restaurantId, long comboId) throws Exception {
        JsonNode menu = json(mockMvc.perform(get("/api/restaurants/" + restaurantId + "/menu"))
                .andExpect(status().isOk()));
        for (JsonNode combo : menu.get("combos")) {
            if (combo.get("id").asLong() == comboId) return combo;
        }
        return null;
    }

    // ----- Luong chinh -----

    @Test
    void customerOrdersComboAndOrderKeepsItsItems() throws Exception {
        String merchant = login("0922000001");
        String customer = login("0911000001");
        long q1 = restaurantId(Q1);
        long suon = itemId(Q1, "Cơm sườn nướng");
        long canh = itemId(Q1, "Canh chua cá lóc");
        List<Long> created = new ArrayList<>();
        try {
            // Gui mon theo thu tu nguoc, combo van liet ke theo thu tu tren menu (nhom Com truoc Mon them)
            long comboId = createCombo(merchant, q1, comboBody("Combo Trưa Test", 75000, null, canh, 2, suon, 1), created);

            JsonNode shown = publicCombo(q1, comboId);
            assertTrue(shown != null && shown.get("isAvailable").asBoolean());
            assertEquals("Cơm sườn nướng", shown.get("items").get(0).get("name").asText());
            assertEquals(2, shown.get("items").get(1).get("quantity").asInt());

            // Them 2 lan cung combo, cung ghi chu: cong don thanh 1 dong x2
            clearCart(customer);
            addToCart(customer, "{\"comboId\":%d,\"quantity\":1}".formatted(comboId)).andExpect(status().isOk());
            addToCart(customer, "{\"comboId\":%d,\"quantity\":1}".formatted(comboId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].comboId").value(comboId))
                    .andExpect(jsonPath("$.items[0].menuItemId").doesNotExist())
                    .andExpect(jsonPath("$.items[0].name").value("Combo Trưa Test"))
                    .andExpect(jsonPath("$.items[0].unitPrice").value(75000))
                    .andExpect(jsonPath("$.items[0].quantity").value(2))
                    .andExpect(jsonPath("$.items[0].isAvailable").value(true))
                    .andExpect(jsonPath("$.items[0].comboItems[0]").value("1x Cơm sườn nướng"))
                    .andExpect(jsonPath("$.items[0].comboItems[1]").value("2x Canh chua cá lóc"))
                    .andExpect(jsonPath("$.subtotal").value(150000));

            long orderId = json(placeOrder(customer).andExpect(status().isCreated())).get("id").asLong();

            // Dong trong don: menu_item_id NULL, combo_id, ten va gia luc dat; mon trong combo luu o order_item_options
            Map<String, Object> row = jdbc.queryForMap("""
                    SELECT id, menu_item_id, combo_id, item_name, unit_price, quantity
                    FROM order_items WHERE order_id = :orderId
                    """, Map.of("orderId", orderId));
            assertNull(row.get("menu_item_id"));
            assertEquals(comboId, ((Number) row.get("combo_id")).longValue());
            assertEquals("Combo Trưa Test", row.get("item_name"));
            assertEquals(75000, ((Number) row.get("unit_price")).intValue());
            assertEquals(2, ((Number) row.get("quantity")).intValue());
            List<String> parts = jdbc.queryForList("""
                    SELECT option_name FROM order_item_options
                    WHERE order_item_id = :itemId AND option_id IS NULL AND extra_price = 0
                    ORDER BY id
                    """, Map.of("itemId", row.get("id")), String.class);
            assertEquals(List.of("1x Cơm sườn nướng", "2x Canh chua cá lóc"), parts);

            mockMvc.perform(get("/api/orders/" + orderId).header("Authorization", customer))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.subtotal").value(150000))
                    .andExpect(jsonPath("$.items[0].comboId").value(comboId))
                    .andExpect(jsonPath("$.items[0].options[1].name").value("2x Canh chua cá lóc"))
                    .andExpect(jsonPath("$.items[0].options[1].extraPrice").value(0));
            mockMvc.perform(get("/api/merchant/orders/" + orderId).header("Authorization", merchant))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items[0].name").value("Combo Trưa Test"))
                    .andExpect(jsonPath("$.items[0].options.length()").value(2));

            // Quan sua combo sau khi dat: don cu van giu ten va mon luc dat
            mockMvc.perform(put("/api/merchant/restaurants/" + q1 + "/combos/" + comboId)
                            .header("Authorization", merchant).contentType(MediaType.APPLICATION_JSON)
                            .content(comboBody("Combo Trưa Mới", 80000, true, suon, 1)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(1));
            mockMvc.perform(get("/api/orders/" + orderId).header("Authorization", customer))
                    .andExpect(jsonPath("$.items[0].name").value("Combo Trưa Test"))
                    .andExpect(jsonPath("$.items[0].options.length()").value(2));
        } finally {
            deleteCombos(merchant, q1, created);
            clearCart(customer);
        }
    }

    // ----- Luat cua quan va cua gio -----

    @Test
    void merchantRulesForCombos() throws Exception {
        String merchant = login("0922000001");
        String otherMerchant = login("0922000002");
        long q1 = restaurantId(Q1);
        long bunCha = restaurantId(BUN_CHA);
        long suon = itemId(Q1, "Cơm sườn nướng");
        long traDa = itemId(Q1, "Trà đá");
        List<Long> created = new ArrayList<>();
        try {
            postCombo(merchant, q1, comboBody("Combo trùng", 50000, null, suon, 1, suon, 1))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(containsString("Mỗi món chỉ chọn 1 lần")));
            postCombo(merchant, q1, comboBody("Combo khác quán", 50000, null, suon, 1, itemId(BUN_CHA, "Nem rán"), 1))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Combo chỉ được gồm các món của quán này"));
            postCombo(merchant, q1, "{\"name\":\"Combo rỗng\",\"price\":50000,\"items\":[]}")
                    .andExpect(status().isBadRequest());
            postCombo(merchant, bunCha, comboBody("Combo quán người khác", 50000, null, itemId(BUN_CHA, "Nem rán"), 1))
                    .andExpect(status().isForbidden());

            long comboId = createCombo(merchant, q1, comboBody("Combo Sườn Trà", 48000, null, suon, 1, traDa, 1), created);
            // Chu quan khac khong sua / xoa duoc combo cua Quan 1
            mockMvc.perform(delete("/api/merchant/restaurants/" + q1 + "/combos/" + comboId)
                            .header("Authorization", otherMerchant))
                    .andExpect(status().isForbidden());
            // Combo khong thuoc quan trong duong dan thi coi nhu khong co
            mockMvc.perform(put("/api/merchant/restaurants/" + q1 + "/combos/999999")
                            .header("Authorization", merchant).contentType(MediaType.APPLICATION_JSON)
                            .content(comboBody("Không có", 1000, null, suon, 1)))
                    .andExpect(status().isNotFound());
            mockMvc.perform(get("/api/merchant/restaurants/" + q1 + "/combos").header("Authorization", merchant))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id == %d)].name".formatted(comboId)).value("Combo Sườn Trà"));
        } finally {
            deleteCombos(merchant, q1, created);
        }
    }

    @Test
    void unavailableCombosCannotBeOrdered() throws Exception {
        String merchant = login("0922000001");
        String customer = login("0911000001");
        long q1 = restaurantId(Q1);
        long suon = itemId(Q1, "Cơm sườn nướng");
        long traDa = itemId(Q1, "Trà đá");
        // Seed: "Com ga xoi mo" dang het hang
        long gaXoiMo = itemId(Q1, "Cơm gà xối mỡ");
        List<Long> created = new ArrayList<>();
        try {
            clearCart(customer);
            // Sai cach goi: phai chon dung 1 trong 2 (mon hoac combo), combo khong co tuy chon
            long comboId = createCombo(merchant, q1, comboBody("Combo Sườn Trà", 48000, null, suon, 1, traDa, 1), created);
            addToCart(customer, "{\"menuItemId\":%d,\"comboId\":%d,\"quantity\":1}".formatted(suon, comboId))
                    .andExpect(status().isBadRequest());
            addToCart(customer, "{\"quantity\":1}").andExpect(status().isBadRequest());
            addToCart(customer, "{\"comboId\":%d,\"quantity\":1,\"optionIds\":[1]}".formatted(comboId))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Combo không có tùy chọn"));
            addToCart(customer, "{\"comboId\":999999,\"quantity\":1}").andExpect(status().isNotFound());

            // Combo co mon het hang: van hien tren menu nhung khong dat duoc
            long soldOut = createCombo(merchant, q1, comboBody("Combo Gà", 55000, null, gaXoiMo, 1, traDa, 1), created);
            JsonNode shown = publicCombo(q1, soldOut);
            assertTrue(shown != null && !shown.get("isAvailable").asBoolean());
            addToCart(customer, "{\"comboId\":%d,\"quantity\":1}".formatted(soldOut))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Combo \"Combo Gà\" đã hết"));

            // Quan tat combo sau khi khach da them vao gio: gio bao het, khong dat duoc, menu an combo
            addToCart(customer, "{\"comboId\":%d,\"quantity\":1}".formatted(comboId)).andExpect(status().isOk());
            mockMvc.perform(put("/api/merchant/restaurants/" + q1 + "/combos/" + comboId)
                            .header("Authorization", merchant).contentType(MediaType.APPLICATION_JSON)
                            .content(comboBody("Combo Sườn Trà", 48000, false, suon, 1, traDa, 1)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.enabled").value(false));
            assertNull(publicCombo(q1, comboId));
            mockMvc.perform(get("/api/cart").header("Authorization", customer))
                    .andExpect(jsonPath("$.items[0].isAvailable").value(false));
            long ordersBefore = jdbc.queryForObject("SELECT COUNT(*) FROM orders", Map.of(), Long.class);
            placeOrder(customer)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value(containsString("Combo \"Combo Sườn Trà\" đã hết")));
            assertEquals(ordersBefore, jdbc.queryForObject("SELECT COUNT(*) FROM orders", Map.of(), Long.class));
            addToCart(customer, "{\"comboId\":%d,\"quantity\":1}".formatted(comboId)).andExpect(status().isConflict());

            // Quan xoa combo: dong trong gio bi xoa theo; gio rong nen them mon quan khac khong can replaceCart
            deleteCombos(merchant, q1, List.of(comboId));
            created.remove(Long.valueOf(comboId));
            JsonNode cart = json(mockMvc.perform(get("/api/cart").header("Authorization", customer)));
            assertFalse(cart.get("items").elements().hasNext());
            addToCart(customer, "{\"menuItemId\":%d,\"quantity\":1}".formatted(itemId(BUN_CHA, "Nem rán")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.restaurantName").value(BUN_CHA));
        } finally {
            deleteCombos(merchant, q1, created);
            clearCart(customer);
        }
    }

    @Test
    void comboFromAnotherRestaurantNeedsReplaceCart() throws Exception {
        String merchant = login("0922000001");
        String customer = login("0911000001");
        long q1 = restaurantId(Q1);
        List<Long> created = new ArrayList<>();
        try {
            long comboId = createCombo(merchant, q1,
                    comboBody("Combo Sườn", 45000, null, itemId(Q1, "Cơm sườn nướng"), 1), created);
            clearCart(customer);
            addToCart(customer, "{\"menuItemId\":%d,\"quantity\":1}".formatted(itemId(BUN_CHA, "Nem rán")))
                    .andExpect(status().isOk());
            addToCart(customer, "{\"comboId\":%d,\"quantity\":1}".formatted(comboId))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Giỏ hàng đang có món của quán khác"));
            addToCart(customer, "{\"comboId\":%d,\"quantity\":1,\"replaceCart\":true}".formatted(comboId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.restaurantName").value(Q1))
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].comboId").value(comboId));
        } finally {
            deleteCombos(merchant, q1, created);
            clearCart(customer);
        }
    }
}
