package vn.hutech.fooddelivery.payment;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Noi dung cac yeu cau gui MoMo (chi tao du lieu da ky, khong goi mang). */
class MomoClientTest {

    private static final String ACCESS_KEY = "AKTEST";
    private static final String SECRET = "SECRETTEST";
    private final MomoClient client = new MomoClient(new MomoProperties("MOMOTEST", ACCESS_KEY, SECRET,
            "https://test-payment.momo.vn/v2/gateway/api", "http://localhost:5173/payment/momo-return",
            "http://localhost:8080/api/payments/momo/ipn"));

    @Test
    void createRequestHasTheDocumentedFieldsAndAValidSignature() {
        Map<String, Object> body = client.createRequest("FD261127000001", new BigDecimal("60000"));

        assertEquals("MOMOTEST", body.get("partnerCode"));
        assertEquals("FD261127000001", body.get("orderId"));            // ma don lam orderId (duy nhat)
        assertEquals(60000L, body.get("amount"));                       // so tien kieu Long, don vi dong
        assertEquals("Thanh toan don hang FD261127000001", body.get("orderInfo"));
        assertEquals("http://localhost:5173/payment/momo-return", body.get("redirectUrl"));
        assertEquals("http://localhost:8080/api/payments/momo/ipn", body.get("ipnUrl"));
        assertEquals("captureWallet", body.get("requestType"));
        assertEquals("", body.get("extraData"));
        assertEquals("vi", body.get("lang"));
        assertFalse(String.valueOf(body.get("requestId")).isBlank());
        assertEquals(MomoSigner.hmacSha256(SECRET, MomoSigner.data(ACCESS_KEY, body, MomoSigner.CREATE_FIELDS)),
                body.get("signature"));
    }

    @Test
    void queryRequestIsSigned() {
        Map<String, Object> body = client.queryRequest("FD261127000001");

        assertEquals("MOMOTEST", body.get("partnerCode"));
        assertEquals("FD261127000001", body.get("orderId"));
        assertFalse(String.valueOf(body.get("requestId")).isBlank());
        assertEquals(MomoSigner.hmacSha256(SECRET, MomoSigner.data(ACCESS_KEY, body, MomoSigner.QUERY_FIELDS)),
                body.get("signature"));
    }

    @Test
    void refundRequestUsesANewOrderIdAndTheMomoTransactionId() {
        RefundRow refund = new RefundRow(7, 3, "MOMO", new BigDecimal("60000"), "FD261127000001",
                LocalDateTime.of(2026, 11, 27, 9, 30, 5), "4088878653");

        Map<String, Object> body = client.refundRequest(refund);

        assertEquals("MOMOTEST", body.get("partnerCode"));
        // orderId cua giao dich hoan phai khac ma don goc; requestId co dinh de gui lai van la 1 yeu cau
        assertEquals("RF7-FD261127000001", body.get("orderId"));
        assertEquals("RF7-FD261127000001", body.get("requestId"));
        assertEquals(60000L, body.get("amount"));
        assertEquals(4088878653L, body.get("transId"));                 // ma giao dich MoMo luc thanh toan
        assertEquals("Hoan tien don FD261127000001", body.get("description"));
        assertEquals(MomoSigner.hmacSha256(SECRET, MomoSigner.data(ACCESS_KEY, body, MomoSigner.REFUND_FIELDS)),
                body.get("signature"));
    }
}
