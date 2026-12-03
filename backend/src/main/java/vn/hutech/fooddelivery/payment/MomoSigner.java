package vn.hutech.fooddelivery.payment;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Ky va kiem tra chu ky MoMo (API v2) bang HMAC-SHA256, theo tai lieu developers.momo.vn.
 * Chuoi ky co dang "accessKey=...&amount=...&..." gom dung cac truong ma tai lieu liet ke cho tung API,
 * xep theo ten a-z. accessKey lay tu cau hinh (khong gui di, khong nhan ve).
 * Chi la ham tinh toan nen unit test rieng duoc: MomoSignerTest.
 */
public final class MomoSigner {

    /** Tao giao dich (POST /create, requestType=captureWallet). */
    static final List<String> CREATE_FIELDS = List.of("accessKey", "amount", "extraData", "ipnUrl", "orderId",
            "orderInfo", "partnerCode", "redirectUrl", "requestId", "requestType");

    /** Ket qua thanh toan MoMo gui ve: IPN (POST JSON) va trang quay ve (tham so tren URL) dung chung. */
    static final List<String> RESULT_FIELDS = List.of("accessKey", "amount", "extraData", "message", "orderId",
            "orderInfo", "orderType", "partnerCode", "payType", "requestId", "responseTime", "resultCode", "transId");

    /** Hoi trang thai giao dich (POST /query). */
    static final List<String> QUERY_FIELDS = List.of("accessKey", "orderId", "partnerCode", "requestId");

    /** Hoan tien (POST /refund). */
    static final List<String> REFUND_FIELDS = List.of("accessKey", "amount", "description", "orderId",
            "partnerCode", "requestId", "transId");

    private MomoSigner() {
    }

    /** HMAC-SHA256 cua data voi khoa secret, tra ve chuoi hex chu thuong (64 ky tu). */
    public static String hmacSha256(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Khong tao duoc chu ky HMAC-SHA256", ex);
        }
    }

    /**
     * Chuoi ky: "ten=gia_tri" cua tung truong theo dung thu tu, noi bang "&".
     * So (vd amount 60000) ghi nhu chuoi "60000"; truong khong co thi de rong.
     */
    public static String data(String accessKey, Map<String, ?> values, List<String> fields) {
        return fields.stream()
                .map(field -> field + "=" + ("accessKey".equals(field) ? accessKey : text(values.get(field))))
                .collect(Collectors.joining("&"));
    }

    /**
     * Chu ky MoMo gui kem ket qua (truong signature) co khop chu ky minh tu tinh lai bang secretKey khong.
     * Khop nghia la du lieu dung la cua MoMo va khong bi sua tren duong di.
     */
    public static boolean isValidResult(Map<String, ?> values, String accessKey, String secretKey) {
        if (secretKey == null || secretKey.isEmpty()) {
            return false;
        }
        String expected = hmacSha256(secretKey, data(accessKey, values, RESULT_FIELDS));
        return VnPaySigner.sameHash(expected, text(values.get("signature")));
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
