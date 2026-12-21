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
    val confirmationUnknown: Boolean = false,
    val needLogin: Boolean = false,
) {
    val selectedAddress: Address? get() = addresses.firstOrNull { it.id == selectedAddressId }

    val locked: Boolean get() = placing || placed != null || confirmationUnknown
    val blocker: String?
        get() = when {
            confirmationUnknown -> "Chưa nhận được xác nhận. Kiểm tra lịch sử đơn trước khi đặt lại."
            selectedAddress == null -> checkoutBlocker(cart) ?: "Chọn địa chỉ giao hàng"
            pricing -> "Đang tính phí giao hàng"
            price == null -> "Chưa tính được phí giao hàng"
            price.subtotal != cart?.subtotal -> "Giỏ hàng đã thay đổi. Hãy tải lại."
            else -> checkoutBlocker(cart)
        }
    val canSubmit: Boolean get() = !locked && !loading && !needLogin && blocker == null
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
    private var loadJob: Job? = null

    init { load() }

    fun load() {
        if (_state.value.locked || loadJob?.isActive == true) return
        previewJob?.cancel()
        _state.value = _state.value.copy(loading = true, price = null, pricing = false, error = null)
        loadJob = viewModelScope.launch {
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
        if (_state.value.locked || id == _state.value.selectedAddressId) return
        _state.value = _state.value.copy(selectedAddressId = id)
        refreshPrice()
    }

    fun selectPayment(method: PaymentMethod) { if (!_state.value.locked) _state.value = _state.value.copy(paymentMethod = method) }
    fun setNote(note: String) { if (!_state.value.locked) _state.value = _state.value.copy(note = note.take(255)) }
    fun setVoucherInput(input: String) {
        if (!_state.value.locked && !_state.value.pricing) {
            _state.value = _state.value.copy(voucherInput = input.take(30), voucherError = null)
        }
    }

    fun applyVoucher() = refreshPrice(normalizeVoucher(_state.value.voucherInput))

    fun removeVoucher() {
        if (_state.value.locked) return
        _state.value = _state.value.copy(appliedVoucher = null, voucherInput = "", voucherError = null)
        refreshPrice(null)
    }

    /** Hoi server bang gia theo dia chi dang chon (va ma giam gia neu co). */
    private fun refreshPrice(voucher: String? = _state.value.appliedVoucher) {
        if (_state.value.locked || _state.value.loading) return
        val address = _state.value.selectedAddress ?: return
        val bearer = session.bearer() ?: return needLogin()
        previewJob?.cancel()
        _state.value = _state.value.copy(pricing = true, price = null, error = null)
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
        if (!current.canSubmit || address == null) return
        val bearer = session.bearer() ?: return needLogin()
        _state.value = current.copy(placing = true, error = null)
        viewModelScope.launch {
            try {
                // Another device may have changed the shared cart since the price preview.
                when (val refreshed = cartRepository.refresh()) {
                    CartOutcome.NeedLogin -> return@launch needLogin()
                    is CartOutcome.Failed -> {
                        _state.value = current.copy(error = refreshed.message)
                        return@launch
                    }
                    is CartOutcome.Done -> if (refreshed.cart != current.cart) {
                        _state.value = current.copy(
                            cart = refreshed.cart, price = null,
                            error = "Giỏ hàng đã thay đổi. Hãy kiểm tra lại trước khi đặt.",
                        )
                        if (!refreshed.cart.isEmpty) refreshPrice()
                        return@launch
                    }
                }
                val order = api.createOrder(
                    bearer, buildOrderRequest(address, current.note, current.appliedVoucher, current.paymentMethod),
                    current.price?.checkoutKey?.takeIf { current.paymentMethod == PaymentMethod.COD },
                )
                check(order.id > 0)
                cartRepository.markOrdered()
                _state.value = _state.value.copy(placing = false, placed = order)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (error.httpStatus() == 401) return@launch needLogin().also { session.onUnauthorized(bearer) }
                // A lost response does not prove that the server rolled back the order.
                val status = error.httpStatus()
                val unknown = status == null || status >= 500 || status == 408
                _state.value = _state.value.copy(
                    placing = false,
                    confirmationUnknown = unknown,
                    // The persistent blocker directs customers to order history when the outcome is unknown.
                    error = if (unknown) null else error.userMessage("Đặt hàng không thành công"),
                )
            }
        }
    }

    fun consumeError() { _state.value = _state.value.copy(error = null) }

    private fun needLogin() { _state.value = _state.value.copy(loading = false, placing = false, pricing = false, needLogin = true) }
    private fun fail(message: String) { _state.value = _state.value.copy(loading = false, cart = null, error = message) }
}
