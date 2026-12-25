package vn.hutech.fooddelivery.ai;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import vn.hutech.fooddelivery.order.DeliveryFeeRule;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 2 cau SQL chatbot tu train dung de tra loi, chay tren MySQL that (can Docker Desktop). */
@SpringBootTest(properties = {
        "app.jwt.secret=chat_repository_test_secret_dai_hon_32_ky_tu",
        "app.admin.phone=",
        "app.admin.password="
})
@Testcontainers
class ChatRepositoryIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    @Autowired
    ChatRepository repository;

    @Autowired
    NamedParameterJdbcTemplate jdbc;

    @Test
    void latestOrderPrefersOrderStillInProgressAndNeverShowsOtherCustomers() {
        long customer = userId("0911000001");
        long otherCustomer = userId("0911000002");
        assertTrue(repository.findLatestOrder(customer).isEmpty());

        insertOrder("FDTEST0001", customer, "DELIVERING");
        insertOrder("FDTEST0002", customer, "DELIVERED");   // moi hon nhung da xong
        insertOrder("FDTEST0003", otherCustomer, "PLACED"); // cua nguoi khac

        ChatRepository.LatestOrder order = repository.findLatestOrder(customer).orElseThrow();
        assertEquals("FDTEST0001", order.code());
        assertEquals("DELIVERING", order.status());
        assertEquals(0, new BigDecimal("60000").compareTo(order.totalAmount()));
    }

    @Test
    void activeFeeRuleComesFromSeed() {
        // V20261107_02: 15.000d cho 2 km dau, them 5.000d moi km
        DeliveryFeeRule rule = repository.findActiveFeeRule().orElseThrow();

        assertEquals(0, new BigDecimal("15000").compareTo(rule.baseFee()));
        assertEquals(0, new BigDecimal("2").compareTo(rule.baseDistanceKm()));
        assertEquals(0, new BigDecimal("5000").compareTo(rule.perKmFee()));
    }

    private long userId(String phone) {
        return jdbc.queryForObject("SELECT id FROM users WHERE phone = :phone", Map.of("phone", phone), Long.class);
    }

    private void insertOrder(String code, long customerId, String status) {
        jdbc.update("""
                INSERT INTO orders (code, customer_id, restaurant_id, status, receiver_name, receiver_phone,
                                    delivery_address, delivery_lat, delivery_lng, subtotal, delivery_fee, total_amount)
                SELECT :code, :customerId, MIN(id), :status, 'Khách Test', '0911000001', '10 Lê Lợi',
                       10.77, 106.70, 45000, 15000, 60000
                FROM restaurants
                """, Map.of("code", code, "customerId", customerId, "status", status));
    }
}
