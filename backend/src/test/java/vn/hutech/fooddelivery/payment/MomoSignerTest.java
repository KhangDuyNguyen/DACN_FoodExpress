package vn.hutech.fooddelivery.payment;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Ky va kiem tra chu ky MoMo (HMAC-SHA256). Chi la tinh toan, khong can Spring hay database.
 * Gia tri mong doi tinh doc lap bang openssl, vi du:
 *   printf '%s' 'chuoi_ky' | openssl dgst -sha256 -hmac 'SECRETTEST'
 */
class MomoSignerTest {

    private static final String ACCESS_KEY = "AKTEST";
    private static final String SECRET = "SECRETTEST";

    @Test
    void hmacSha256MatchesRfc4231TestVector() {
        // RFC 4231, test case 2
        assertEquals("5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843",
                MomoSigner.hmacSha256("Jefe", "what do ya want for nothing?"));
    }

    @Test
    void createDataFollowsTheDocumentedFieldOrder() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("partnerCode", "MOMOTEST");               // thu tu dua vao khong quan trong
        body.put("requestId", "req1");
        body.put("amount", 60000L);                        // MoMo nhan so (Long), chuoi ky ghi "60000"
        body.put("orderId", "FD261127000001");
        body.put("orderInfo", "Thanh toan don hang FD261127000001");
        body.put("redirectUrl", "http://localhost:5173/payment/momo-return");
        body.put("ipnUrl", "http://localhost:8080/api/payments/momo/ipn");
        body.put("requestType", "captureWallet");
        body.put("extraData", "");
        body.put("lang", "vi");                            // khong nam trong chuoi ky

        String data = MomoSigner.data(ACCESS_KEY, body, MomoSigner.CREATE_FIELDS);
        assertEquals("accessKey=AKTEST&amount=60000&extraData=&ipnUrl=http://localhost:8080/api/payments/momo/ipn"
                + "&orderId=FD261127000001&orderInfo=Thanh toan don hang FD261127000001&partnerCode=MOMOTEST"
                + "&redirectUrl=http://localhost:5173/payment/momo-return&requestId=req1&requestType=captureWallet",
                data);
        assertEquals("d10d646eba8d6edfc2d2b77dabf7c13a08f474cc4502cf53c400100cbf9538ee",
                MomoSigner.hmacSha256(SECRET, data));
    }

    @Test
    void validResultSignatureIsAcceptedAndAnyChangeIsRejected() {
        // Giong IPN MoMo gui (JSON): amount, transId, responseTime, resultCode la so
        Map<String, Object> ipn = new HashMap<>();
        ipn.put("partnerCode", "MOMOTEST");
        ipn.put("orderId", "FD261127000001");
        ipn.put("requestId", "req1");
        ipn.put("amount", 60000);
        ipn.put("orderInfo", "Thanh toan don hang FD261127000001");
        ipn.put("orderType", "momo_wallet");
        ipn.put("transId", 4088878653L);
        ipn.put("resultCode", 0);
        ipn.put("message", "Successful.");
        ipn.put("payType", "qr");
        ipn.put("responseTime", 1721720663942L);
        ipn.put("extraData", "");
        ipn.put("signature", "2b5441f533dd902c77423a6e3f3d6ecdb6f5ebd0eae249f04091a9292b612780");
        assertTrue(MomoSigner.isValidResult(ipn, ACCESS_KEY, SECRET));

        // Trang quay ve: cung cac truong nhung la chuoi tren URL
        Map<String, Object> redirect = new HashMap<>();
        ipn.forEach((key, value) -> redirect.put(key, String.valueOf(value)));
        assertTrue(MomoSigner.isValidResult(redirect, ACCESS_KEY, SECRET));

        Map<String, Object> tampered = new HashMap<>(ipn);
        tampered.put("amount", 1000);                      // sua so tien
        assertFalse(MomoSigner.isValidResult(tampered, ACCESS_KEY, SECRET));
        assertFalse(MomoSigner.isValidResult(ipn, ACCESS_KEY, "KHOA_KHAC"));
        assertFalse(MomoSigner.isValidResult(ipn, ACCESS_KEY, ""));   // chua cau hinh khoa

        Map<String, Object> noSignature = new HashMap<>(ipn);
        noSignature.remove("signature");
        assertFalse(MomoSigner.isValidResult(noSignature, ACCESS_KEY, SECRET));
    }
}
