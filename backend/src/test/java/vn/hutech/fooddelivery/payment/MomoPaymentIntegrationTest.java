package vn.hutech.fooddelivery.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import vn.hutech.fooddelivery.assignment.AssignmentService;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Thanh toan MoMo sandbox (Module O, tuan 7): dat don MoMo, IPN, trang quay ve, don qua han, hoan tien.
 * Dung khoa gia. MomoClient (goi API create/query/refund cua MoMo) va AssignmentService (cua An) duoc thay bang mock.
 * Can Docker Desktop dang chay.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=momo_payment_test_secret_dai_hon_32_ky_tu_ab",
        "app.admin.phone=",
        "app.admin.password=",
        "app.momo.partner-code=" + MomoPaymentIntegrationTest.PARTNER_CODE,
        "app.momo.access-key=" + MomoPaymentIntegrationTest.ACCESS_KEY,
        "app.momo.secret-key=" + MomoPaymentIntegrationTest.SECRET,
        "app.momo.api-url=https://test-payment.momo.vn/v2/gateway/api",
        "app.momo.redirect-url=http://localhost:5173/payment/momo-return",
        "app.momo.ipn-url=http://localhost:8080/api/payments/momo/ipn",
        // Tat tac vu quet dinh ky; test goi thang service cho chu dong
        "app.momo.cleanup.enabled=false",
        "app.vnpay.cleanup.enabled=false"
})
@AutoConfigureMockMvc
@Testcontainers
class MomoPaymentIntegrationTest {

    static final String PARTNER_CODE = "MOMOTEST";
    static final String ACCESS_KEY = "khoa_truy_cap_gia";
    static final String SECRET = "khoa_bi_mat_gia_cho_test";
    static final String PAY_URL = "https://test-payment.momo.vn/v2/gateway/pay?t=abc";
    static final long TRANS_ID = 4088878653L;

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    NamedParameterJdbcTemplate jdbc;

    @MockitoBean
    AssignmentService assignmentService;

    @MockitoBean
    MomoClient momoClient;

    @Autowired
    MomoService momoService;

    @Autowired
    RefundService refundService;

    @BeforeEach
    void momoCreatesPaymentLinks() {
        when(momoClient.create(any(), any())).thenReturn(new MomoClient.CreateResult(0, "Thành công.", PAY_URL));
    }

    // ----- Dat don -----

    @Test
    void momoOrderWaitsForPaymentAndGetsPayUrl() throws Exception {
        String customer = login("0911000001");
        JsonNode order = placeOrder(customer, "MOMO");
        long orderId = order.get("id").asLong();
        String code = order.get("code").asText();
        BigDecimal total = new BigDecimal(order.get("totalAmount").asText());

        assertEquals("PENDING_PAYMENT", order.get("status").asText());
        assertEquals("MOMO", order.get("paymentMethod").asText());
        assertEquals("PENDING", order.get("paymentStatus").asText());
        assertEquals(PAY_URL, order.get("paymentUrl").asText());

        // Tao giao dich MoMo voi ma don va dung tong tien don
        verify(momoClient).create(code, total);
        Map<String, Object> payment = jdbc.queryForMap(
                "SELECT method, amount, status, transaction_ref FROM payments WHERE order_id = :id", Map.of("id", orderId));
        assertEquals("MOMO", payment.get("method"));
        assertEquals("PENDING", payment.get("status"));
        assertEquals(code, payment.get("transaction_ref"));
        assertEquals(0, total.compareTo((BigDecimal) payment.get("amount")));

        // Chua tra tien: quan chua thay don, chua moi tai xe
        verify(assignmentService, never()).createOffer(anyLong());
        assertFalse(merchantSeesOrder(orderId));
    }

    @Test
    void momoRefusingToCreatePaymentRollsBackTheOrder() throws Exception {
        String customer = login("0911000001");
        when(momoClient.create(any(), any())).thenReturn(
                new MomoClient.CreateResult(22, "Số tiền giao dịch nằm ngoài phạm vi cho phép.", null));
        String body = prepareCartAndOrderBody(customer, "MOMO");
        long ordersBefore = countOrders();

        mockMvc.perform(post("/api/orders").header("Authorization", customer)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("MoMo")));

        // Khong tao don, khong tao giao dich, gio con nguyen de khach chon cach khac
        assertEquals(ordersBefore, countOrders());
        assertEquals(1, cartItemCount("0911000001"));
    }

    // ----- IPN (MoMo POST JSON, minh tra 204) -----

    @Test
    void successfulIpnPlacesOrderExactlyOnce() throws Exception {
        JsonNode order = placeOrder(login("0911000001"), "MOMO");
        long orderId = order.get("id").asLong();
        Map<String, Object> ipn = momoResult(order.get("code").asText(), amountOf(order), 0);

        callIpn(ipn).andExpect(status().isNoContent());

        assertEquals("PLACED", orderStatus(orderId));
        Map<String, Object> payment = paymentOf(orderId);
        assertEquals("SUCCESS", payment.get("status"));
        String payload = String.valueOf(payment.get("gateway_payload"));
        assertTrue(payload.contains(String.valueOf(TRANS_ID)), payload);  // luu transId de hoan tien sau nay
        assertFalse(payload.contains("signature"), payload);
        assertEquals("Đã thanh toán MoMo", jdbc.queryForObject("""
                SELECT note FROM order_status_history WHERE order_id = :id AND status = 'PLACED'
                """, Map.of("id", orderId), String.class));
        verify(assignmentService).createOffer(orderId);
        assertTrue(merchantSeesOrder(orderId));

        // MoMo goi lai: van 204 nhung khong xu ly lan 2
        clearInvocations(assignmentService);
        callIpn(ipn).andExpect(status().isNoContent());
        verify(assignmentService, never()).createOffer(anyLong());
    }

    @Test
    void ipnWithBadSignatureWrongAmountOrUnknownOrderChangesNothing() throws Exception {
        JsonNode order = placeOrder(login("0911000001"), "MOMO");
        long orderId = order.get("id").asLong();
        String code = order.get("code").asText();

        // Sua so tien SAU khi ky -> chu ky sai
        Map<String, Object> tampered = momoResult(code, amountOf(order), 0);
        tampered.put("amount", 1000L);
        callIpn(tampered).andExpect(status().isNoContent());
        // Ky dung nhung so tien khac don
        callIpn(momoResult(code, 1000L, 0)).andExpect(status().isNoContent());
        // Ma don khong co
        callIpn(momoResult("FD000000000000", amountOf(order), 0)).andExpect(status().isNoContent());

        assertEquals("PENDING_PAYMENT", orderStatus(orderId));
        assertEquals("PENDING", paymentOf(orderId).get("status"));
        verify(assignmentService, never()).createOffer(anyLong());
    }

    @Test
    void failedIpnCancelsOrder() throws Exception {
        JsonNode order = placeOrder(login("0911000001"), "MOMO");
        long orderId = order.get("id").asLong();

        // 1006 = khach tu choi xac nhan thanh toan
        callIpn(momoResult(order.get("code").asText(), amountOf(order), 1006)).andExpect(status().isNoContent());

        assertEquals("CANCELLED", orderStatus(orderId));
        assertEquals("Thanh toán MoMo không thành công (mã 1006)", jdbc.queryForObject(
                "SELECT cancel_reason FROM orders WHERE id = :id", Map.of("id", orderId), String.class));
        assertEquals("FAILED", paymentOf(orderId).get("status"));
        assertFalse(merchantSeesOrder(orderId));
    }

    // ----- Trang quay ve -----

    @Test
    void returnPageAsksMomoWhileOrderStillWaitsThenStopsAsking() throws Exception {
        JsonNode order = placeOrder(login("0911000001"), "MOMO");
        long orderId = order.get("id").asLong();
        String code = order.get("code").asText();
        when(momoClient.query(code)).thenReturn(new MomoClient.QueryResult(0, amountOf(order),
                Map.of("resultCode", 0, "transId", TRANS_ID, "amount", amountOf(order))));

        callReturn(momoResult(code, amountOf(order), 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(orderId))
                .andExpect(jsonPath("$.orderCode").value(code))
                .andExpect(jsonPath("$.paymentStatus").value("SUCCESS"))
                .andExpect(jsonPath("$.success").value(true));
        verify(momoClient).query(code);
        assertEquals("PLACED", orderStatus(orderId));

        // Tai lai trang: da xu ly, khong hoi MoMo nua
        clearInvocations(momoClient);
        callReturn(momoResult(code, amountOf(order), 0)).andExpect(jsonPath("$.success").value(true));
        verify(momoClient, never()).query(any());
    }

    @Test
    void returnPageRejectsTamperedParameters() throws Exception {
        JsonNode order = placeOrder(login("0911000001"), "MOMO");
        Map<String, Object> tampered = momoResult(order.get("code").asText(), amountOf(order), 1006);
        tampered.put("resultCode", 0);

        callReturn(tampered)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("chữ ký")));
        verify(momoClient, never()).query(any());
        assertEquals("PENDING_PAYMENT", orderStatus(order.get("id").asLong()));
    }

    // ----- Don qua han -----

    @Test
    void overdueOrdersAreSettledOnlyWhenMomoGivesAFinalAnswer() throws Exception {
        JsonNode expired = placeOrder(login("0911000001"), "MOMO");
        JsonNode waiting = placeOrder(login("0911000001"), "MOMO");
        makeOverdue(expired.get("id").asLong());
        makeOverdue(waiting.get("id").asLong());
        // 1005 = link thanh toan da het han (ket qua cuoi); 1000 = van dang cho khach xac nhan
        when(momoClient.query(expired.get("code").asText())).thenReturn(
                new MomoClient.QueryResult(1005, amountOf(expired), Map.of("resultCode", 1005)));
        when(momoClient.query(waiting.get("code").asText())).thenReturn(
                new MomoClient.QueryResult(1000, amountOf(waiting), Map.of("resultCode", 1000)));

        assertEquals(1, momoService.settleExpiredPayments());

        assertEquals("CANCELLED", orderStatus(expired.get("id").asLong()));
        assertEquals("Thanh toán MoMo không thành công (mã 1005)", jdbc.queryForObject(
                "SELECT cancel_reason FROM orders WHERE id = :id", Map.of("id", expired.get("id").asLong()), String.class));
        assertEquals("PENDING_PAYMENT", orderStatus(waiting.get("id").asLong()));

        // Tra lai thoi diem cu de giao dich con cho khong lam lech so dem cua test khac
        jdbc.update("UPDATE payments SET created_at = created_at + INTERVAL 20 MINUTE WHERE order_id = :id",
                Map.of("id", waiting.get("id").asLong()));
    }

    // ----- Hoan tien -----

    @Test
    void cancellingPaidMomoOrderIsRefundedThroughMomo() throws Exception {
        String customer = login("0911000001");
        JsonNode order = placeOrder(customer, "MOMO");
        long orderId = order.get("id").asLong();
        String code = order.get("code").asText();
        callIpn(momoResult(code, amountOf(order), 0)).andExpect(status().isNoContent());

        mockMvc.perform(post("/api/orders/{id}/cancel", orderId).header("Authorization", customer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Đặt nhầm\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("REFUNDING"));

        when(momoClient.refund(any())).thenReturn(new MomoClient.RefundResult(0, Map.of("resultCode", 0)));
        refundService.sendPendingRefunds();

        // Gui MoMo dung giao dich: transId luu tu IPN, dung so tien da tra
        ArgumentCaptor<RefundRow> captor = ArgumentCaptor.forClass(RefundRow.class);
        verify(momoClient, atLeastOnce()).refund(captor.capture());
        RefundRow sent = captor.getAllValues().stream().filter(r -> code.equals(r.transactionRef())).findFirst()
                .orElseThrow();
        assertEquals("MOMO", sent.method());
        assertEquals(String.valueOf(TRANS_ID), sent.gatewayTransactionNo());
        assertEquals(0, BigDecimal.valueOf(amountOf(order)).compareTo(sent.amount()));
        assertEquals("REFUNDED", paymentOf(orderId).get("status"));
        mockMvc.perform(get("/api/orders/{id}", orderId).header("Authorization", customer))
                .andExpect(jsonPath("$.paymentStatus").value("REFUNDED"));
    }

    // ----- Ham tien ich -----

    private String login(String phone) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"%s\",\"password\":\"Demo@12345\"}".formatted(phone)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(response).get("token").asText();
    }

    private JsonNode placeOrder(String token, String paymentMethod) throws Exception {
        String body = prepareCartAndOrderBody(token, paymentMethod);
        String response = mockMvc.perform(post("/api/orders").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(response);
    }

    /** Gio chi con 1 phan Com suon nuong (45.000d); tra ve body dat hang voi cach thanh toan da chon. */
    private String prepareCartAndOrderBody(String token, String paymentMethod) throws Exception {
        long menuItemId = jdbc.queryForObject("""
                SELECT mi.id FROM menu_items mi
                JOIN menu_categories mc ON mc.id = mi.category_id
                JOIN restaurants r ON r.id = mc.restaurant_id
                WHERE r.name = 'Cơm Nhà Demo - Chi nhánh Quận 1' AND mi.name = 'Cơm sườn nướng'
                """, Map.of(), Long.class);
        mockMvc.perform(delete("/api/cart").header("Authorization", token)).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/cart/items").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"menuItemId\":%d,\"quantity\":1}".formatted(menuItemId)))
                .andExpect(status().isOk());
        return """
                {"receiverName":"Khách Test","receiverPhone":"0911000001",
                 "deliveryAddress":"10 Lê Lợi, Quận 1","deliveryLat":10.7756,"deliveryLng":106.7004,
                 "paymentMethod":"%s"}
                """.formatted(paymentMethod);
    }

    /** Tong tien don (MoMo dung so dong, khong nhan 100 nhu VNPay). */
    private static long amountOf(JsonNode order) {
        return new BigDecimal(order.get("totalAmount").asText()).longValueExact();
    }

    /** Ket qua MoMo gui ve (IPN hoac trang quay ve), ky bang khoa test giong cach MoMo ky. */
    private static Map<String, Object> momoResult(String orderId, long amount, int resultCode) {
        Map<String, Object> body = new HashMap<>();
        body.put("partnerCode", PARTNER_CODE);
        body.put("orderId", orderId);
        body.put("requestId", "req-" + orderId);
        body.put("amount", amount);
        body.put("orderInfo", "Thanh toan don hang " + orderId);
        body.put("orderType", "momo_wallet");
        body.put("transId", TRANS_ID);
        body.put("resultCode", resultCode);
        body.put("message", resultCode == 0 ? "Thành công." : "Giao dịch bị từ chối bởi người dùng.");
        body.put("payType", "qr");
        body.put("responseTime", 1721720663942L);
        body.put("extraData", "");
        body.put("signature", MomoSigner.hmacSha256(SECRET,
                MomoSigner.data(ACCESS_KEY, body, MomoSigner.RESULT_FIELDS)));
        return body;
    }

    private ResultActions callIpn(Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/api/payments/momo/ipn")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    /** Trang web goi khi khach quay ve; tham so MoMo nam tren URL (deu la chuoi). */
    private ResultActions callReturn(Map<String, Object> params) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/payments/momo/return");
        params.forEach((name, value) -> request.param(name, String.valueOf(value)));
        return mockMvc.perform(request);
    }

    private boolean merchantSeesOrder(long orderId) throws Exception {
        String response = mockMvc.perform(get("/api/merchant/orders").param("size", "50")
                        .header("Authorization", login("0922000001")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        for (JsonNode item : objectMapper.readTree(response).get("items")) {
            if (item.get("id").asLong() == orderId) {
                return true;
            }
        }
        return false;
    }

    private void makeOverdue(long orderId) {
        jdbc.update("UPDATE payments SET created_at = created_at - INTERVAL 20 MINUTE WHERE order_id = :id",
                Map.of("id", orderId));
    }

    private long countOrders() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM orders", Map.of(), Long.class);
    }

    private String orderStatus(long orderId) {
        return jdbc.queryForObject("SELECT status FROM orders WHERE id = :id", Map.of("id", orderId), String.class);
    }

    private Map<String, Object> paymentOf(long orderId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT status, gateway_payload FROM payments WHERE order_id = :id", Map.of("id", orderId));
        assertEquals(1, rows.size());
        return rows.get(0);
    }

    private int cartItemCount(String phone) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM cart_items ci
                JOIN carts c ON c.id = ci.cart_id
                JOIN users u ON u.id = c.user_id
                WHERE u.phone = :phone
                """, Map.of("phone", phone), Integer.class);
    }
}
