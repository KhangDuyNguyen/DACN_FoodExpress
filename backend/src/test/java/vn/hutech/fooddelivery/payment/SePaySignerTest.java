package vn.hutech.fooddelivery.payment;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Kiem tra chu ky webhook SePay (HMAC-SHA256). Gia tri mong doi tinh doc lap bang openssl:
 *   printf '%s' "$TIMESTAMP.$BODY" | openssl dgst -sha256 -hmac 'khoa_webhook_gia_cho_test'
 */
class SePaySignerTest {

    private static final String SECRET = "khoa_webhook_gia_cho_test";
    private static final String TIMESTAMP = "1766800000";
    private static final byte[] BODY =
            "{\"id\":92704,\"content\":\"FD261227123456 chuyển tiền\",\"transferAmount\":105000}"
                    .getBytes(StandardCharsets.UTF_8);
    private static final String SIGNATURE = "sha256=72b3caefd16213dd9e894087f69f4dbb830dd16ec330fad757c17103d6a5002e";

    @Test
    void acceptsSignatureOfExactlyThisBodyAndTimestamp() {
        assertTrue(SePaySigner.isValid(BODY, TIMESTAMP, SIGNATURE, SECRET));
    }

    @Test
    void rejectsAnyChange() {
        byte[] changed = BODY.clone();
        changed[6]++; // so tien, ma don... chi can lech 1 byte
        assertFalse(SePaySigner.isValid(changed, TIMESTAMP, SIGNATURE, SECRET));
        assertFalse(SePaySigner.isValid(BODY, "1766800001", SIGNATURE, SECRET));
        assertFalse(SePaySigner.isValid(BODY, TIMESTAMP, SIGNATURE, "khoa_khac"));
        assertFalse(SePaySigner.isValid(BODY, TIMESTAMP, SIGNATURE.replace("72b3", "72b4"), SECRET));
    }

    @Test
    void rejectsWhenAnythingIsMissing() {
        assertFalse(SePaySigner.isValid(BODY, null, SIGNATURE, SECRET));
        assertFalse(SePaySigner.isValid(BODY, TIMESTAMP, null, SECRET));
        // Chua dien SEPAY_WEBHOOK_SECRET: tu choi moi webhook
        assertFalse(SePaySigner.isValid(BODY, TIMESTAMP, SIGNATURE, ""));
        assertFalse(SePaySigner.isValid(BODY, TIMESTAMP, SIGNATURE, null));
    }
}
