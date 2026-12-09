package vn.hutech.foodexpress.customer.common

import java.io.IOException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class ApiErrorsTest {
    @Test
    fun readsMessageAndFieldErrorsFromBackendBody() {
        val body = parseApiError("""{"status":400,"message":"Dữ liệu không hợp lệ","fieldErrors":{"phone":"Sai số"}}""")
        assertEquals("Dữ liệu không hợp lệ", body.message)
        assertEquals(mapOf("phone" to "Sai số"), body.fieldErrors)
    }

    @Test
    fun nonJsonOrEmptyBodiesHaveNoMessage() {
        assertNull(parseApiError(null).message)
        assertNull(parseApiError("<html>502</html>").message)
        assertNull(parseApiError("[1,2]").message)
    }

    @Test
    fun userMessageExplainsNetworkSessionAndServerErrors() {
        assertEquals(NETWORK_ERROR_MESSAGE, IOException("timeout").userMessage())
        assertEquals(SESSION_EXPIRED_MESSAGE, httpError(401, "{}").userMessage())
        assertEquals("Quán đang đóng cửa", httpError(409, """{"message":"Quán đang đóng cửa"}""").userMessage())
        assertEquals("Thử lại", httpError(500, "oops").userMessage("Thử lại"))
        assertEquals(409, httpError(409, "{}").httpStatus())
        assertNull(IOException().httpStatus())
    }

    @Test
    fun formatsVietnameseCurrency() {
        assertEquals("0đ", formatVnd(0))
        assertEquals("15.000đ", formatVnd(15000))
        assertEquals("1.250.000đ", formatVnd(1_250_000L))
        assertEquals("105.000đ", formatVnd(105000.0))
    }

    private fun httpError(code: Int, body: String) =
        HttpException(Response.error<Any>(code, body.toResponseBody("application/json".toMediaType())))
}
