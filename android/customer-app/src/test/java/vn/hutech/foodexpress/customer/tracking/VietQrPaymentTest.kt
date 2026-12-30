package vn.hutech.foodexpress.customer.tracking

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class VietQrPaymentTest {
    private val code = "FD261230123456"
    private val url = "https://vietqr.app/img?acc=000111&bank=TEST&amount=99000&des=$code&template=compact"

    private fun qr(link: String = url, status: String = "PENDING_PAYMENT", ttl: Long = 60L) =
        VietQrPayment(17L, code, status, BigDecimal("99000"), "TEST", "000111",
            "THU NGHIEM", code, link, ttl, null)

    @Test fun matchesOnlySelectedOrderAndTotal() {
        assertTrue(qr().matches(17L, code, BigDecimal("99000.00")))
        assertFalse(qr().matches(18L, code, BigDecimal("99000")))
        assertFalse(qr().matches(17L, code.dropLast(1) + "7", BigDecimal("99000")))
        assertFalse(qr().matches(17L, code, BigDecimal("99001")))
    }

    @Test fun expiredAndNonPendingNeverExposeQr() {
        assertEquals(url, qr().safeImage())
        assertNull(qr(ttl = 0).safeImage())
        for (status in listOf("CANCELLED", "PLACED", "DELIVERED", "UNKNOWN")) {
            assertNull(qr(status = status).safeImage())
        }
    }

    @Test fun rejectsRedirectsAndMismatchedDetails() {
        for (link in listOf(
            url.replace("https:", "http:"), url.replace(".app", ".app.invalid"),
            url.replace("/img", "/redirect"), url.replace("000111", "000112"),
            url.replace("TEST", "OTHER"), url.replace("99000", "99001"),
            url.replace(code, "FD261230999999"), url + "&acc=000112",
        )) assertNull(qr(link).safeImage())
    }
}
