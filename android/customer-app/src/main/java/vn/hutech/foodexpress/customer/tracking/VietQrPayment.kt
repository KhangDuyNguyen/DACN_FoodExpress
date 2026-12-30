package vn.hutech.foodexpress.customer.tracking

import java.math.BigDecimal
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal class VietQrPayment(
    val orderId: Long?,
    val orderCode: String?,
    val orderStatus: String?,
    val amount: BigDecimal?,
    val bank: String?,
    val accountNumber: String?,
    val accountName: String?,
    val content: String?,
    val qrUrl: String?,
    val remainingSeconds: Long?,
    val heldAmount: BigDecimal?,
) {
    fun matches(id: Long, code: String, total: BigDecimal): Boolean =
        id > 0 && id == orderId && code.matches(Regex("FD[0-9]{12}")) && code == orderCode &&
            total.signum() > 0 && amount?.compareTo(total) == 0

    // Only the URL issued for this exact pending payment may reach the public QR service.
    fun safeImage(): String? {
        if (orderStatus != "PENDING_PAYMENT" || (remainingSeconds ?: 0) <= 0 ||
            !content.equals(orderCode) || content.isNullOrBlank() || bank.isNullOrBlank() ||
            accountName.isNullOrBlank() || accountNumber.isNullOrBlank() || amount == null) return null
        val url = qrUrl?.toHttpUrlOrNull() ?: return null
        return qrUrl.takeIf {
            url.isHttps && url.host == "vietqr.app" && url.port == 443 && url.encodedPath == "/img" &&
                url.username.isEmpty() && url.password.isEmpty() && url.fragment == null &&
                url.querySize == 5 && url.queryParameter("template") == "compact" &&
                url.queryParameter("bank") == bank && url.queryParameter("acc") == accountNumber &&
                url.queryParameter("amount") == amount.toPlainString() && url.queryParameter("des") == content
        }
    }
}
