package vn.hutech.foodexpress.customer.tracking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import vn.hutech.foodexpress.customer.orders.eta.EtaView
import vn.hutech.foodexpress.customer.orders.eta.OrderEtaCard
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

internal object TrackingColors {
    val Background = Color(0xFFF8F9FA)
    val Ink = Color(0xFF21252A)
    val Secondary = Color(0xFF57616D)
    val Border = Color(0xFFDFE3E7)
    val Accent = Color(0xFF16A34A)
    val OrangeText = Color(0xFF15803D)
    val OrangeSurface = Color(0xFFF0FDF4)
    val Blue = Color(0xFF135EB5)
    val BlueSurface = Color(0xFFE3F1FD)
    val Green = Color(0xFF106348)
    val GreenSurface = Color(0xFFE7F5ED)
    val Gold = Color(0xFF754800)
    val GoldSurface = Color(0xFFFFF1D9)
    val Muted = Color(0xFFEFF2F3)
}

@Composable
internal fun OrderTrackingRoute(
    orderId: Long,
    accessTokens: StateFlow<String?>,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    details: TrackingOrderDetails? = null,
    route: TrackingRouteUpdate? = null,
    mapStatus: TrackingMapStatus = TrackingMapStatus.Unavailable,
    onRetryMap: (() -> Unit)? = null,
    mapContent: (@Composable (TrackingMapLayers) -> Unit)? = null,
    eta: EtaView? = null,
    routeFailed: Boolean = false,
    viewModel: OrderTrackingViewModel = hiltViewModel(),
) {
    val update by viewModel.state.collectAsStateWithLifecycle()
    // Theo dõi đổi phiên cả khi vòng đời tạm dừng. Kênh GPS vẫn dừng theo LifecycleStartEffect.
    val currentToken by accessTokens.collectAsState()
    var retry by remember(orderId, accessTokens) { mutableIntStateOf(0) }
    LifecycleStartEffect(orderId, accessTokens, retry) {
        viewModel.start(orderId, accessTokens)
        onStopOrDispose { viewModel.stop() }
    }
    val visibleState = if (currentToken.isNullOrBlank()) {
        OrderTrackingState(orderId, problem = TrackingProblem.SessionExpired)
    } else {
        update?.forActiveSelection(orderId, currentToken, accessTokens)
            ?: OrderTrackingState(orderId, isLoading = true)
    }
    OrderTrackingScreen(
        state = visibleState,
        onBack = onBack,
        onSignIn = onSignIn,
        details = details,
        route = route,
        routeFailed = routeFailed,
        mapStatus = mapStatus,
        onRetryMap = onRetryMap,
        onRetryOrder = { retry++ },
        pendingPayment = { code, amount ->
            val token = currentToken
            if (!token.isNullOrBlank()) {
                VietQrCard(orderId, code, amount, token, onRefresh = { retry++ })
            }
        },
        mapContent = mapContent,
        eta = eta,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OrderTrackingScreen(
    state: OrderTrackingState,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    details: TrackingOrderDetails? = null,
    route: TrackingRouteUpdate? = null,
    mapStatus: TrackingMapStatus = TrackingMapStatus.Unavailable,
    onRetryMap: (() -> Unit)? = null,
    onRetryOrder: (() -> Unit)? = null,
    mapContent: (@Composable (TrackingMapLayers) -> Unit)? = null,
    eta: EtaView? = null,
    routeFailed: Boolean = false,
    pendingPayment: (@Composable (String, BigDecimal) -> Unit)? = null,
) {
    Scaffold(
        containerColor = TrackingColors.Background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            "Theo dõi đơn hàng",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TrackingColors.Ink,
                            modifier = Modifier.semantics { heading() },
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            TrackingIconTile(Icons.AutoMirrored.Filled.ArrowBack, description = "Quay lại")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
                )
                HorizontalDivider(color = TrackingColors.Border)
            }
        },
    ) { insets ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(insets)) {
            val mapHeight = (maxHeight * 0.58f).coerceIn(280.dp, 560.dp)
            val messageHeight = (maxHeight - 28.dp).coerceAtLeast(260.dp)
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (val content = state.toContent(details, route)) {
                    OrderTrackingContent.Loading -> {
                        OrderHeader(null)
                        TrackingMapPlaceholder(
                            height = mapHeight,
                            title = "Đang tải thông tin đơn…",
                            isLoading = true,
                        )
                        OrderDetailsCard(null, isLoading = true)
                    }
                    OrderTrackingContent.SessionExpired -> PrivateOrderMessage(
                        height = messageHeight,
                        title = "Phiên đăng nhập đã hết",
                        description = "Đăng nhập lại để tiếp tục theo dõi.",
                        action = "Đăng nhập lại",
                        onAction = onSignIn,
                    )
                    OrderTrackingContent.OrderDenied -> PrivateOrderMessage(
                        height = messageHeight,
                        title = "Không xem được đơn",
                        description = "Đơn không tồn tại hoặc không thuộc tài khoản.",
                        action = "Về danh sách đơn",
                        onAction = onBack,
                    )
                    OrderTrackingContent.LoadFailed -> PrivateOrderMessage(
                        height = messageHeight,
                        title = "Chưa tải được thông tin đơn",
                        description = "Kiểm tra kết nối rồi thử lại.",
                        action = "Thử lại",
                        onAction = onRetryOrder,
                        icon = Icons.Outlined.Description,
                    )
                    is OrderTrackingContent.Order -> {
                        OrderHeader(content)
                        if (content.status == "PENDING_PAYMENT") {
                            val info = content.details
                            val total = info?.totalAmount
                            when {
                                info?.paymentMethod == null || total == null -> {
                                    Text("Đang kiểm tra thông tin thanh toán…")
                                    if (onRetryOrder != null) TextButton(onClick = onRetryOrder) { Text("Tải lại") }
                                }
                                info.paymentMethod == "VIETQR" && vn.hutech.foodexpress.customer.BuildConfig.VIETQR_SANDBOX_ENABLED ->
                                    pendingPayment?.invoke(content.orderCode, total)
                                info.paymentMethod == "VIETQR" -> Text("Mở đơn trên trang Web Food Express để xem VietQR.")
                                else -> Text("Đang chờ xác nhận từ cổng thanh toán.")
                            }
                            OrderDetailsCard(info)
                            return@Column
                        }
                        if (eta != null && content.status != "CANCELLED" &&
                            (content.status == "DELIVERED") == (eta.tone == vn.hutech.foodexpress.customer.orders.eta.EtaTone.Done)
                        ) OrderEtaCard(eta)
                        val metrics = (route as? TrackingRouteUpdate.Ready)?.takeIf {
                            it.orderId == state.orderId && state.status == "DELIVERING" &&
                                !state.expiredFix && state.connection == TrackingConnection.Connected && it.distanceMeters != null && it.durationMs != null
                        }
                        if (metrics != null) Text(
                            "Tuyến đường còn lại (ước tính): %.2f km · %.1f phút".format(java.util.Locale.forLanguageTag("vi-VN"),
                                metrics.distanceMeters!! / 1000.0, metrics.durationMs!! / 60_000.0),
                            color = TrackingColors.Secondary,
                        )
                        if (content.status.endsTracking) {
                            Surface(color = Color.White, shape = RoundedCornerShape(16.dp)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                    Text("Đã kết thúc theo dõi", color = TrackingColors.Ink, fontWeight = FontWeight.Bold)
                                    Text("Không còn cập nhật vị trí trực tiếp.", color = TrackingColors.Secondary)
                                }
                            }
                        } else {
                            OrderTrackingMap(content, mapHeight, mapStatus, onRetryMap, mapContent)
                            if (routeFailed && content.status == "DELIVERING" && content.mapLayers.driverPoint != null) {
                                Text("Chưa có tuyến đường. Vị trí tài xế được cập nhật riêng.",
                                    color = TrackingColors.Secondary)
                            }
                        }
                        OrderDetailsCard(content.details)
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderHeader(order: OrderTrackingContent.Order?) {
    val shape = RoundedCornerShape(16.dp)
    Surface(shape = shape, color = Color.White, border = BorderStroke(1.dp, Color(0xFFBBF7D0))) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(Color(0xFFF0FDF4), Color.White)))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (order == null) {
                    SkeletonBar(78, 8)
                    SkeletonBar(112, 11)
                } else {
                    OrderCaption("Mã đơn hàng")
                    Text(
                        "#${order.orderCode.removePrefix("#")}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TrackingColors.Ink,
                    )
                }
            }
            if (order?.status != null) OrderStatusPill(order.status)
        }
    }
}

@Composable
private fun OrderStatusPill(status: String) {
    val label = when (status) {
        "PENDING_PAYMENT" -> "Chờ thanh toán"
        "PLACED" -> "Chờ xác nhận"
        "PREPARING" -> "Đang chuẩn bị"
        "READY_FOR_PICKUP" -> "Chờ lấy món"
        "DELIVERING" -> "Đang giao"
        "DELIVERED" -> "Đã giao"
        "CANCELLED" -> "Đã hủy"
        else -> "Đang xử lý"
    }
    val (ink, fill) = when (status) {
        "DELIVERING" -> TrackingColors.Blue to TrackingColors.BlueSurface
        "DELIVERED" -> TrackingColors.Green to TrackingColors.GreenSurface
        "CANCELLED" -> TrackingColors.OrangeText to TrackingColors.OrangeSurface
        else -> TrackingColors.Gold to TrackingColors.GoldSurface
    }
    TrackingPill(label, ink, fill)
}

@Composable
private fun OrderDetailsCard(details: TrackingOrderDetails?, isLoading: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, TrackingColors.Border),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val avatar = details?.avatar
                if (avatar == null) TrackingIconTile(Icons.Outlined.PersonOutline, circular = true)
                else androidx.compose.foundation.Image(avatar.asImageBitmap(), contentDescription = null,
                    modifier = Modifier.size(48.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                Column(Modifier.weight(1f)) {
                    OrderValue("Tài xế giao hàng", details?.driverName, isLoading)
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (isLoading) {
                        SkeletonBar(76, 9)
                    } else {
                        OrderCaption("Biển số")
                        Surface(color = TrackingColors.Muted, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                details?.licensePlate?.takeIf { it.isNotBlank() } ?: "—",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = TrackingColors.Ink,
                            )
                        }
                    }
                }
            }
            details?.restaurantName?.takeIf { it.isNotBlank() }?.let { name ->
                HorizontalDivider(color = TrackingColors.Border)
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    vn.hutech.foodexpress.customer.CatalogImage(details.logoUrl, null, ContentScale.Fit,
                        Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)))
                    OrderValue("Quán · Điểm lấy hàng", name, isLoading)
                }
            }
            HorizontalDivider(color = TrackingColors.Border)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackingIconTile(Icons.Outlined.LocationOn, TrackingColors.Blue, TrackingColors.BlueSurface)
                Column(Modifier.weight(1f)) {
                    OrderValue("Địa chỉ giao", details?.deliveryAddress, isLoading)
                }
            }
            HorizontalDivider(color = TrackingColors.Border)
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.End) {
                Column(horizontalAlignment = Alignment.End) {
                    if (isLoading) {
                        SkeletonBar(76, 9)
                    } else {
                        OrderCaption("Tổng tiền đơn")
                        Text(
                            details?.totalAmount?.let(::formatVnd) ?: "—",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TrackingColors.OrangeText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderValue(label: String, value: String?, isLoading: Boolean) {
    if (isLoading) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SkeletonBar(68, 7)
            SkeletonBar(96, 9)
        }
    } else {
        OrderCaption(label)
        val text = value?.takeIf { it.isNotBlank() }
        Text(
            text ?: "Chưa có thông tin",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (text == null) FontWeight.Normal else FontWeight.Bold,
            color = if (text == null) TrackingColors.Secondary else TrackingColors.Ink,
        )
    }
}

@Composable
private fun OrderCaption(text: String) {
    Text(text, color = TrackingColors.Secondary, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun SkeletonBar(width: Int, height: Int) {
    Box(Modifier.width(width.dp).height(height.dp).background(TrackingColors.Border, CircleShape))
}

private fun formatVnd(value: BigDecimal): String {
    val number = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
    return "${number.format(value)} đ"
}

@Composable
private fun PrivateOrderMessage(
    height: Dp,
    title: String,
    description: String,
    action: String,
    onAction: (() -> Unit)?,
    icon: ImageVector = Icons.Outlined.Lock,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, TrackingColors.Border),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = height).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TrackingIconTile(icon, modifier = Modifier.size(74.dp))
            Spacer(Modifier.height(18.dp))
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = TrackingColors.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Spacer(Modifier.height(8.dp))
            Text(description, color = TrackingColors.Secondary, textAlign = TextAlign.Center)
            if (onAction != null) {
                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TrackingColors.OrangeSurface,
                        contentColor = TrackingColors.OrangeText,
                    ),
                    border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                    shape = RoundedCornerShape(12.dp),
                ) { Text(action, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
internal fun TrackingIconTile(
    icon: ImageVector,
    tint: Color = TrackingColors.OrangeText,
    background: Color = TrackingColors.OrangeSurface,
    modifier: Modifier = Modifier.size(40.dp),
    description: String? = null,
    circular: Boolean = false,
) {
    Box(
        modifier.background(background, if (circular) CircleShape else RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint)
    }
}

@Composable
internal fun TrackingPill(label: String, ink: Color, fill: Color) {
    Surface(color = fill, shape = CircleShape) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(6.dp).background(ink, CircleShape))
            Text(label, color = ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}
