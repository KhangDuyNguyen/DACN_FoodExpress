package vn.hutech.foodexpress.customer.account.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.customer.account.AccountApi
import vn.hutech.foodexpress.customer.account.ChangePasswordRequest
import vn.hutech.foodexpress.customer.account.CreateTicketRequest
import vn.hutech.foodexpress.customer.account.SupportTicket
import vn.hutech.foodexpress.customer.account.passwordErrorField
import vn.hutech.foodexpress.customer.account.validatePasswordChange
import vn.hutech.foodexpress.customer.account.validateTicket
import vn.hutech.foodexpress.customer.auth.CustomerSession
import vn.hutech.foodexpress.customer.checkout.Address
import vn.hutech.foodexpress.customer.common.NETWORK_ERROR_MESSAGE
import vn.hutech.foodexpress.customer.common.httpStatus
import vn.hutech.foodexpress.customer.common.parseApiError
import vn.hutech.foodexpress.customer.common.userMessage
import vn.hutech.foodexpress.customer.orders.data.api.OrderApiService
import vn.hutech.foodexpress.customer.orders.data.api.OrderSummary

/** Goi API voi token cua phien; 401 thi dang xuat. Tra null khi loi (da ghi message qua [onError]). */
private suspend fun <T> CustomerSession.authed(onError: (String) -> Unit, fallback: String, call: suspend (String) -> T): T? {
    val bearer = bearer() ?: return null
    return try {
        call(bearer)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        if (error.httpStatus() == 401) onUnauthorized(bearer)
        onError(error.userMessage(fallback))
        null
    }
}

// ── Doi mat khau ──────────────────────────────────────────────────────────

data class PasswordState(
    val saving: Boolean = false,
    val done: Boolean = false,
    val message: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

@HiltViewModel
class ChangePasswordViewModel @Inject constructor(
    private val api: AccountApi,
    private val session: CustomerSession,
) : ViewModel() {
    private val _state = MutableStateFlow(PasswordState())
    val state: StateFlow<PasswordState> = _state.asStateFlow()

    fun submit(current: String, newPassword: String, confirm: String) {
        val errors = validatePasswordChange(current, newPassword, confirm)
        if (errors.isNotEmpty()) return run { _state.value = PasswordState(fieldErrors = errors) }
        val bearer = session.bearer() ?: return
        _state.value = PasswordState(saving = true)
        viewModelScope.launch {
            _state.value = try {
                val response = api.changePassword(bearer, ChangePasswordRequest(current, newPassword))
                when {
                    response.isSuccessful -> PasswordState(done = true)
                    else -> {
                        val error = parseApiError(response.errorBody()?.string())
                        val message = error.message ?: "Không đổi được mật khẩu"
                        // Loi 400 cua backend: hien ngay duoi o lien quan
                        val fields = passwordErrorField(message)?.let { mapOf(it to message) } ?: error.fieldErrors
                        PasswordState(message = message.takeIf { fields.isEmpty() }, fieldErrors = fields)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                PasswordState(message = NETWORK_ERROR_MESSAGE)
            }
        }
    }
}

// ── So dia chi ─────────────────────────────────────────────────────────────

data class AddressBookState(
    val loading: Boolean = true,
    val addresses: List<Address> = emptyList(),
    val busyId: Long? = null,
    val message: String? = null,
)

@HiltViewModel
class AddressBookViewModel @Inject constructor(
    private val api: AccountApi,
    private val session: CustomerSession,
) : ViewModel() {
    private val _state = MutableStateFlow(AddressBookState())
    val state: StateFlow<AddressBookState> = _state.asStateFlow()

    private var reading: kotlinx.coroutines.Job? = null
    fun load() {
        if (reading?.isActive == true || _state.value.busyId != null) return
        _state.value = _state.value.copy(loading = true)
        reading = viewModelScope.launch {
            val list = session.authed({ msg -> _state.value = _state.value.copy(message = msg) }, "Không tải được địa chỉ") { api.addresses(it) }
            _state.value = _state.value.copy(loading = false, addresses = list ?: _state.value.addresses)
        }
    }

    fun setDefault(id: Long) = mutate(id) { bearer -> api.setDefaultAddress(bearer, id) }

    fun delete(id: Long) = mutate(id) { bearer ->
        val response = api.deleteAddress(bearer, id)
        if (!response.isSuccessful) error(parseApiError(response.errorBody()?.string()).message ?: "Không xóa được địa chỉ")
    }

    fun consumeMessage() { _state.value = _state.value.copy(message = null) }

    private fun mutate(id: Long, call: suspend (String) -> Any) {
        if (_state.value.busyId != null || _state.value.loading) return
        _state.value = _state.value.copy(busyId = id)
        viewModelScope.launch {
            session.authed({ msg -> _state.value = _state.value.copy(message = msg) }, "Không cập nhật được địa chỉ") { call(it) }
            val list = session.authed({}, "") { api.addresses(it) }
            _state.value = _state.value.copy(busyId = null, addresses = list ?: _state.value.addresses)
        }
    }
}

// ── Ho tro ──────────────────────────────────────────────────────────────────

data class SupportState(
    val loading: Boolean = true,
    val tickets: List<SupportTicket> = emptyList(),
    val recentOrders: List<OrderSummary> = emptyList(),
    val sending: Boolean = false,
    val sent: Boolean = false,
    val message: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

@HiltViewModel
class SupportViewModel @Inject constructor(
    private val api: AccountApi,
    private val orders: OrderApiService,
    private val session: CustomerSession,
) : ViewModel() {
    private val _state = MutableStateFlow(SupportState())
    val state: StateFlow<SupportState> = _state.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            val onError: (String) -> Unit = { msg -> _state.value = _state.value.copy(message = msg) }
            val tickets = session.authed(onError, "Không tải được yêu cầu hỗ trợ") { api.tickets(it, 0, 20) }
            val recent = session.authed({}, "") { orders.getMyOrders(it, 0, 5, null) }
            _state.value = _state.value.copy(
                loading = false,
                tickets = tickets?.items.orEmpty(),
                recentOrders = recent?.items.orEmpty(),
            )
        }
    }

    fun send(subject: String, description: String, orderId: Long?) {
        val errors = validateTicket(subject, description)
        if (errors.isNotEmpty()) return run { _state.value = _state.value.copy(fieldErrors = errors) }
        _state.value = _state.value.copy(sending = true, fieldErrors = emptyMap(), message = null, sent = false)
        viewModelScope.launch {
            val created = session.authed({ msg -> _state.value = _state.value.copy(message = msg) }, "Không gửi được yêu cầu") {
                api.createTicket(it, CreateTicketRequest(subject.trim(), description.trim().ifBlank { null }, orderId))
            }
            _state.value = _state.value.copy(
                sending = false,
                sent = created != null,
                tickets = if (created != null) listOf(created) + _state.value.tickets else _state.value.tickets,
            )
        }
    }

    fun consumeMessage() { _state.value = _state.value.copy(message = null) }
}
