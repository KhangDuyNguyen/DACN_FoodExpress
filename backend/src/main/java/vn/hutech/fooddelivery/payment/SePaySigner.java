package vn.hutech.fooddelivery.payment;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

/**
 * Kiem tra chu ky webhook SePay: HMAC-SHA256 cua "{X-SePay-Timestamp}.{than yeu cau}", gui o header
 * X-SePay-Signature dang "sha256=<hex>". Phai ky tren dung cac byte nhan duoc: doc JSON roi ghi lai la khac chuoi,
 * chu ky se sai. Chi la ham tinh toan nen unit test rieng duoc: SePaySignerTest.
 */
public final class SePaySigner {

    private SePaySigner() {
    }

    /** Khop nghia la webhook dung la cua SePay va khong bi sua. Chua cau hinh khoa thi luon la false. */
    public static boolean isValid(byte[] body, String timestamp, String signature, String secret) {
        if (secret == null || secret.isBlank() || timestamp == null) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            return VnPaySigner.sameHash("sha256=" + HexFormat.of().formatHex(mac.doFinal(body)), signature);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Khong tao duoc chu ky HMAC-SHA256", ex);
        }
    }
}
