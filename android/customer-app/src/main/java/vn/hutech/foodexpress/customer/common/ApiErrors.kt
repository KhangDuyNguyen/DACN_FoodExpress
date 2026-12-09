package vn.hutech.foodexpress.customer.common

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import retrofit2.HttpException

const val NETWORK_ERROR_MESSAGE = "Không kết nối được máy chủ. Vui lòng kiểm tra mạng và thử lại."
const val SESSION_EXPIRED_MESSAGE = "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."

/** Body loi chung cua backend (common/ApiError.java): { status, message, fieldErrors }. */
data class ApiErrorBody(val message: String?, val fieldErrors: Map<String, String> = emptyMap())

/** Doc body loi; body khong phai JSON (vd trang loi cua proxy) thi tra message null. */
fun parseApiError(raw: String?): ApiErrorBody {
    if (raw.isNullOrBlank()) return ApiErrorBody(null)
    val json: JsonObject = try {
        JsonParser.parseString(raw).takeIf { it.isJsonObject }?.asJsonObject ?: return ApiErrorBody(null)
    } catch (_: Exception) {
        return ApiErrorBody(null)
    }
    val message = json.get("message")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }?.take(300)
    val fields = json.get("fieldErrors")?.takeIf { it.isJsonObject }?.asJsonObject?.entrySet()
        ?.mapNotNull { (key, value) ->
            value.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }?.let { key to it.take(300) }
        }?.toMap().orEmpty()
    return ApiErrorBody(message, fields)
}

/** HTTP status cua loi Retrofit, null neu khong phai loi HTTP (mat mang...). */
fun Throwable.httpStatus(): Int? = (this as? HttpException)?.code()

/** Thong bao tieng Viet cho nguoi dung tu loi goi API. */
fun Throwable.userMessage(fallback: String = "Có lỗi xảy ra, vui lòng thử lại."): String = when (this) {
    is HttpException -> when (code()) {
        401 -> SESSION_EXPIRED_MESSAGE
        else -> parseApiError(response()?.errorBody()?.string()).message ?: fallback
    }
    is IOException -> NETWORK_ERROR_MESSAGE
    else -> fallback
}

/** Dinh dang tien kieu Viet Nam: 105000 -> "105.000đ". */
fun formatVnd(amount: Number): String {
    val value = amount.toLong()
    val digits = kotlin.math.abs(value).toString().reversed().chunked(3).joinToString(".").reversed()
    return (if (value < 0) "-" else "") + digits + "đ"
}
