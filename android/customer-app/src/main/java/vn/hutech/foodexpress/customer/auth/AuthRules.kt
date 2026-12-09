package vn.hutech.foodexpress.customer.auth

import vn.hutech.foodexpress.customer.common.parseApiError

sealed interface AuthOutcome {
    data object Success : AuthOutcome
    data class Failed(val message: String, val fieldErrors: Map<String, String> = emptyMap()) : AuthOutcome
}

/** Ket qua dang nhap/dang ky sau khi doc phan hoi: token de luu khi thanh cong. */
data class AuthDecision(val outcome: AuthOutcome, val token: String? = null, val user: CustomerUser? = null)

private val PHONE = Regex("0\\d{9}")
private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

private val ROLE_NAMES = mapOf("MERCHANT" to "chủ quán", "DRIVER" to "tài xế", "ADMIN" to "quản trị viên")

fun CustomerUser.isActiveCustomer(): Boolean = id > 0 && role == "CUSTOMER" && status == "ACTIVE"

/** Kiem tra form dang nhap truoc khi goi API. Tra ve loi theo ten truong. */
fun validateLogin(identifier: String, password: String): Map<String, String> = buildMap {
    if (identifier.isBlank()) put("identifier", "Vui lòng nhập số điện thoại hoặc email")
    if (password.isEmpty()) put("password", "Vui lòng nhập mật khẩu")
}

/** Cung luat voi RegisterRequest o backend, de bao loi ngay tren form. */
fun validateRegister(
    fullName: String,
    phone: String,
    email: String,
    password: String,
    confirmPassword: String,
): Map<String, String> = buildMap {
    if (fullName.isBlank()) put("fullName", "Vui lòng nhập họ tên")
    else if (fullName.trim().length > 100) put("fullName", "Họ tên tối đa 100 ký tự")
    if (!PHONE.matches(phone.trim())) put("phone", "Số điện thoại phải gồm 10 chữ số, bắt đầu bằng 0")
    if (email.isNotBlank() && !EMAIL.matches(email.trim())) put("email", "Email không hợp lệ")
    if (password.length !in 8..72) put("password", "Mật khẩu phải từ 8 đến 72 ký tự")
    if (confirmPassword != password) put("confirmPassword", "Mật khẩu nhập lại không khớp")
}

/** Dien giai phan hoi POST /auth/login. App khach chi cho tai khoan CUSTOMER dang hoat dong. */
fun decideLogin(code: Int, body: CustomerAuthResponse?, errorBody: String?): AuthDecision {
    if (code == 200) {
        val token = body?.token?.takeIf { it.isNotBlank() }
        val user = body?.user
        return when {
            token == null || user == null || user.id <= 0 ->
                AuthDecision(AuthOutcome.Failed("Máy chủ trả về phản hồi không hợp lệ. Vui lòng thử lại."))
            user.role != "CUSTOMER" -> {
                val name = ROLE_NAMES[user.role] ?: "không phải khách hàng"
                AuthDecision(AuthOutcome.Failed("Đây là tài khoản $name. App này chỉ dành cho khách hàng, vui lòng dùng đúng app hoặc trang web."))
            }
            user.status != "ACTIVE" -> AuthDecision(AuthOutcome.Failed("Tài khoản không ở trạng thái hoạt động."))
            else -> AuthDecision(AuthOutcome.Success, token, user)
        }
    }
    val error = parseApiError(errorBody)
    val message = when (code) {
        400 -> error.message ?: "Vui lòng kiểm tra thông tin đăng nhập."
        401 -> "Sai số điện thoại/email hoặc mật khẩu."
        403 -> error.message ?: "Tài khoản đã bị khóa."
        else -> "Máy chủ tạm thời chưa xử lý được. Vui lòng thử lại sau."
    }
    return AuthDecision(AuthOutcome.Failed(message, error.fieldErrors))
}

/** Dien giai phan hoi POST /auth/register (201 kem token thi dang nhap luon). */
fun decideRegister(code: Int, body: CustomerAuthResponse?, errorBody: String?): AuthDecision {
    if (code == 201 || code == 200) {
        val token = body?.token?.takeIf { it.isNotBlank() }
        val user = body?.user
        return if (token != null && user != null && user.isActiveCustomer()) {
            AuthDecision(AuthOutcome.Success, token, user)
        } else {
            AuthDecision(AuthOutcome.Failed("Đã gửi đăng ký nhưng phản hồi không hợp lệ. Vui lòng thử đăng nhập."))
        }
    }
    val error = parseApiError(errorBody)
    val fields = error.fieldErrors.toMutableMap()
    val message = when (code) {
        400 -> "Vui lòng kiểm tra thông tin đăng ký."
        409 -> {
            val text = error.message ?: "Số điện thoại hoặc email đã được đăng ký."
            if (text.contains("điện thoại", ignoreCase = true)) fields["phone"] = text
            if (text.contains("email", ignoreCase = true)) fields["email"] = text
            text
        }
        else -> "Máy chủ tạm thời chưa xử lý được đăng ký. Vui lòng thử lại sau."
    }
    return AuthDecision(AuthOutcome.Failed(message, fields))
}
