package vn.hutech.foodexpress.customer.checkout.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.customer.auth.CustomerSession
import vn.hutech.foodexpress.customer.cart.Cart
import vn.hutech.foodexpress.customer.cart.CartOutcome
import vn.hutech.foodexpress.customer.cart.CartRepository
import vn.hutech.foodexpress.customer.cart.checkoutBlocker
import vn.hutech.foodexpress.customer.checkout.Address
import vn.hutech.foodexpress.customer.checkout.CheckoutApi
import vn.hutech.foodexpress.customer.checkout.CreatedOrder
import vn.hutech.foodexpress.customer.checkout.PaymentMethod
import vn.hutech.foodexpress.customer.checkout.PreviewRequest
import vn.hutech.foodexpress.customer.checkout.PriceBreakdown
import vn.hutech.foodexpress.customer.checkout.buildOrderRequest
import vn.hutech.foodexpress.customer.checkout.defaultAddress
import vn.hutech.foodexpress.customer.checkout.normalizeVoucher
import vn.hutech.foodexpress.customer.checkout.voucherResult
import vn.hutech.foodexpress.customer.common.httpStatus
import vn.hutech.foodexpress.customer.common.userMessage

data class CheckoutUiState(
    val loading: Boolean = true,
    val cart: Cart? = null,
    val addresses: List<Address> = emptyList(),
    val selectedAddressId: Long? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.COD,
    val note: String = "",
    val voucherInput: String = "",
    val appliedVoucher: String? = null,
    val voucherError: String? = null,
    val price: PriceBreakdown? = null,
    val pricing: Boolean = false,
    val placing: Boolean = false,
    val error: String? = null,
    val placed: CreatedOrder? = null,
    val needLogin: Boolean = false,
) {
    val selectedAddress: Address? get() = addresses.firstOrNull { it.id == selectedAddressId }

    /** Ly do chua bam dat hang duoc (null la duoc). */
    val blocker: String?
        get() = checkoutBlocker(cart) ?: when {
            selectedAddress == null -> "Chọn địa chỉ giao hàng"
            price == null -> "Đang tính phí giao hàng"
            else -> null
        }
}

@HiltViewModel
class CheckoutViewModel @Inject constructor(
    private val api: CheckoutApi,
    private val cartRepository: CartRepository,
    private val session: CustomerSession,
) : ViewModel() {
    private val _state = MutableStateFlow(CheckoutUiState())
    val state: StateFlow<CheckoutUiState> = _state.asStateFlow()
    private var previewJob: Job? = null

    init { load() }

    fun load() {
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            val cart = when (val outcome = cartRepository.refresh()) {
                is CartOutcome.Done -> outcome.cart
                CartOutcome.NeedLogin -> return@launch needLogin()
                is CartOutcome.Failed -> return@launch fail(outcome.message)
            }
            val bearer = session.bearer() ?: return@launch needLogin()
            val addresses = try {
                api.addresses(bearer)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (error.httpStatus() == 401) session.onUnauthorized(bearer)
                return@launch fail(error.userMessage("Không tải được địa chỉ giao hàng"))
            }
            val keep = _state.value.selectedAddressId?.takeIf { id -> addresses.any { it.id == id } }
            _state.value = _state.value.copy(
                loading = false, cart = cart, addresses = addresses,
                selectedAddressId = keep ?: defaultAddress(addresses)?.id,
            )
            refreshPrice()
        }
    }

    fun selectAddress(id: Long) {
        _state.value = _state.value.copy(selectedAddressId = id)
        refreshPrice()
    }

    fun selectPayment(method: PaymentMethod) { _state.value = _state.value.copy(paymentMethod = method) }
    fun setNote(note: String) { _state.value = _state.value.copy(note = note.take(300)) }
    fun setVoucherInput(input: String) { _state.value = _state.value.copy(voucherInput = input, voucherError = null) }

    fun applyVoucher() = refreshPrice(normalizeVoucher(_state.value.voucherInput))

    fun removeVoucher() {
        _state.value = _state.value.copy(appliedVoucher = null, voucherInput = "", voucherError = null)
        refreshPrice(null)
    }

    /** Hoi server bang gia theo dia chi dang chon (va ma giam gia neu co). */
    private fun refreshPrice(voucher: String? = _state.value.appliedVoucher) {
        val address = _state.value.selectedAddress ?: return
        val bearer = session.bearer() ?: return needLogin()
        previewJob?.cancel()
        _state.value = _state.value.copy(pricing = true)
        previewJob = viewModelScope.launch {
            try {
                val price = api.preview(bearer, PreviewRequest(address.lat, address.lng, voucher))
                val result = voucherResult(voucher, price)
                _state.value = _state.value.copy(
                    pricing = false, price = price,
                    appliedVoucher = result.appliedCode, voucherError = result.error,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (error.httpStatus() == 401) return@launch needLogin().also { session.onUnauthorized(bearer) }
                _state.value = _state.value.copy(pricing = false, price = null, error = error.userMessage("Không tính được phí giao hàng"))
            }
        }
    }

    fun placeOrder() {
        val current = _state.value
        val address = current.selectedAddress
        if (current.placing || current.blocker != null || address == null) return
        val bearer = session.bearer() ?: return needLogin()
        _state.value = current.copy(placing = true, error = null)
        viewModelScope.launch {
            try {
                val order = api.createOrder(
                    bearer, buildOrderRequest(address, current.note, current.appliedVoucher, current.paymentMethod),
                )
                cartRepository.markOrdered()
                _state.value = _state.value.copy(placing = false, placed = order)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (error.httpStatus() == 401) return@launch needLogin().also { session.onUnauthorized(bearer) }
                _state.value = _state.value.copy(placing = false, error = error.userMessage("Đặt hàng không thành công"))
            }
        }
    }

    fun consumeError() { _state.value = _state.value.copy(error = null) }

    private fun needLogin() { _state.value = _state.value.copy(loading = false, needLogin = true) }
    private fun fail(message: String) { _state.value = _state.value.copy(loading = false, error = message) }
}
