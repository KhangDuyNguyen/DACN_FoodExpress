package vn.hutech.foodexpress.driver.ui.order

enum class DriverOrderNoticeKind { VERIFY_SESSION, READ_FAILED, PENDING_WRITE, UNVERIFIED }
data class DriverOrderNotice(val kind: DriverOrderNoticeKind, val title: String, val message: String)

/** Never authorizes display of recipient data, a write, or a change of receiving-order status. */
fun DriverCurrentOrderUiState.presentation(): DriverOrderNotice? = when {
    sessionExpired -> DriverOrderNotice(DriverOrderNoticeKind.VERIFY_SESSION, "Cần xác minh phiên đăng nhập",
        "Vui lòng xác minh lại phiên hoặc quyền truy cập trước khi tiếp tục.")
    readOutcome == DriverOrderReadOutcome.FAILED -> DriverOrderNotice(DriverOrderNoticeKind.READ_FAILED,
        "Chưa tải lại được đơn hàng", error ?: "Hãy thử cập nhật lại để kiểm tra dữ liệu từ máy chủ.")
    deliveryPending != null && readOutcome == DriverOrderReadOutcome.SUCCESS -> DriverOrderNotice(
        DriverOrderNoticeKind.PENDING_WRITE, "Đang xác minh thao tác",
        "Đã tải lại dữ liệu đơn hàng. Kết quả ${if (deliveryPending.target == "DELIVERED") "giao hàng" else "lấy món"} trước đó vẫn đang chờ xác minh.")
    deliveryPending != null -> DriverOrderNotice(DriverOrderNoticeKind.PENDING_WRITE, "Đang xác minh thao tác",
        "Chưa xác nhận được kết quả ${if (deliveryPending.target == "DELIVERED") "giao hàng" else "lấy món"}. Vui lòng kiểm tra lại trước khi thao tác tiếp.")
    verified -> null
    else -> DriverOrderNotice(DriverOrderNoticeKind.UNVERIFIED, "Chưa xác minh được đơn hàng",
        error ?: "Cần cập nhật trước khi xác nhận bạn có đơn hay không.")
}

fun DriverCurrentOrderUiState.hasReadWhileWritePending(): Boolean = !sessionExpired &&
    readOutcome == DriverOrderReadOutcome.SUCCESS && deliveryPending != null
