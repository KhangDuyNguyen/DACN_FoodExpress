package vn.hutech.foodexpress.customer.tracking

import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import retrofit2.Retrofit
import retrofit2.HttpException
import androidx.annotation.MainThread
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
internal class OrderTrackingViewModel @Inject constructor(transport: RetrofitTrackingTransport, retrofit: Retrofit) : ViewModel() {
    private val session = TrackingSession(transport)
    private val routeApi = retrofit.create(TrackingRouteApi::class.java)
    private val planner = TrackingRoutePlanner { SystemClock.elapsedRealtime() }
    val route = planner.display
    private var routeJob: Job? = null
    private var routeTicket: TrackingRoutePlanner.Ticket? = null
    private var routeToken: String? = null

    private fun updateRoute(state: OrderTrackingState, token: String?) {
        if (routeToken != token) { routeJob?.cancel(); planner.clear(); routeTicket = null; routeToken = token }
        planner.update(state)
        dispatchRoute(state, token)
    }

    private fun dispatchRoute(state: OrderTrackingState, token: String?) {
        val ticket = planner.display.value.ticket
        if (ticket == routeTicket) return
        routeJob?.cancel()
        routeTicket = ticket
        if (ticket == null || token.isNullOrBlank() || state.orderId == null) return
        routeJob = viewModelScope.launch {
            delay((ticket.startAt - SystemClock.elapsedRealtime()).coerceAtLeast(0))
            val request = planner.begin(ticket) ?: return@launch
            var failure: TrackingRoutePlanner.Failure? = null
            var rateLimited = false
            var retryAfterMs: Long? = null
            var wire: TrackingRouteWire? = null
            val points = try { routeApi.read(state.orderId, "Bearer $token").also { wire = it }.pointsFor(state.orderId) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (http: HttpException) {
                failure = when (http.code()) {
                    502, 504 -> TrackingRoutePlanner.Failure.TRANSIENT
                    503 -> TrackingRoutePlanner.Failure.UNAVAILABLE
                    409 -> TrackingRoutePlanner.Failure.CONTEXT_CHANGED
                    429 -> null
                    else -> TrackingRoutePlanner.Failure.REJECTED
                }
                if (http.code() == 429) {
                    val headers = http.response()?.headers()
                    val retrySeconds = headers?.get("Retry-After")?.toLongOrNull()
                    val temporary = headers?.get("X-Route-Limit") == "temporary" && retrySeconds != null && retrySeconds in 1..60
                    rateLimited = !temporary
                    if (temporary) retryAfterMs = retrySeconds!! * 1000L
                }
                null
            }
            catch (_: java.io.IOException) { failure = TrackingRoutePlanner.Failure.TRANSIENT; null }
            catch (_: Exception) { failure = TrackingRoutePlanner.Failure.REJECTED; null }
            if (selectedOrder.value == state.orderId && tokenSource?.value == token && routeTicket == ticket) {
                planner.finish(request, points, rateLimited, retryAfterMs, wire?.distanceMeters, wire?.durationMs,
                    failure ?: if (wire != null && points == null) TrackingRoutePlanner.Failure.REJECTED else null)
                // finish can issue a cooldown ticket even when no further GPS state is emitted.
                routeJob = null
                routeTicket = null
                dispatchRoute(state, token)
            }
        }
    }

    private val selectedOrder = MutableStateFlow<Long?>(null)
    private val currentState = MutableStateFlow<TrackingSessionUpdate?>(null)
    val state: StateFlow<TrackingSessionUpdate?> = currentState.asStateFlow()

    private var tokenSource: StateFlow<String?>? = null
    private var observation: Job? = null

    /** Call while the tracking screen is active. The session owner emits null on sign-out. */
    @MainThread
    fun start(orderId: Long, accessTokens: StateFlow<String?>) {
        require(orderId > 0)
        val sessionSourceChanged = tokenSource !== accessTokens
        if (sessionSourceChanged || selectedOrder.value != orderId) {
            currentState.value = null
            routeJob?.cancel(); planner.clear(); routeTicket = null
        }
        selectedOrder.value = orderId
        if (sessionSourceChanged) {
            observation?.cancel()
            tokenSource = accessTokens
            observation = viewModelScope.launch {
                session.observe(selectedOrder, accessTokens).collect { next ->
                    if (next.forSelection(selectedOrder.value, accessTokens.value) != null) {
                        currentState.value = next
                        next.forSelection(selectedOrder.value, accessTokens.value)?.let { updateRoute(it, accessTokens.value) }
                    }
                }
            }
        }
    }

    /** Call when leaving the screen to close the current order subscription. */
    @MainThread
    fun stop() {
        routeJob?.cancel(); routeJob = null; routeTicket = null; routeToken = null; planner.clear()
        observation?.cancel()
        observation = null
        selectedOrder.value = null
        tokenSource = null
        currentState.value = null
    }
}
