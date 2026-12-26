package vn.hutech.foodexpress.driver.data.auth

import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class DriverAccessDenialTest {
    private fun denied(code: Int, vararg types: String): Boolean {
        val raw = okhttp3.Response.Builder()
            .protocol(Protocol.HTTP_1_1)
            .request(Request.Builder().url("https://example.invalid/api/users/me").build())
            .code(code)
            .message("Denied")
            .apply { types.forEach { addHeader("Content-Type", it) } }
            .build()
        return "".toResponseBody().use { Response.error<Unit>(it, raw).isHtmlAccessDenial() }
    }

    @Test fun html403IsNotEvidenceOfAccountRevocation() {
        assertTrue(denied(403, "text/html"))
        assertTrue(denied(403, "Text/HTML ; charset=UTF-8"))
    }

    @Test fun backendDenialOrAmbiguousResponseKeepsNormalHandling() {
        assertFalse(denied(403, "application/json; charset=UTF-8"))
        assertFalse(denied(403, "text/html-fake"))
        assertFalse(denied(403))
        assertFalse(denied(403, "application/json", "text/html"))
    }

    @Test fun unauthorizedIsStillSessionExpiryEvenWithHtml() {
        assertFalse(denied(401, "text/html"))
        assertFalse(denied(401, "application/json"))
        assertFalse(denied(503, "text/html"))
    }
}
