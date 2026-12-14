package vn.hutech.foodexpress.driver.ui.order

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import vn.hutech.foodexpress.driver.data.order.*

data class OrderDetailsContext(val ownerId: Long, val orderId: Long, val status: String, val updatedAt: String)
enum class PaymentCheck { CLOSED, LOADING, READY, WARNING, BLOCKED }
data class DriverOrderDetailsUiState(val context: OrderDetailsContext? = null, val loading: Boolean = false,
    val details: DriverOrderDetails? = null, val unavailable: Boolean = false, val blockedCode: Int? = null,
    val check: PaymentCheck = PaymentCheck.CLOSED, val checkedPayment: DriverOrderPaymentDto? = null,
    val changed: Boolean = false)

@HiltViewModel
class DriverOrderDetailsViewModel @Inject constructor(private val source: DriverOrderDetailsSource) : ViewModel() {
    private val mutable = MutableStateFlow(DriverOrderDetailsUiState())
    val state = mutable.asStateFlow()
    private var generation = 0L
    private var job: Job? = null

    fun bind(context: OrderDetailsContext?) {
        if (context == mutable.value.context) return
        generation++; job?.cancel(); job = null
        mutable.value = DriverOrderDetailsUiState(context = context)
        if (context != null) refresh()
    }

    fun refresh() { if (job?.isActive != true) load(false) }
    fun openPaymentCheck() { load(true) }
    fun closePaymentCheck() {
        generation++; job?.cancel(); job = null
        mutable.value = mutable.value.copy(check = PaymentCheck.CLOSED, checkedPayment = null, loading = false)
    }

    /** Fresh read on final confirmation too; only a matching snapshot can execute the existing guarded callback. */
    fun confirmDelivery(onVerified: () -> Unit) {
        if (mutable.value.check != PaymentCheck.READY) return
        load(true, mutable.value.checkedPayment, onVerified)
    }
    fun continueAfterWarning(onContinue: () -> Unit) {
        val s = mutable.value
        if (s.context != null && s.check == PaymentCheck.WARNING && s.blockedCode == null && !s.loading) {
            closePaymentCheck(); onContinue()
        }
    }

    private fun load(check: Boolean, previous: DriverOrderPaymentDto? = null, onVerified: (() -> Unit)? = null) {
        val context = mutable.value.context ?: return
        generation++; val ticket = generation
        job?.cancel()
        mutable.value = mutable.value.copy(loading = true, details = null, unavailable = false,
            blockedCode = null, check = if (check) PaymentCheck.LOADING else PaymentCheck.CLOSED,
            checkedPayment = null, changed = false)
        job = viewModelScope.launch {
            var result = source.load(context.orderId)
            if (ticket != generation || mutable.value.context != context) return@launch
            if (result is OrderDetailsResult.Loaded && result.details.status != context.status)
                result = OrderDetailsResult.Blocked(409)
            when (result) {
                is OrderDetailsResult.Blocked -> mutable.value = mutable.value.copy(loading = false,
                    blockedCode = result.code, check = if (check) PaymentCheck.BLOCKED else PaymentCheck.CLOSED)
                OrderDetailsResult.Unavailable -> mutable.value = mutable.value.copy(loading = false,
                    unavailable = true, check = if (check) PaymentCheck.WARNING else PaymentCheck.CLOSED)
                is OrderDetailsResult.Loaded -> {
                    val payment = result.details.payment
                    val known = payment?.collectionStatus in setOf("COLLECT_CASH","NO_COLLECTION") && payment?.amountToCollect != null
                    val changed = previous != null && payment != previous
                    mutable.value = mutable.value.copy(loading = false, details = result.details,
                        check = if (!check) PaymentCheck.CLOSED else if (known) PaymentCheck.READY else PaymentCheck.WARNING,
                        checkedPayment = if (check && known) payment else null, changed = changed)
                    if (check && known && previous != null && !changed && onVerified != null) {
                        closePaymentCheck(); onVerified()
                    }
                }
            }
        }
    }
}
