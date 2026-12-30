package vn.hutech.fooddelivery.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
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

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Thanh toan VietQR qua SePay (tuan 11): dat don, webhook bao tien vao, het han, tien khong khop don, admin tra lai tien.
 * Chu ky webhook tinh rieng trong test (khong dung SePaySigner) de kiem ca cach ky.
 * AssignmentService (cua An), VnPayClient, MomoClient duoc thay bang mock. Can Docker Desktop dang chay.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=vietqr_payment_test_secret_dai_hon_32_ky_tu_ab",
        "app.admin.phone=",
        "app.admin.password=",
        "app.vietqr.bank=MBBank",
        "app.vietqr.account-number=" + VietQrPaymentIntegrationTest.ACCOUNT,
        "app.vietqr.account-name=FOOD EXPRESS",
        "app.vietqr.webhook-secret=" + VietQrPaymentIntegrationTest.SECRET,
        // VNPay co khoa gia: yeu cau hoan tien VietQR ma lot sang VNPay thi test phai thay
        "app.vnpay.tmn-code=VNPTEST",
        "app.vnpay.hash-secret=khoa_vnpay_gia_cho_test",
        // Tat tac vu quet dinh ky; test goi thang service cho chu dong
        "app.vietqr.cleanup.enabled=false",
        "app.momo.cleanup.enabled=false",
        "app.vnpay.cleanup.enabled=false"
})
@AutoConfigureMockMvc
@Testcontainers
class VietQrPaymentIntegrationTest {

    static final String ACCOUNT = "0123456789";
    static final String SECRET = "khoa_webhook_gia_cho_test";
    /** 1 phan Com suon nuong 45.000d + phi giao 15.000d (duoi 2 km). */
    static final long TOTAL = 60_000;
    /** Ma giao dich SePay: moi lan tien vao 1 so khac nhau. */
    static final AtomicLong SEPAY_ID = new AtomicLong(92_704);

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
    VnPayClient vnPayClient;

    @MockitoBean
    MomoClient momoClient;

    @Autowired
    VietQrService vietQrService;

    @Autowired
    RefundService refundService;

    @Autowired
    RefundRepository refundRepository;

    // ----- Dat don -----

    @Test
    void vietQrOrderWaitsForTransferAndShowsWhatToPay() throws Exception {
        String customer = login("0911000001");
        JsonNode order = placeOrder(customer, "VIETQR");
        long orderId = order.get("id").asLong();
        String code = order.get("code").asText();

        assertEquals("PENDING_PAYMENT", order.get("status").asText());
        assertEquals("VIETQR", order.get("paymentMethod").asText());
        assertEquals("PENDING", order.get("paymentStatus").asText());
        assertTrue(order.get("paymentUrl").isNull());

        JsonNode qr = qrInfo(customer, orderId);
        assertEquals(code, qr.get("orderCode").asText());
        assertEquals("PENDING_PAYMENT", qr.get("orderStatus").asText());
        assertEquals(TOTAL, qr.get("amount").asLong());
        assertEquals("MBBank", qr.get("bank").asText());
        assertEquals(ACCOUNT, qr.get("accountNumber").asText());
        assertEquals("FOOD EXPRESS", qr.get("accountName").asText());
        assertEquals(code, qr.get("content").asText());
        assertEquals("https://vietqr.app/img?acc=0123456789&bank=MBBank&amount=60000&des=" + code + "&template=compact",
                qr.get("qrUrl").asText());
        long remaining = qr.get("remainingSeconds").asLong();
        assertTrue(remaining > 800 && remaining <= 900, "con " + remaining + " giay");
        assertTrue(qr.get("heldAmount").isNull());

        // Chua co tien: quan chua thay don, chua moi tai xe
        verify(assignmentService, never()).createOffer(anyLong());
        assertFalse(merchantSeesOrder(orderId));
    }

    // ----- Webhook -----

    @Test
    void rightAmountPlacesOrderExactlyOnce() throws Exception {
        JsonNode order = placeOrder(login("0911000001"), "VIETQR");
        long orderId = order.get("id").asLong();
        // Ngan hang hay chen them chu va so quanh noi dung khach go
        Map<String, Object> transfer = transfer(TOTAL,
                "MBVCB.3278907687.051077." + order.get("code").asText() + ".Nguyễn Văn A chuyển tiền");

        callWebhook(transfer).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));

        assertEquals("PLACED", orderStatus(orderId));
        Map<String, Object> payment = paymentOf(orderId);
        assertEquals("SUCCESS", payment.get("status"));
        String payload = String.valueOf(payment.get("gateway_payload"));
        assertTrue(payload.contains(String.valueOf(transfer.get("id"))), payload);
        assertFalse(payload.contains("19077000"), "Khong luu so du tai khoan ngan hang: " + payload);
        assertEquals("Đã thanh toán VietQR", jdbc.queryForObject("""
                SELECT note FROM order_status_history WHERE order_id = :id AND status = 'PLACED'
                """, Map.of("id", orderId), String.class));
        verify(assignmentService).createOffer(orderId);
        assertTrue(merchantSeesOrder(orderId));

        // SePay gui lai cung giao dich: van bao thanh cong nhung khong xu ly lan 2
        clearInvocations(assignmentService);
        callWebhook(transfer).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        verify(assignmentService, never()).createOffer(anyLong());
        assertEquals(List.of(), transfersToReturn(order));
    }

    @Test
    void sameWebhookArrivingFourTimesAtOnceCountsOnce() throws Exception {
        JsonNode order = placeOrder(login("0911000001"), "VIETQR");
        Map<String, Object> transfer = transfer(TOTAL, order.get("code").asText());

        assertEquals(List.of(200, 200, 200, 200), sendAtOnce(List.of(transfer, transfer, transfer, transfer)));

        assertEquals("PLACED", orderStatus(order.get("id").asLong()));
        verify(assignmentService).createOffer(order.get("id").asLong());
        assertEquals(List.of(), transfersToReturn(order));
    }

    @Test
    void twoTransfersForOneOrderAtOncePlaceItOnceAndKeepTheOtherForAdmin() throws Exception {
        JsonNode order = placeOrder(login("0911000001"), "VIETQR");
        String code = order.get("code").asText();

        assertEquals(List.of(200, 200), sendAtOnce(List.of(transfer(TOTAL, code), transfer(TOTAL, code))));

        assertEquals("PLACED", orderStatus(order.get("id").asLong()));
        verify(assignmentService).createOffer(order.get("id").asLong());
        assertEquals(1, transfersToReturn(order).size());
    }

    @Test
    void webhookWithoutValidSignatureIsRejected() throws Exception {
        JsonNode order = placeOrder(login("0911000001"), "VIETQR");
        byte[] body = json(transfer(TOTAL, order.get("code").asText()));
        String now = String.valueOf(Instant.now().getEpochSecond());

        sendWebhook(body, now, sign("khoa_khac", now, body)).andExpect(status().isUnauthorized());
        sendWebhook(body, now, null).andExpect(status().isUnauthorized());
        sendWebhook(body, null, sign(SECRET, now, body)).andExpect(status().isUnauthorized());
        // Chu ky dung cua mot noi dung khac
        byte[] other = json(transfer(1000, "noi dung khac"));
        sendWebhook(body, now, sign(SECRET, now, other)).andExpect(status().isUnauthorized());

        assertEquals("PENDING_PAYMENT", orderStatus(order.get("id").asLong()));
        assertEquals(0, recordedTransfers(order));
    }

    @Test
    void outgoingMoneyOtherAccountsAndTestSendsAreIgnored() throws Exception {
        JsonNode order = placeOrder(login("0911000001"), "VIETQR");
        String code = order.get("code").asText();
        Map<String, Object> outgoing = transfer(TOTAL, code);
        outgoing.put("transferType", "out");
        Map<String, Object> otherAccount = transfer(TOTAL, code);
        otherAccount.put("accountNumber", "9999999999");
        // Nut "Gui thu" trong trang quan tri SePay gui id = 0
        Map<String, Object> testSend = transfer(TOTAL, code);
        testSend.put("id", 0);

        for (Map<String, Object> ignored : List.of(outgoing, otherAccount, testSend)) {
            callWebhook(ignored).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        }

        assertEquals("PENDING_PAYMENT", orderStatus(order.get("id").asLong()));
        assertEquals(0, recordedTransfers(order));
    }

    @Test
    void moneyIntoVirtualAccountPlacesOrder() throws Exception {
        JsonNode order = placeOrder(login("0911000001"), "VIETQR");
        // Tai khoan ao: SePay gui tai khoan chinh o accountNumber, so khach chuyen vao nam o subAccount
        Map<String, Object> transfer = transfer(TOTAL, order.get("code").asText());
        transfer.put("accountNumber", "9999999999");
        transfer.put("subAccount", ACCOUNT);

        callWebhook(transfer).andExpect(status().isOk());

        assertEquals("PLACED", orderStatus(order.get("id").asLong()));
    }

    // ----- Tien khong khop don -----

    @Test
    void wrongAmountKeepsOrderWaitingAndGoesToAdmin() throws Exception {
        String customer = login("0911000001");
        JsonNode order = placeOrder(customer, "VIETQR");
        long orderId = order.get("id").asLong();
        String code = order.get("code").asText();

        callWebhook(transfer(50_000, code)).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));

        assertEquals("PENDING_PAYMENT", orderStatus(orderId));
        assertEquals("PENDING", paymentOf(orderId).get("status"));
        assertEquals(50_000, qrInfo(customer, orderId).get("heldAmount").asLong());
        JsonNode held = onlyTransferToReturn(order);
        assertEquals(50_000, held.get("amount").asLong());
        assertEquals("0911000001", held.get("customerPhone").asText());
        assertEquals("2026-12-27T14:02:37", held.get("transferredAt").asText());
        assertTrue(held.get("reason").asText().contains("60.000đ"), held.get("reason").asText());
        assertTrue(held.get("reason").asText().contains("50.000đ"), held.get("reason").asText());

        // Khach chuyen lai dung so tien: don duoc xac nhan, khoan sai van cho admin tra lai
        callWebhook(transfer(TOTAL, code)).andExpect(status().isOk());
        assertEquals("PLACED", orderStatus(orderId));
        assertEquals(50_000, onlyTransferToReturn(order).get("amount").asLong());
    }

    @Test
    void unpaidOrderExpiresAndLateMoneyGoesToAdmin() throws Exception {
        String customer = login("0911000001");
        JsonNode late = placeOrder(customer, "VIETQR");
        JsonNode fresh = placeOrder(customer, "VIETQR");
        long lateId = late.get("id").asLong();
        jdbc.update("UPDATE payments SET created_at = created_at - INTERVAL 17 MINUTE WHERE order_id = :id",
                Map.of("id", lateId));
        assertEquals(0, qrInfo(customer, lateId).get("remainingSeconds").asLong());

        assertEquals(1, vietQrService.expireUnpaidOrders());

        assertEquals("CANCELLED", orderStatus(lateId));
        assertEquals("PENDING_PAYMENT", orderStatus(fresh.get("id").asLong()));
        JsonNode qr = qrInfo(customer, lateId);
        assertEquals("CANCELLED", qr.get("orderStatus").asText());
        assertTrue(qr.get("cancelReason").asText().startsWith("Quá hạn thanh toán"), qr.get("cancelReason").asText());

        // Tien vao sau khi don da huy: khong mo lai don
        callWebhook(transfer(TOTAL, late.get("code").asText())).andExpect(status().isOk());
        assertEquals("CANCELLED", orderStatus(lateId));
        verify(assignmentService, never()).createOffer(anyLong());
        assertEquals(TOTAL, qrInfo(customer, lateId).get("heldAmount").asLong());
        assertTrue(onlyTransferToReturn(late).get("reason").asText().contains("đã hủy"));
    }

    @Test
    void secondTransferForPaidOrderGoesToAdmin() throws Exception {
        JsonNode order = placeOrder(login("0911000001"), "VIETQR");
        String code = order.get("code").asText();
        callWebhook(transfer(TOTAL, code)).andExpect(status().isOk());

        callWebhook(transfer(TOTAL, code)).andExpect(status().isOk());

        assertEquals("PLACED", orderStatus(order.get("id").asLong()));
        assertTrue(onlyTransferToReturn(order).get("reason").asText().contains("đã được trả"));
    }

    @Test
    void moneyWithoutKnownOrderCodeGoesToAdmin() throws Exception {
        for (String content : List.of("chuyen tien an trua", "FD000000000000")) {
            callWebhook(transfer(35_000, content)).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));

            JsonNode held = transfersToReturn().stream()
                    .filter(t -> content.equals(t.get("content").asText())).findFirst().orElseThrow();
            assertTrue(held.get("orderCode").isNull());
            assertTrue(held.get("customerPhone").isNull());
            assertTrue(held.get("reason").asText().contains("mã đơn"), held.get("reason").asText());
        }
    }

    // ----- Tra lai tien -----

    @Test
    void cancelledPaidOrderIsReturnedByAdminNotByAGateway() throws Exception {
        String customer = login("0911000001");
        JsonNode order = placeOrder(customer, "VIETQR");
        long orderId = order.get("id").asLong();
        callWebhook(transfer(TOTAL, order.get("code").asText())).andExpect(status().isOk());

        mockMvc.perform(post("/api/orders/{id}/cancel", orderId).header("Authorization", customer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Đặt nhầm\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("REFUNDING"));

        // Khong gui sang VNPay, MoMo, va khong chiem luot trong hang cho cua hai cong nay
        refundService.sendPendingRefunds();
        verify(vnPayClient, never()).refund(any());
        verify(momoClient, never()).refund(any());
        assertTrue(refundRepository.findPending(50).stream().noneMatch(r -> "VIETQR".equals(r.method())));

        JsonNode held = onlyTransferToReturn(order);
        assertEquals(TOTAL, held.get("amount").asLong());
        assertTrue(held.get("reason").asText().contains("Đặt nhầm"), held.get("reason").asText());

        markReturned(held.get("id").asLong()).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/orders/{id}", orderId).header("Authorization", customer))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.paymentStatus").value("REFUNDED"));
        assertEquals(List.of(), transfersToReturn(order));
        markReturned(held.get("id").asLong()).andExpect(status().isConflict());
    }

    @Test
    void returningMismatchedMoneyLeavesTheOrderAlone() throws Exception {
        String customer = login("0911000001");
        JsonNode order = placeOrder(customer, "VIETQR");
        long orderId = order.get("id").asLong();
        callWebhook(transfer(50_000, order.get("code").asText())).andExpect(status().isOk());
        long transferId = onlyTransferToReturn(order).get("id").asLong();

        markReturned(transferId).andExpect(status().isNoContent());

        assertEquals("PENDING_PAYMENT", orderStatus(orderId));
        assertEquals("PENDING", paymentOf(orderId).get("status"));
        assertTrue(qrInfo(customer, orderId).get("heldAmount").isNull());
        assertEquals(List.of(), transfersToReturn(order));
        // Ghi lai ai da tra tien
        assertEquals("0900000001", jdbc.queryForObject("""
                SELECT u.phone FROM vietqr_transfers t JOIN users u ON u.id = t.returned_by
                WHERE t.id = :id AND t.returned_at IS NOT NULL
                """, Map.of("id", transferId), String.class));
        markReturned(transferId).andExpect(status().isConflict());
        markReturned(999_999).andExpect(status().isNotFound());
    }

    @Test
    void paidOrderStillRunningCannotBeMarkedReturned() throws Exception {
        JsonNode order = placeOrder(login("0911000001"), "VIETQR");
        long orderId = order.get("id").asLong();
        callWebhook(transfer(TOTAL, order.get("code").asText())).andExpect(status().isOk());
        long transferId = jdbc.queryForObject("SELECT id FROM vietqr_transfers WHERE content = :code",
                Map.of("code", order.get("code").asText()), Long.class);

        markReturned(transferId).andExpect(status().isConflict());

        assertEquals("PLACED", orderStatus(orderId));
        assertEquals("SUCCESS", paymentOf(orderId).get("status"));
    }

    // ----- Phan quyen -----

    @Test
    void onlyTheCustomerSeesTheQrCodeAndOnlyAdminSeesTransfers() throws Exception {
        String customer = login("0911000001");
        long orderId = placeOrder(customer, "VIETQR").get("id").asLong();
        long codOrderId = placeOrder(customer, "COD").get("id").asLong();

        mockMvc.perform(get("/api/orders/{id}/vietqr", orderId).header("Authorization", login("0911000002")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/orders/{id}/vietqr", orderId)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/orders/{id}/vietqr", codOrderId).header("Authorization", customer))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/admin/vietqr/transfers").header("Authorization", customer))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/vietqr/transfers/1/returned").header("Authorization", login("0922000001")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminFiltersOrdersPaidByVietQr() throws Exception {
        long orderId = placeOrder(login("0911000001"), "VIETQR").get("id").asLong();

        mockMvc.perform(get("/api/admin/orders").param("paymentMethod", "VIETQR")
                        .header("Authorization", login("0900000001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", hasItem((int) orderId)));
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

    /** Gio chi con 1 phan Com suon nuong (45.000d) cua Chi nhanh Quan 1, dat bang cach thanh toan da chon. */
    private JsonNode placeOrder(String token, String paymentMethod) throws Exception {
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
        String response = mockMvc.perform(post("/api/orders").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"receiverName":"Khách Test","receiverPhone":"0911000001",
                                 "deliveryAddress":"10 Lê Lợi, Quận 1","deliveryLat":10.7756,"deliveryLng":106.7004,
                                 "paymentMethod":"%s"}
                                """.formatted(paymentMethod)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(response);
    }

    /** 1 lan tien vao, du cac truong nhu tai lieu webhook cua SePay. */
    private static Map<String, Object> transfer(long amount, String content) {
        Map<String, Object> body = new HashMap<>();
        body.put("id", SEPAY_ID.incrementAndGet());
        body.put("gateway", "MBBank");
        body.put("transactionDate", "2026-12-27 14:02:37");
        body.put("accountNumber", ACCOUNT);
        body.put("code", null);
        body.put("content", content);
        body.put("transferType", "in");
        body.put("transferAmount", amount);
        body.put("accumulated", 19_077_000);
        body.put("subAccount", null);
        body.put("referenceCode", "MBVCB.3278907687");
        body.put("description", "");
        return body;
    }

    private ResultActions callWebhook(Map<String, Object> body) throws Exception {
        byte[] raw = json(body);
        String now = String.valueOf(Instant.now().getEpochSecond());
        return sendWebhook(raw, now, sign(SECRET, now, raw));
    }

    private ResultActions sendWebhook(byte[] body, String timestamp, String signature) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/payments/vietqr/ipn")
                .contentType(MediaType.APPLICATION_JSON).content(body);
        if (timestamp != null) {
            request.header("X-SePay-Timestamp", timestamp);
        }
        if (signature != null) {
            request.header("X-SePay-Signature", signature);
        }
        return mockMvc.perform(request);
    }

    /** Gui dong thoi, tra ve ma HTTP cua tung yeu cau. */
    private List<Integer> sendAtOnce(List<Map<String, Object>> transfers) throws Exception {
        List<Callable<Integer>> calls = new ArrayList<>();
        for (Map<String, Object> transfer : transfers) {
            calls.add(() -> callWebhook(transfer).andReturn().getResponse().getStatus());
        }
        ExecutorService pool = Executors.newFixedThreadPool(calls.size());
        try {
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> call : pool.invokeAll(calls)) {
                statuses.add(call.get());
            }
            return statuses;
        } finally {
            pool.shutdownNow();
        }
    }

    /** Ky giong SePay: HMAC-SHA256 cua "{timestamp}.{body}", dang "sha256=<hex>". */
    private static String sign(String secret, String timestamp, byte[] body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(body));
    }

    private byte[] json(Map<String, Object> body) throws Exception {
        return objectMapper.writeValueAsBytes(body);
    }

    private JsonNode qrInfo(String token, long orderId) throws Exception {
        String response = mockMvc.perform(get("/api/orders/{id}/vietqr", orderId).header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(response);
    }

    private List<JsonNode> transfersToReturn() throws Exception {
        String response = mockMvc.perform(get("/api/admin/vietqr/transfers").param("size", "50")
                        .header("Authorization", login("0900000001")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<JsonNode> items = new ArrayList<>();
        objectMapper.readTree(response).get("items").forEach(items::add);
        return items;
    }

    private List<JsonNode> transfersToReturn(JsonNode order) throws Exception {
        return transfersToReturn().stream()
                .filter(t -> order.get("code").asText().equals(t.get("orderCode").asText())).toList();
    }

    private JsonNode onlyTransferToReturn(JsonNode order) throws Exception {
        List<JsonNode> found = transfersToReturn(order);
        assertEquals(1, found.size());
        return found.get(0);
    }

    private ResultActions markReturned(long transferId) throws Exception {
        return mockMvc.perform(post("/api/admin/vietqr/transfers/{id}/returned", transferId)
                .header("Authorization", login("0900000001")));
    }

    private int recordedTransfers(JsonNode order) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM vietqr_transfers WHERE content LIKE :content",
                Map.of("content", "%" + order.get("code").asText() + "%"), Integer.class);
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

    private String orderStatus(long orderId) {
        return jdbc.queryForObject("SELECT status FROM orders WHERE id = :id", Map.of("id", orderId), String.class);
    }

    private Map<String, Object> paymentOf(long orderId) {
        return jdbc.queryForMap("SELECT status, gateway_payload FROM payments WHERE order_id = :id",
                Map.of("id", orderId));
    }
}
