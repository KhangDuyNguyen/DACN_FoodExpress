package vn.hutech.foodexpress.driver.data.location

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import vn.hutech.foodexpress.driver.data.profile.DriverProfile

data class DriverLocationRuntimeState(
    val ownerId: Long,
    val running: Boolean = true,
    val sessionExpired: Boolean = false,
    val mode: DriverGpsMode = DriverGpsMode.BEFORE_DELIVERY,
    val gps: DriverGpsSnapshot = DriverGpsSnapshot(),
    val profile: DriverProfile? = null,
    val networkIssue: Boolean = false,
    val alertsAvailable: Boolean = false,
    val deliveryGraceExceeded: Boolean = false,
    val lastUploadConfirmedNanos: Long = 0L,
)

/** Process-local service lease, not an alternate order/session state machine. */
object DriverLocationRuntime {
    private val mutable = MutableStateFlow<DriverLocationRuntimeState?>(null)
    val state = mutable.asStateFlow()
    private var token: String? = null
    private var currentToken: (() -> String?)? = null
    private var stoppedOwner: Long? = null
    private var pendingOwner: Long? = null

    fun bind(ownerId: Long, session: String, current: () -> String?) {
        token = session; currentToken = current; stoppedOwner = null
        mutable.value = DriverLocationRuntimeState(ownerId)
    }

    fun current(ownerId: Long?): DriverLocationRuntimeState? = mutable.value?.takeIf {
        it.ownerId == ownerId && stoppedOwner != ownerId && token != null && currentToken?.invoke() == token
    }

    fun publish(value: DriverLocationRuntimeState) {
        if (current(value.ownerId) != null) mutable.value = value
    }

    fun requestStop(ownerId: Long?) { if (ownerId != null) stoppedOwner = ownerId }
    fun decisionPending(ownerId: Long?, pending: Boolean) {
        if (pending) pendingOwner = ownerId else if (pendingOwner == ownerId) pendingOwner = null
    }
    fun hasPendingDecision(ownerId: Long) = pendingOwner == ownerId
    fun clear() { mutable.value = null; token = null; currentToken = null; stoppedOwner = null }
}
