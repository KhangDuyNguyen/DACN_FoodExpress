package vn.hutech.fooddelivery.eta;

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
import vn.hutech.fooddelivery.order.event.OrderStatusChangedEvent;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test tich hop du doan thoi gian giao (tuan 8) tren MySQL that trong Docker: xem truoc co ETA, dat COD thi
 * luu du doan sau commit, trang theo doi doc lai, giao xong ghi so phut thuc te. AI service tro toi cong khong
 * ai nghe nen luon dung cong thuc du phong (ket qua xac dinh). Can Docker dang chay.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=eta_test_secret_dai_hon_32_ky_tu_abcdefghijk",
        "app.admin.phone=",
        "app.admin.password=",
        "app.ai-service-url=http://127.0.0.1:9"
})
@AutoConfigureMockMvc
@Testcontainers
class EtaIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    static final String Q1 = "Cơm Nhà Demo - Chi nhánh Quận 1";
    // Giao ngay tai chi nhanh Quan 1: 0 km
    static final double Q1_LAT = 10.7812;
    static final double Q1_LNG = 106.7008;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    NamedParameterJdbcTemplate jdbc;

    @Autowired
    EtaListener etaListener;

    private String login(String phone) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"%s\",\"password\":\"Demo@12345\"}".formatted(phone)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(response).get("token").asText();
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private long itemId(String itemName) {
        return jdbc.queryForObject("""
                SELECT mi.id FROM menu_items mi
                JOIN menu_categories mc ON mc.id = mi.category_id
                JOIN restaurants r ON r.id = mc.restaurant_id
                WHERE r.name = :restaurantName AND mi.name = :itemName
                """, Map.of("restaurantName", Q1, "itemName", itemName), Long.class);
    }

    private JsonNode eta(String token, long orderId) throws Exception {
        return json(mockMvc.perform(get("/api/orders/" + orderId + "/eta").header("Authorization", token))
                .andExpect(status().isOk()));
    }

    @Test
    void previewOrderAndTrackingShowPredictedDeliveryTime() throws Exception {
        String customer = login("0911000001");
        mockMvc.perform(delete("/api/cart").header("Authorization", customer));
        mockMvc.perform(post("/api/cart/items").header("Authorization", customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"menuItemId\":%d,\"quantity\":2}".formatted(itemId("Cơm sườn nướng"))))
                .andExpect(status().isOk());

        // Xem truoc: cac truong tien giu nguyen o cap ngoai, them thoi gian giao du kien
        JsonNode preview = json(mockMvc.perform(post("/api/orders/preview").header("Authorization", customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveryLat\":%s,\"deliveryLng\":%s}".formatted(Q1_LAT, Q1_LNG)))
                .andExpect(status().isOk()));
        assertTrue(preview.get("subtotal").asInt() > 0);
        int previewMinutes = preview.get("estimatedMinutes").asInt();
        int prep = jdbc.queryForObject("SELECT prep_time_minutes FROM restaurants WHERE name = :name",
                Map.of("name", Q1), Integer.class);
        assertTrue(previewMinutes >= prep + 5, "chuan bi + ban giao: " + previewMinutes);
        assertEquals(previewMinutes - 5, preview.get("estimatedMinutesLow").asInt());
        assertEquals(previewMinutes + 5, preview.get("estimatedMinutesHigh").asInt());
        assertEquals("HEURISTIC", preview.get("etaMethod").asText());

        String order = """
                {"receiverName":"Khách Demo","receiverPhone":"0911000001",
                 "deliveryAddress":"12 Nguyễn Thị Minh Khai, Quận 1","deliveryLat":%s,"deliveryLng":%s,
                 "paymentMethod":"COD"}
                """.formatted(Q1_LAT, Q1_LNG);
        long orderId = json(mockMvc.perform(post("/api/orders").header("Authorization", customer)
                .contentType(MediaType.APPLICATION_JSON).content(order)).andExpect(status().isCreated()))
                .get("id").asLong();

        // Du doan duoc luu (va commit) ngay sau khi don vao bep
        Map<String, Object> saved = jdbc.queryForMap("""
                SELECT p.predicted_minutes, p.low_minutes, p.high_minutes, p.method, p.actual_minutes,
                       o.estimated_minutes
                FROM delivery_time_predictions p JOIN orders o ON o.id = p.order_id
                WHERE p.order_id = :id
                """, Map.of("id", orderId));
        int predicted = ((Number) saved.get("predicted_minutes")).intValue();
        assertEquals(predicted, ((Number) saved.get("estimated_minutes")).intValue());
        assertEquals(predicted - 5, ((Number) saved.get("low_minutes")).intValue());
        assertEquals("HEURISTIC", saved.get("method"));
        assertEquals(null, saved.get("actual_minutes"));

        JsonNode tracking = eta(customer, orderId);
        assertTrue(tracking.get("active").asBoolean());
        assertEquals(predicted, tracking.get("estimatedMinutes").asInt());
        int remaining = tracking.get("remainingMinutes").asInt();
        assertTrue(remaining >= predicted - 1 && remaining <= predicted, "con lai " + remaining);
        assertFalse(tracking.get("late").asBoolean());
        assertFalse(tracking.get("estimatedDeliveryAt").isNull());
        assertTrue(tracking.get("actualMinutes").isNull());
        assertTrue(tracking.get("methodLabel").asText().contains("thời gian chuẩn bị"));

        // Khach khac khong xem duoc, don khong ton tai thi 404
        mockMvc.perform(get("/api/orders/" + orderId + "/eta").header("Authorization", login("0911000002")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/orders/999999/eta").header("Authorization", customer))
                .andExpect(status().isNotFound());

        // Mat du doan (vd luc vao bep AI loi): trang theo doi du doan bu
        jdbc.update("DELETE FROM delivery_time_predictions WHERE order_id = :id", Map.of("id", orderId));
        assertEquals(predicted, eta(customer, orderId).get("estimatedMinutes").asInt());

        // Giao xong: ghi so phut thuc te, het "con lai"
        jdbc.update("UPDATE orders SET status = 'DELIVERED', delivered_at = NOW() WHERE id = :id",
                Map.of("id", orderId));
        long restaurantId = jdbc.queryForObject("SELECT restaurant_id FROM orders WHERE id = :id",
                Map.of("id", orderId), Long.class);
        etaListener.onStatusChanged(new OrderStatusChangedEvent(orderId, restaurantId, 0, "DELIVERING", "DELIVERED", 0));
        assertEquals(0, jdbc.queryForObject("SELECT actual_minutes FROM delivery_time_predictions WHERE order_id = :id",
                Map.of("id", orderId), Integer.class));
        JsonNode done = eta(customer, orderId);
        assertFalse(done.get("active").asBoolean());
        assertEquals(0, done.get("actualMinutes").asInt());
        assertTrue(done.get("remainingMinutes").isNull());
    }
}
