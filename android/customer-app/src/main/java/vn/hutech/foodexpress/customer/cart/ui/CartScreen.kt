package vn.hutech.foodexpress.customer.cart.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import vn.hutech.foodexpress.customer.CatalogImage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.customer.cart.Cart
import vn.hutech.foodexpress.customer.cart.CartLine
import vn.hutech.foodexpress.customer.cart.CartOutcome
import vn.hutech.foodexpress.customer.cart.CartRepository
import vn.hutech.foodexpress.customer.cart.checkoutBlocker
import vn.hutech.foodexpress.customer.cart.lineSummary
import vn.hutech.foodexpress.customer.cart.unavailableLineText
import vn.hutech.foodexpress.customer.common.BrandOrange
import vn.hutech.foodexpress.customer.common.ErrorRed
import vn.hutech.foodexpress.customer.common.LoadingBox
import vn.hutech.foodexpress.customer.common.MessageBox
import vn.hutech.foodexpress.customer.common.PrimaryButton
import vn.hutech.foodexpress.customer.common.ScreenBackground
import vn.hutech.foodexpress.customer.common.formatVnd

data class CartUiState(
    val loading: Boolean = true,
    val cart: Cart? = null,
    val busyLineId: Long? = null,
    val error: String? = null,
    val message: String? = null,
    val needLogin: Boolean = false,
)

@HiltViewModel
class CartViewModel @Inject constructor(private val repository: CartRepository) : ViewModel() {
    private val _state = MutableStateFlow(CartUiState())
    val state: StateFlow<CartUiState> = _state.asStateFlow()

    init { reload() }

    fun reload() {
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch { apply(repository.refresh(), whileLoading = true) }
    }

    fun setQuantity(line: CartLine, quantity: Int) {
        if (_state.value.busyLineId != null || _state.value.loading || quantity !in 0..99) return
        _state.value = _state.value.copy(busyLineId = line.id)
        viewModelScope.launch { apply(repository.setQuantity(line, quantity)) }
    }

    fun remove(line: CartLine) = setQuantity(line, 0)

    fun consumeMessage() { _state.value = _state.value.copy(message = null) }

    private fun apply(outcome: CartOutcome, whileLoading: Boolean = false) {
        val current = _state.value.copy(loading = false, busyLineId = null)
        _state.value = when (outcome) {
            is CartOutcome.Done -> current.copy(cart = outcome.cart, error = null)
            CartOutcome.NeedLogin -> current.copy(needLogin = true)
            is CartOutcome.Failed ->
                if (whileLoading && current.cart == null) current.copy(error = outcome.message)
                else current.copy(message = outcome.message)
        }
    }
}

@Composable
fun CartScreen(
    onBack: () -> Unit,
    onCheckout: () -> Unit,
    onBrowse: () -> Unit,
    onRequireLogin: () -> Unit,
    viewModel: CartViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.needLogin) { if (state.needLogin) onRequireLogin() }
    CartContent(
        state = state,
        onBack = onBack,
        onRetry = viewModel::reload,
        onQuantity = viewModel::setQuantity,
        onRemove = viewModel::remove,
        onCheckout = onCheckout,
        onBrowse = onBrowse,
        onMessageShown = viewModel::consumeMessage,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartContent(
    state: CartUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onQuantity: (CartLine, Int) -> Unit,
    onRemove: (CartLine) -> Unit,
    onCheckout: () -> Unit,
    onBrowse: () -> Unit,
    onMessageShown: () -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); onMessageShown() }
    }
    val cart = state.cart
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Giỏ hàng") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { if (cart != null && !cart.isEmpty) CheckoutBar(cart, state.busyLineId != null || state.loading, onCheckout) },
        containerColor = ScreenBackground,
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when {
                state.loading && cart == null -> LoadingBox()
                state.error != null && cart == null -> MessageBox("😕", state.error, actionText = "Thử lại", onAction = onRetry)
                cart == null || cart.isEmpty -> MessageBox("🛒", "Giỏ hàng đang trống", actionText = "Xem các quán", onAction = onBrowse)
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Text("🏪 ${cart.restaurantName.orEmpty()}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                    items(cart.lines, key = { it.id }) { line ->
                        CartLineCard(
                            line = line,
                            busy = state.busyLineId != null || state.loading,
                            onQuantity = { onQuantity(line, it) },
                            onRemove = { onRemove(line) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CartLineCard(line: CartLine, busy: Boolean, onQuantity: (Int) -> Unit, onRemove: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFF0F0F0)), contentAlignment = Alignment.Center) {
            if (line.imageUrl != null) {
                CatalogImage(line.imageUrl, contentDescription = line.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Text(if (line.isCombo) "🎁" else "🍱", fontSize = 24.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(line.name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val details = lineSummary(line)
            if (details.isNotBlank()) Text(details, fontSize = 12.sp, color = Color.Gray)
            if (!line.note.isNullOrBlank()) Text("Ghi chú: ${line.note}", fontSize = 12.sp, color = Color.Gray)
            if (!line.isAvailable) Text(unavailableLineText(line), fontSize = 12.sp, color = ErrorRed)
            Spacer(Modifier.height(4.dp))
            Text(formatVnd(line.lineTotal), color = BrandOrange, fontWeight = FontWeight.Bold)
        }
        Column(horizontalAlignment = Alignment.End) {
            IconButton(onClick = onRemove, enabled = !busy, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Delete, contentDescription = "Xóa món", tint = Color.Gray)
            }
            QuantityStepper(
                quantity = line.quantity,
                onMinus = { onQuantity(line.quantity - 1) },
                onPlus = { onQuantity(line.quantity + 1) },
                minusEnabled = !busy,
                plusEnabled = !busy && line.isAvailable && line.quantity < 99,
            )
        }
    }
}

@Composable
private fun CheckoutBar(cart: Cart, busy: Boolean, onCheckout: () -> Unit) {
    val blocker = checkoutBlocker(cart)
    Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Tạm tính (${cart.itemCount} món)", color = Color.Gray)
            Text(formatVnd(cart.subtotal), fontWeight = FontWeight.Bold)
        }
        if (blocker != null) {
            Text(blocker, color = ErrorRed, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(10.dp))
        PrimaryButton("Thanh toán", onClick = onCheckout, enabled = !busy && blocker == null)
    }
}
