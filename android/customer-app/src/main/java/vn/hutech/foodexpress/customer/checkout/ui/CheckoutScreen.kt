package vn.hutech.foodexpress.customer.checkout.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.hutech.foodexpress.customer.cart.lineSummary
import vn.hutech.foodexpress.customer.checkout.Address
import vn.hutech.foodexpress.customer.checkout.PaymentMethod
import vn.hutech.foodexpress.customer.checkout.etaRangeText
import vn.hutech.foodexpress.customer.common.BrandOrange
import vn.hutech.foodexpress.customer.common.ErrorRed
import vn.hutech.foodexpress.customer.common.LoadingBox
import vn.hutech.foodexpress.customer.common.MessageBox
import vn.hutech.foodexpress.customer.common.PrimaryButton
import vn.hutech.foodexpress.customer.common.ScreenBackground
import vn.hutech.foodexpress.customer.common.SuccessGreen
import vn.hutech.foodexpress.customer.common.formatVnd

@Composable
fun CheckoutScreen(
    onBack: () -> Unit,
    onPlaced: (orderId: Long) -> Unit,
    onRequireLogin: () -> Unit,
    onAddAddress: () -> Unit,
    viewModel: CheckoutViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    BackHandler(enabled = state.placing) { /* Await the pending order response. */ }
    LaunchedEffect(state.needLogin) { if (state.needLogin) onRequireLogin() }
    LaunchedEffect(state.placed) {
        val order = state.placed ?: return@LaunchedEffect
        // VNPay/MoMo: mo trang thanh toan; quay lai app thi man theo doi don cap nhat trang thai
        order.paymentUrl?.let { runCatching { uriHandler.openUri(it) } }
        onPlaced(order.id)
    }
    CheckoutContent(
        state = state,
        actions = CheckoutActions(
            onBack = onBack,
            onRetry = viewModel::load,
            onSelectAddress = viewModel::selectAddress,
            onAddAddress = onAddAddress,
            onPayment = viewModel::selectPayment,
            onNote = viewModel::setNote,
            onVoucherInput = viewModel::setVoucherInput,
            onApplyVoucher = viewModel::applyVoucher,
            onRemoveVoucher = viewModel::removeVoucher,
            onPlaceOrder = viewModel::placeOrder,
            onErrorShown = viewModel::consumeError,
        ),
    )
}

class CheckoutActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onSelectAddress: (Long) -> Unit = {},
    val onAddAddress: () -> Unit = {},
    val onPayment: (PaymentMethod) -> Unit = {},
    val onNote: (String) -> Unit = {},
    val onVoucherInput: (String) -> Unit = {},
    val onApplyVoucher: () -> Unit = {},
    val onRemoveVoucher: () -> Unit = {},
    val onPlaceOrder: () -> Unit = {},
    val onErrorShown: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutContent(state: CheckoutUiState, actions: CheckoutActions) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.error, state.cart) {
        // Loi khi da co du lieu thi hien snackbar; loi luc tai trang thi hien giua man
        if (state.error != null && state.cart != null) {
            snackbar.showSnackbar(state.error)
            actions.onErrorShown()
        }
    }
    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text("Thanh toán") },
                navigationIcon = {
                    IconButton(onClick = actions.onBack, enabled = !state.placing) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { if (state.cart != null && !state.loading) PlaceOrderBar(state, actions.onPlaceOrder) },
        containerColor = ScreenBackground,
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when {
                state.loading -> LoadingBox()
                state.cart == null -> MessageBox("😕", state.error ?: "Không tải được giỏ hàng", actionText = "Thử lại", onAction = actions.onRetry)
                else -> Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Section("📍 Giao đến") { AddressPicker(state, actions) }
                    Section("🍱 ${state.cart.restaurantName.orEmpty()}") {
                        state.cart.lines.forEach { line ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                Text("${line.quantity}×", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(32.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(line.name)
                                    line.note?.takeIf { it.isNotBlank() }?.let {
                                        Text("Ghi chú: $it", fontSize = 13.sp, color = Color.DarkGray)
                                    }
                                    val details = lineSummary(line)
                                    if (details.isNotBlank()) Text(details, fontSize = 12.sp, color = Color.Gray)
                                }
                                Text(formatVnd(line.lineTotal))
                            }
                        }
                        OutlinedTextField(
                            value = state.note, onValueChange = actions.onNote, enabled = !state.locked, maxLines = 3,
                            label = { Text("Ghi chú cho quán (không bắt buộc)") },
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandOrange, focusedLabelColor = BrandOrange),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                    Section("🎟️ Mã giảm giá") { VoucherBox(state, actions) }
                    Section("💳 Thanh toán") {
                        PaymentMethod.entries.filter { it == PaymentMethod.COD ||
                            (it == PaymentMethod.VNPAY && vn.hutech.foodexpress.customer.BuildConfig.VNPAY_SANDBOX_ENABLED) ||
                            (it == PaymentMethod.VIETQR && vn.hutech.foodexpress.customer.BuildConfig.VIETQR_SANDBOX_ENABLED) ||
                            (it == PaymentMethod.MOMO && vn.hutech.foodexpress.customer.BuildConfig.MOMO_SANDBOX_ENABLED)
                        }.forEach { method ->
                            Row(
                                Modifier.fillMaxWidth().clickable(enabled = !state.locked) { actions.onPayment(method) }.padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = state.paymentMethod == method, enabled = !state.locked, onClick = { actions.onPayment(method) },
                                    colors = RadioButtonDefaults.colors(selectedColor = BrandOrange),
                                )
                                Column {
                                    Text(method.label)
                                    Text(method.hint, fontSize = 12.sp, color = Color.Gray)
                                }
                            }
                        }
                    }
                    Section("🧾 Chi tiết thanh toán") {
                        PriceTable(state)
                        if (!state.pricing && state.selectedAddress != null && !state.locked &&
                            (state.price == null || state.price.subtotal != state.cart.subtotal)
                        ) {
                            OutlinedButton(onClick = actions.onRetry) { Text("Tải lại giỏ và tính phí") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).padding(14.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun AddressPicker(state: CheckoutUiState, actions: CheckoutActions) {
    if (state.addresses.isEmpty()) {
        Text("Bạn chưa có địa chỉ giao hàng.", color = Color.Gray)
    }
    state.addresses.forEach { address ->
        AddressRow(address, selected = address.id == state.selectedAddressId, enabled = !state.locked) { actions.onSelectAddress(address.id) }
        Spacer(Modifier.height(6.dp))
    }
    TextButton(onClick = actions.onAddAddress, enabled = !state.locked) { Text("+ Thêm địa chỉ mới", color = BrandOrange) }
}

@Composable
private fun AddressRow(address: Address, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.dp, if (selected) BrandOrange else Color(0xFFE0E0E0), RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, enabled = enabled, onClick = onClick, colors = RadioButtonDefaults.colors(selectedColor = BrandOrange))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(address.label ?: "Địa chỉ", fontWeight = FontWeight.SemiBold)
                if (address.isDefault) Text("  · Mặc định", fontSize = 12.sp, color = BrandOrange)
            }
            Text("${address.receiverName} · ${address.receiverPhone}", fontSize = 13.sp, color = Color.Gray)
            Text(address.addressLine, fontSize = 13.sp)
        }
    }
}

@Composable
private fun VoucherBox(state: CheckoutUiState, actions: CheckoutActions) {
    val applied = state.appliedVoucher
    if (applied != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("✅ $applied", color = SuccessGreen, fontWeight = FontWeight.SemiBold)
                state.price?.voucherTitle?.let { Text(it, fontSize = 13.sp, color = Color.Gray) }
            }
            TextButton(onClick = actions.onRemoveVoucher, enabled = !state.locked) { Text("Bỏ mã", color = ErrorRed) }
        }
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = state.voucherInput, enabled = !state.locked && !state.pricing, onValueChange = actions.onVoucherInput, singleLine = true,
            placeholder = { Text("Nhập mã") }, isError = state.voucherError != null,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandOrange),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        OutlinedButton(onClick = actions.onApplyVoucher, enabled = state.voucherInput.isNotBlank() && !state.pricing && !state.locked) {
            Text("Áp dụng", color = BrandOrange)
        }
    }
    state.voucherError?.let { Text(it, color = ErrorRed, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
}

@Composable
private fun PriceTable(state: CheckoutUiState) {
    val price = state.price
    if (price == null) {
        Text(state.blocker ?: "Chưa có bảng giá", color = Color.Gray)
        return
    }
    PriceRow("Tạm tính", formatVnd(price.subtotal))
    val km = price.distanceKm?.let { " (%.1f km)".format(it) }.orEmpty()
    PriceRow("Phí giao hàng$km", formatVnd(price.deliveryFee))
    if (price.discountAmount > 0) PriceRow("Giảm giá", "-" + formatVnd(price.discountAmount), SuccessGreen)
    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = Color(0xFFEEEEEE))
    PriceRow("Tổng cộng", formatVnd(price.totalAmount), BrandOrange, bold = true)
    val eta = etaRangeText(price) ?: return
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(BrandOrange.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        PriceRow("🕒 Dự kiến giao", eta, BrandOrange, bold = true)
    }
}

@Composable
private fun PriceRow(label: String, value: String, color: Color = Color.Unspecified, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, color = color, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun PlaceOrderBar(state: CheckoutUiState, onPlaceOrder: () -> Unit) {
    val blocker = state.blocker
    Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
        if (blocker != null) Text(blocker, color = ErrorRed, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
        val total = state.price?.let { " · " + formatVnd(it.totalAmount) }.orEmpty()
        val label = if (state.paymentMethod == PaymentMethod.COD) "Đặt hàng$total" else "Đặt và thanh toán ${state.paymentMethod.label}$total"
        PrimaryButton(label, onClick = onPlaceOrder, enabled = state.canSubmit, loading = state.placing)
    }
}
