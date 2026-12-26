package vn.hutech.foodexpress.customer.account.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.hutech.foodexpress.customer.account.SupportTicket
import vn.hutech.foodexpress.customer.account.shortDateTime
import vn.hutech.foodexpress.customer.account.ticketStatus
import vn.hutech.foodexpress.customer.checkout.Address
import vn.hutech.foodexpress.customer.common.BrandOrange
import vn.hutech.foodexpress.customer.common.ErrorRed
import vn.hutech.foodexpress.customer.common.LoadingBox
import vn.hutech.foodexpress.customer.common.PrimaryButton
import vn.hutech.foodexpress.customer.common.ScreenBackground
import vn.hutech.foodexpress.customer.common.SuccessGreen
import vn.hutech.foodexpress.customer.orders.data.api.OrderSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountScaffold(
    title: String,
    onBack: () -> Unit,
    snackbar: SnackbarHostState? = null,
    refreshing: Boolean = false,
    refresh: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
            )
        },
        snackbarHost = { snackbar?.let { SnackbarHost(it) } },
        containerColor = ScreenBackground,
    ) { padding ->
        val body: @Composable () -> Unit = {
            Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
            )
        }
        if (refresh == null) Box(Modifier.padding(padding)) { body() }
        else androidx.compose.material3.pulltorefresh.PullToRefreshBox(refreshing, refresh, Modifier.padding(padding)) { body() }
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).padding(14.dp), content = content)
}

@Composable
private fun Field(
    value: String,
    label: String,
    error: String?,
    password: Boolean = false,
    singleLine: Boolean = true,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        isError = error != null, supportingText = error?.let { { Text(it, color = ErrorRed) } },
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else KeyboardType.Text),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandOrange, focusedLabelColor = BrandOrange),
        modifier = Modifier.fillMaxWidth(),
    )
}

// ── Doi mat khau ──────────────────────────────────────────────────────────

@Composable
fun ChangePasswordScreen(onBack: () -> Unit, viewModel: ChangePasswordViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChangePasswordContent(state, onBack, viewModel::submit)
}

@Composable
fun ChangePasswordContent(
    state: PasswordState,
    onBack: () -> Unit,
    onSubmit: (current: String, newPassword: String, confirm: String) -> Unit,
) {
    var current by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    AccountScaffold("Đổi mật khẩu", onBack) {
        Card {
            Field(current, "Mật khẩu hiện tại", state.fieldErrors["currentPassword"], password = true) { current = it }
            Field(newPassword, "Mật khẩu mới (8–72 ký tự)", state.fieldErrors["newPassword"], password = true) { newPassword = it }
            Field(confirm, "Nhập lại mật khẩu mới", state.fieldErrors["confirmPassword"], password = true) { confirm = it }
            state.message?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
            if (state.done) Text("✅ Đã đổi mật khẩu. Lần đăng nhập sau dùng mật khẩu mới.", color = SuccessGreen, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Đổi mật khẩu", onClick = { onSubmit(current, newPassword, confirm) }, loading = state.saving)
        }
    }
}

// ── So dia chi ─────────────────────────────────────────────────────────────

@Composable
fun AddressBookScreen(onBack: () -> Unit, onAdd: () -> Unit, onEdit: (Long) -> Unit, viewModel: AddressBookViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Tai lai moi lan quay ve (vd vua them dia chi moi)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }
    AddressBookContent(state, onBack, onAdd, viewModel::setDefault, viewModel::delete, viewModel::consumeMessage, viewModel::load, onEdit)
}

@Composable
fun AddressBookContent(
    state: AddressBookState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onSetDefault: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onMessageShown: () -> Unit = {},
    onRefresh: (() -> Unit)? = null,
    onEdit: ((Long) -> Unit)? = null,
) {
    val snackbar = remember { SnackbarHostState() }
    var deleting by remember { mutableStateOf<Address?>(null) }
    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); onMessageShown() } }
    deleting?.let { address ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Xóa địa chỉ?") },
            text = { Text(address.addressLine) },
            confirmButton = { TextButton(onClick = { deleting = null; onDelete(address.id) }) { Text("Xóa", color = ErrorRed) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Hủy") } },
        )
    }
    AccountScaffold("Sổ địa chỉ", onBack, snackbar, state.loading, onRefresh) {
        if (state.loading && state.addresses.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(200.dp)) { LoadingBox() }
        } else if (state.addresses.isEmpty()) {
            Text("Bạn chưa lưu địa chỉ nào.", color = Color.Gray)
        }
        state.addresses.forEach { address ->
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(address.label ?: "Địa chỉ", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (address.isDefault) Text("Mặc định", color = BrandOrange, fontSize = 12.sp)
                }
                Text("${address.receiverName} · ${address.receiverPhone}", color = Color.Gray, fontSize = 13.sp)
                Text(address.addressLine, fontSize = 14.sp)
                Row {
                    if (onEdit != null) TextButton(onClick = { onEdit(address.id) }, enabled = state.busyId == null) {
                        Text("Sửa", color = BrandOrange)
                    }
                    if (!address.isDefault) {
                        TextButton(onClick = { onSetDefault(address.id) }, enabled = state.busyId == null) { Text("Đặt mặc định", color = BrandOrange) }
                    }
                    TextButton(onClick = { deleting = address }, enabled = state.busyId == null) { Text("Xóa", color = ErrorRed) }
                }
            }
        }
        PrimaryButton("+ Thêm địa chỉ mới", onClick = onAdd)
    }
}

// ── Ho tro ──────────────────────────────────────────────────────────────────

@Composable
fun SupportScreen(onBack: () -> Unit, viewModel: SupportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SupportContent(state, onBack, viewModel::send, viewModel::consumeMessage)
}

@Composable
fun SupportContent(
    state: SupportState,
    onBack: () -> Unit,
    onSend: (subject: String, description: String, orderId: Long?) -> Unit,
    onMessageShown: () -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }
    var subject by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var orderId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); onMessageShown() } }
    LaunchedEffect(state.sent) {
        if (state.sent) {
            subject = ""; description = ""; orderId = null
            snackbar.showSnackbar("Đã gửi yêu cầu, bộ phận hỗ trợ sẽ phản hồi sớm.")
        }
    }
    AccountScaffold("Hỗ trợ khách hàng", onBack, snackbar) {
        Card {
            Text("Gửi yêu cầu mới", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Field(subject, "Tiêu đề", state.fieldErrors["subject"]) { subject = it }
            Field(description, "Mô tả vấn đề (không bắt buộc)", state.fieldErrors["description"], singleLine = false) { description = it }
            if (state.recentOrders.isNotEmpty()) {
                Text("Liên quan đến đơn (không bắt buộc)", fontSize = 13.sp, color = Color.Gray)
                OrderChips(state.recentOrders, orderId) { orderId = if (orderId == it) null else it }
            }
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Gửi yêu cầu", onClick = { onSend(subject, description, orderId) }, loading = state.sending)
        }
        Text("Yêu cầu của bạn", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        when {
            state.loading -> Box(Modifier.fillMaxWidth().height(120.dp)) { LoadingBox() }
            state.tickets.isEmpty() -> Text("Chưa có yêu cầu hỗ trợ nào.", color = Color.Gray)
            else -> state.tickets.forEach { TicketCard(it) }
        }
    }
}

@Composable
private fun OrderChips(orders: List<OrderSummary>, selected: Long?, onToggle: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        orders.forEach { order ->
            FilterChip(
                selected = selected == order.id, onClick = { onToggle(order.id) },
                label = { Text("${order.code} · ${order.restaurantName}", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFDCFCE7)),
            )
        }
    }
}

@Composable
private fun TicketCard(ticket: SupportTicket) {
    val (label, text, background) = ticketStatus(ticket.status)
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ticket.subject, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                label, color = Color(text), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.background(Color(background), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        ticket.description?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 13.sp, color = Color(0xFF555555)) }
        val meta = listOfNotNull(
            "#${ticket.id}",
            shortDateTime(ticket.createdAt).takeIf { it.isNotBlank() },
            ticket.orderId?.let { "đơn #$it" },
        ).joinToString(" · ")
        Text(meta, fontSize = 12.sp, color = Color.Gray)
    }
}
