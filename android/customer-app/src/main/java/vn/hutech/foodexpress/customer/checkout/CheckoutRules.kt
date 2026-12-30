package vn.hutech.foodexpress.customer.checkout

/** Phuong thuc thanh toan backend nhan (CreateOrderRequest.paymentMethod). */
enum class PaymentMethod(val code: String, val label: String, val hint: String) {
    COD("COD", "Tiền mặt khi nhận hàng (COD)", "Trả tiền mặt cho tài xế"),
    VNPAY("VNPAY", "VNPay", "Mở trang thanh toán VNPay sau khi đặt"),
    VIETQR("VIETQR", "VietQR (thử nghiệm)", "Mở mã QR của đơn thử. Không chuyển tiền thật."),
    MOMO("MOMO", "Ví MoMo", "Mở trang thanh toán MoMo sau khi đặt"),
}

/** Dia chi duoc chon san: dia chi mac dinh, khong co thi dia chi dau tien. */
fun defaultAddress(addresses: List<Address>): Address? = addresses.firstOrNull { it.isDefault } ?: addresses.firstOrNull()

/** Ket qua ap ma giam gia tu bang gia server: ma da ap, hoac ly do khong ap duoc. */
data class VoucherResult(val appliedCode: String?, val error: String?)

fun voucherResult(requestedCode: String?, price: PriceBreakdown): VoucherResult = when {
    requestedCode.isNullOrBlank() -> VoucherResult(null, null)
    price.voucherCode != null -> VoucherResult(price.voucherCode, null)
    else -> VoucherResult(null, price.voucherMessage ?: "Không áp dụng được mã này")
}

/** Ma nguoi dung go: bo khoang trang, viet hoa (ma voucher o he thong la chu hoa). */
fun normalizeVoucher(input: String): String? = input.trim().uppercase().takeIf { it.isNotEmpty() }

fun buildOrderRequest(address: Address, note: String, voucherCode: String?, method: PaymentMethod) = CreateOrderRequest(
    receiverName = address.receiverName,
    receiverPhone = address.receiverPhone,
    deliveryAddress = address.addressLine,
    deliveryLat = address.lat,
    deliveryLng = address.lng,
    note = note.trim().ifBlank { null },
    voucherCode = voucherCode,
    paymentMethod = method.code,
)

private val PHONE = Regex("0\\d{9}")

/** Kiem tra form them dia chi (toa do lay tu GPS cua may). */
fun validateAddress(receiverName: String, receiverPhone: String, addressLine: String, hasLocation: Boolean): Map<String, String> =
    buildMap {
        if (receiverName.isBlank()) put("receiverName", "Vui lòng nhập tên người nhận")
        if (!PHONE.matches(receiverPhone.trim())) put("receiverPhone", "Số điện thoại phải gồm 10 chữ số, bắt đầu bằng 0")
        if (addressLine.isBlank()) put("addressLine", "Vui lòng nhập địa chỉ")
        if (!hasLocation) put("location", "Cần lấy vị trí hiện tại để tính phí giao hàng")
    }

/** "26–38 phút" (thoi gian giao du kien); null khi server khong gui. */
fun etaRangeText(price: PriceBreakdown): String? {
    val low = price.estimatedMinutesLow ?: return null
    val high = price.estimatedMinutesHigh ?: return null
    return "$low–$high phút"
}
