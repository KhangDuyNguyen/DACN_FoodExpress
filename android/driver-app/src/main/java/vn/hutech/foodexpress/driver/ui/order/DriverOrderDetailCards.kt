package vn.hutech.foodexpress.driver.ui.order

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import java.math.BigDecimal
import java.net.URI
import vn.hutech.foodexpress.core.network.ApiConfig
import vn.hutech.foodexpress.driver.data.order.*
import vn.hutech.foodexpress.driver.ui.report.reportMoney
import vn.hutech.foodexpress.driver.R
import vn.hutech.foodexpress.driver.BuildConfig

internal fun menuIllustrationUrl(
    raw: String?,
    base: String = ApiConfig.baseUrl,
    debug: Boolean = BuildConfig.DEBUG,
    catalogPort: Int = BuildConfig.CATALOG_PORT,
): String? = runCatching {
    val value = raw?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("//") } ?: return null
    val api = URI(base)
    val path = URI(value)
    if (path.rawUserInfo != null || path.path?.split('/')?.contains("..") == true) return null
    // Local Spring Boot serves /api, but the Web dev server owns /catalog.
    // Only redirect local catalog paths, never uploads, CDN URLs or HTTPS releases.
    val port = when {
        catalogPort > 0 -> catalogPort
        api.port == 8080 && api.host in setOf("10.0.2.2", "127.0.0.1", "localhost") -> 5173
        else -> api.port
    }
    val origin = if (debug && api.scheme == "http" && value.startsWith("/catalog/")) {
        URI(api.scheme, null, api.host, port, "/", null, null)
    } else api
    val uri = if (value.startsWith("/")) origin.resolve(path) else path
    uri.takeIf {
        !it.host.isNullOrBlank() && it.rawUserInfo == null &&
            (it.scheme == "https" || debug && it.scheme == "http" && api.scheme == "http" && it.host == api.host)
    }?.toASCIIString()
}.getOrNull()

@Composable
internal fun PaymentDetails(payment: DriverOrderPaymentDto?, showAmount: Boolean = true) {
    val method = when (payment?.method) { "COD" -> "COD"; "MOMO" -> "MoMo"; "VNPAY" -> "VNPay"; "VIETQR" -> "VietQR"; else -> "Chưa xác định" }
    val status = when {
        payment?.method == "COD" && payment.status == null -> "Thanh toán khi nhận hàng"
        else -> when (payment?.status) {
            "SUCCESS" -> "Đã thanh toán"; "PENDING" -> "Chờ thanh toán"; "FAILED" -> "Thanh toán thất bại"
            "REFUNDING" -> "Đang hoàn tiền"; "REFUNDED" -> "Đã hoàn tiền"; "REFUND_FAILED" -> "Hoàn tiền thất bại"
            else -> "Chưa xác định"
        }
    }
    val confirmed = payment?.collectionStatus in setOf("COLLECT_CASH", "NO_COLLECTION") && showAmount
    val accent = when {
        !confirmed -> CardWarning
        payment?.collectionStatus == "NO_COLLECTION" -> CardGreen
        else -> CardRed
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    PaymentBadges(method, status, accent)
    payment?.refundStatus?.let { refund ->
        MoneyRow("Hoàn tiền", when (refund) {
            "PENDING" -> "Đang hoàn tiền"; "COMPLETED" -> "Đã hoàn tiền"; "REJECTED" -> "Hoàn tiền bị từ chối"
            else -> "Chưa xác định"
        })
    }
    MoneyRow("Tiền món", displayMoney(payment?.subtotal))
    MoneyRow("Phí giao hàng", displayMoney(payment?.deliveryFee))
    if (payment?.discountAmount?.signum() != 0) MoneyRow("Giảm giá", payment?.discountAmount?.takeIf(::validOrderMoney)?.let { "−${reportMoney(it)}" } ?: "—")
    MoneyRow("Tổng đơn", displayMoney(payment?.totalAmount), prominent = true)
    HorizontalDivider(color = CardLine)
    Column(Modifier.fillMaxWidth().background(accent.copy(alpha = .055f), RoundedCornerShape(10.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
    CollectionAmount(if (confirmed) displayMoney(payment?.amountToCollect) else "—", accent)
    Text(when {
        !showAmount -> "Đang xác minh thanh toán. Chưa sử dụng số tiền cũ để thu tiền."
        payment?.collectionStatus == "COLLECT_CASH" -> "Thu tiền từ khách khi giao hàng."
        payment?.collectionStatus == "NO_COLLECTION" -> "Không thu thêm tiền từ khách."
        else -> "Chưa xác định số tiền cần thu. Vui lòng kiểm tra lại."
    }, color = CardMuted, fontSize = 13.sp, lineHeight = 19.sp)
    }
    }
}

private val CardRed = Color(0xFFE7192D)
private val CardInk = Color(0xFF18202B)
private val CardMuted = Color(0xFF505968)
private val CardGreen = Color(0xFF087D32)
private val CardWarning = Color(0xFF8A5700)
private val CardLine = Color(0xFFEDEEF1)

private fun displayMoney(value: BigDecimal?) = value?.takeIf(::validOrderMoney)?.let(::reportMoney) ?: "—"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentBadges(method: String, status: String, accent: Color) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(method to CardInk, status to accent).forEach { (label, color) ->
            Text(label, color = color, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.background(color.copy(alpha = .065f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp))
        }
    }
}

@Composable
internal fun OrderDetailsHeader(title: String, icon: Int, hint: String? = null,
    onRefresh: (() -> Unit)? = null, refreshing: Boolean = false, refreshEnabled: Boolean = true) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val inlineHint = hint != null && maxWidth >= 280.dp && fontScale < 1.3f
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(painterResource(icon), null, Modifier.size(26.dp), tint = CardRed)
            Text(title, Modifier.weight(1f), color = CardInk, fontSize = 16.sp, lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold)
            if (inlineHint) Text(hint.orEmpty(), color = CardMuted, fontSize = 13.sp, lineHeight = 18.sp,
                modifier = Modifier.widthIn(max = 120.dp))
            if (onRefresh != null) IconButton(onClick = onRefresh, enabled = refreshEnabled && !refreshing,
                modifier = Modifier.size(48.dp)) {
                if (refreshing) CircularProgressIndicator(Modifier.size(22.dp)
                    .semantics { contentDescription = "Đang tải lại chi tiết" }, color = CardRed, strokeWidth = 2.dp)
                else Icon(painterResource(R.drawable.ic_order_refresh), stringResource(R.string.order_reload_details),
                    Modifier.size(24.dp), tint = if (refreshEnabled) CardRed else CardMuted)
            }
        }
        if (!inlineHint) hint?.let { Text(it, color = CardMuted, fontSize = 13.sp, lineHeight = 18.sp) }
    }
    }
}

@Composable
internal fun foodCountLabel(items: List<DriverOrderItemDto>?): String? = items?.takeIf {
    it.isNotEmpty() && it.all { item -> (item.quantity ?: 0) > 0 }
}?.let { stringResource(R.string.order_food_counts, it.size, it.sumOf { item -> item.quantity!!.toLong() }) }

@Composable
private fun MoneyRow(label: String, value: String, prominent: Boolean = false) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 280.dp || fontScale >= 1.3f || value.length > 13) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, color = CardMuted, fontSize = 14.sp, lineHeight = 20.sp)
                Text(value, Modifier.fillMaxWidth(), color = CardInk,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    fontSize = if (prominent) 16.sp else 14.sp, lineHeight = 22.sp,
                    fontWeight = if (prominent) FontWeight.SemiBold else FontWeight.Medium)
            }
        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Text(label, Modifier.weight(1f), color = if (prominent) CardInk else CardMuted,
                fontSize = 14.sp, lineHeight = 20.sp, fontWeight = if (prominent) FontWeight.SemiBold else FontWeight.Normal)
            Text(value, color = CardInk, fontSize = if (prominent) 16.sp else 14.sp, lineHeight = 22.sp,
                fontWeight = if (prominent) FontWeight.SemiBold else FontWeight.Medium)
        }
    }
}

@Composable
private fun CollectionAmount(value: String, accent: Color) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val label: @Composable () -> Unit = { Text("Cần thu từ khách", color = CardInk,
            fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium) }
        if (maxWidth < 240.dp || fontScale >= 1.3f || value.length > 12) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                label()
                Text(value, Modifier.fillMaxWidth(), color = accent, fontSize = 22.sp, lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            label()
            Text(value, color = accent, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun FoodDetails(items: List<DriverOrderItemDto>?, subtotal: BigDecimal?) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (items.isNullOrEmpty()) Text("Chưa có dữ liệu món ăn đã lưu cho đơn này.", color = CardMuted,
            fontSize = 14.sp, lineHeight = 20.sp)
        else items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = CardLine)
            val largeFont = LocalDensity.current.fontScale >= 1.3f
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SubcomposeAsyncImage(model = menuIllustrationUrl(item.imageUrl),
                        contentDescription = stringResource(R.string.order_food_image),
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop,
                        loading = { FoodImageFallback() }, error = { FoodImageFallback() })
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!largeFont) Text(item.name.orEmpty(), color = CardInk, fontSize = 15.sp,
                            lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (item.quantity != null && item.quantity > 0) stringResource(R.string.order_quantity, item.quantity) else "—", color = CardInk,
                            fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.background(Color(0xFFF3F4F6), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
                if (largeFont) Text(item.name.orEmpty(), color = CardInk, fontSize = 15.sp, lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold)
                item.options.orEmpty().forEach { option ->
                    Text("${option.name} (+${displayMoney(option.extraPrice)})", color = CardMuted, fontSize = 13.sp, lineHeight = 19.sp)
                }
                item.note?.takeIf { it.isNotBlank() }?.let { Text("Ghi chú: $it", color = CardMuted, fontSize = 13.sp, lineHeight = 19.sp) }
                FoodPrices(displayMoney(item.unitPrice), displayMoney(item.lineTotal))
            }
        }
        HorizontalDivider(color = CardLine)
        MoneyRow("Tiền món theo đơn", displayMoney(subtotal), prominent = true)
    }
}

@Composable
private fun FoodPrices(unit: String, total: String) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 280.dp || fontScale >= 1.3f || maxOf(unit.length, total.length) > 13) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MoneyRow("Đơn giá", unit)
                MoneyRow("Thành tiền", total, prominent = true)
            }
        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Đơn giá", color = CardMuted, fontSize = 13.sp, lineHeight = 18.sp)
                Text(unit, color = CardInk, fontSize = 14.sp, lineHeight = 20.sp)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Thành tiền", color = CardMuted, fontSize = 13.sp, lineHeight = 18.sp)
                Text(total, color = CardInk, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
    }
}

@Composable
private fun FoodImageFallback() {
    val label = stringResource(R.string.order_food_image_fallback)
    Box(Modifier.fillMaxSize().background(Color(0xFFFFF3F4)).semantics { contentDescription = label },
        contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.ic_order_food), null, Modifier.size(28.dp), tint = Color(0xFFAD6972))
    }
}
