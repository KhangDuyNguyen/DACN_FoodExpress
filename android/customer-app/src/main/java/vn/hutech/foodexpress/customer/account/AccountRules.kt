package vn.hutech.foodexpress.customer.account

/** Kiem tra form doi mat khau (mat khau moi 8-72 ky tu nhu luc dang ky). */
fun validatePasswordChange(current: String, newPassword: String, confirm: String): Map<String, String> = buildMap {
    if (current.isEmpty()) put("currentPassword", "Vui lòng nhập mật khẩu hiện tại")
    if (newPassword.length !in 8..72) put("newPassword", "Mật khẩu mới phải từ 8 đến 72 ký tự")
    else if (newPassword == current) put("newPassword", "Mật khẩu mới phải khác mật khẩu hiện tại")
    if (confirm != newPassword) put("confirmPassword", "Mật khẩu nhập lại không khớp")
}

/** O can bao loi cho thong bao cua backend khi doi mat khau ("Mat khau hien tai khong dung"...). */
fun passwordErrorField(message: String): String? = when {
    message.startsWith("Mật khẩu hiện tại", ignoreCase = true) -> "currentPassword"
    message.startsWith("Mật khẩu mới", ignoreCase = true) -> "newPassword"
    else -> null
}

/** Kiem tra form gui yeu cau ho tro. */
fun validateTicket(subject: String, description: String): Map<String, String> = buildMap {
    if (subject.isBlank()) put("subject", "Vui lòng nhập tiêu đề")
    else if (subject.trim().length > 200) put("subject", "Tiêu đề tối đa 200 ký tự")
    if (description.length > 2000) put("description", "Nội dung tối đa 2000 ký tự")
}

/** Nhan va mau (chu, nen) cho trang thai phieu ho tro, giong trang web. */
fun ticketStatus(status: String): Triple<String, Long, Long> = when (status) {
    "OPEN" -> Triple("Mới tạo", 0xFF1565C0, 0xFFE3F2FD)
    "IN_PROGRESS" -> Triple("Đang xử lý", 0xFFE65100, 0xFFFFF3E0)
    "RESOLVED" -> Triple("Đã giải quyết", 0xFF2E7D32, 0xFFE8F5E9)
    "CLOSED" -> Triple("Đã đóng", 0xFF616161, 0xFFF0F0F0)
    else -> Triple(status, 0xFF616161, 0xFFF0F0F0)
}

/** "2026-12-09T07:44:59" -> "07:44 09/12/2026" (bo qua mui gio va phan giay le). */
fun shortDateTime(iso: String?): String {
    if (iso.isNullOrBlank() || iso.length < 16) return ""
    val date = iso.substring(0, 10).split("-")
    if (date.size != 3) return ""
    return "${iso.substring(11, 16)} ${date[2]}/${date[1]}/${date[0]}"
}
