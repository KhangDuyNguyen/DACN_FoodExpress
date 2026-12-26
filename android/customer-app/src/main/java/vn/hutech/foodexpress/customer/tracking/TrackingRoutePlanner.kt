package vn.hutech.foodexpress.customer.tracking

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToLong

/** Owns the route only. GPS markers still read the original tracking state. */
internal class TrackingRoutePlanner(private val nowMillis: () -> Long) {
    enum class Failure { TRANSIENT, UNAVAILABLE, CONTEXT_CHANGED, REJECTED }
    data class Ticket(val id: Long, val startAt: Long)

    data class Request(
        val ticket: Ticket,
        val from: TrackingMapPoint,
        val to: TrackingMapPoint,
    )

    data class Display(
        val route: TrackingRouteUpdate? = null,
        val ticket: Ticket? = null,
        val failed: Boolean = false,
    )

    private data class Trip(val orderId: Long, val destination: TrackingMapPoint)

    private val _display = MutableStateFlow(Display())
    val display: StateFlow<Display> = _display.asStateFlow()
    private var trip: Trip? = null
    private var latestFix: TrackingLocation? = null
    private val recentPoints = ArrayDeque<TrackingMapPoint>()
    private var remaining = emptyList<TrackingMapPoint>()
    private var originalLength = 0.0
    private val misses = mutableListOf<TrackingMapPoint>()
    private var nextTicketId = 0L
    private var inFlight: Request? = null
    private var lastStartedAt: Long? = null
    private val attemptsByOrder = mutableMapOf<Long, Int>()
    private var retryNotBefore = 0L
    private var temporaryRetries = 0
    private var distanceMeters: Double? = null
    private var durationMs: Long? = null
    private val stoppedOrders = mutableSetOf<Long>()
    private val transientRetries = mutableSetOf<Long>()

    fun clear() = update(OrderTrackingState())

    fun update(state: OrderTrackingState) {
        val destination = state.deliveryPoint?.takeIf { it.isValid }
        val fix = state.latestLocation?.takeIf { it.point().isValid }
        val activeTrip = if (state.orderId != null && destination != null && fix != null &&
            !state.expiredFix && state.problem == null && state.connection == TrackingConnection.Connected && state.status == "DELIVERING"
        ) Trip(state.orderId, destination) else null
        // Hide the path during silence or disconnection. A failed refresh may
        // still rematch it on this trip, never across an identity or scope change.
        val previous = trip
        if (activeTrip == null && previous != null &&
            state.orderId == previous.orderId && state.status == "DELIVERING" &&
            (state.problem == null || state.problem == TrackingProblem.Unavailable) &&
            destination == previous.destination && fix != null && remaining.isNotEmpty()
        ) {
            latestFix = null
            inFlight = null
            recentPoints.clear()
            misses.clear()
            _display.value = Display()
            return
        }
        if (activeTrip != trip) {
            trip = activeTrip
            latestFix = null
            distanceMeters = null
            durationMs = null
            temporaryRetries = 0
            recentPoints.clear()
            remaining = emptyList()
            misses.clear()
            inFlight = null
            _display.value = Display()
        }
        if (activeTrip == null || fix == null || fix == latestFix) return
        if (latestFix?.recordedAt?.isAfter(fix.recordedAt) == true) return
        val resuming = latestFix == null && remaining.isNotEmpty()
        latestFix = fix
        if (resuming && activeTrip.orderId !in stoppedOrders &&
            attemptsByOrder.getOrDefault(activeTrip.orderId, 0) < MaxAttemptsPerOrder
        ) {
            schedule(activeTrip)
            return
        }
        val point = fix.point()
        if (inFlight != null) {
            if (recentPoints.lastOrNull() != point) {
                if (recentPoints.size == MaxWaitingFixes) recentPoints.removeFirst()
                recentPoints.addLast(point)
            }
            return
        }

        if (remaining.isNotEmpty()) {
            val match = nearestOnRoute(point, remaining)
            if (match.distanceMeters <= TrimMeters) {
                // Rejoin before the cooldown expires or after a rejected reroute. Never
                // send another request just to re-display a still valid path.
                showMatched(activeTrip, match)
            } else if (activeTrip.orderId in stoppedOrders && _display.value.route == null) {
                _display.value = Display(failed = true)
            } else if (_display.value.ticket == null && !_display.value.failed) {
                observe(point, match)
                if (misses.size >= OffRouteFixes) schedule(activeTrip)
            }
        } else if (_display.value.ticket == null) {
            schedule(activeTrip)
        }
    }

    private fun observe(point: TrackingMapPoint, match: RouteMatch) {
        if (match.distanceMeters <= OffRouteMeters + RoundingMeters) {
            misses.clear()
        } else if (misses.size < OffRouteFixes && misses.all { distanceMeters(it, point) >= DistinctFixMeters }) {
            misses.add(point)
        }
    }

    private fun showMatched(activeTrip: Trip, match: RouteMatch) {
        misses.clear()
        remaining = remaining.after(match)
        val ratio = (remaining.lengthMeters() / originalLength).coerceIn(0.0, 1.0)
        _display.value = Display(route = TrackingRouteUpdate.Ready(
            activeTrip.orderId, remaining, distanceMeters?.times(ratio), durationMs?.let { (it * ratio).roundToLong() },
        ))
    }

    private fun rejoin(activeTrip: Trip): Boolean {
        if (remaining.isEmpty()) return false
        val match = nearestOnRoute(requireNotNull(latestFix).point(), remaining)
        if (match.distanceMeters > TrimMeters) return false
        showMatched(activeTrip, match)
        return true
    }

    fun begin(ticket: Ticket): Request? {
        val activeTrip = trip ?: return null
        val origin = latestFix?.point() ?: return null
        if (_display.value.ticket != ticket || inFlight != null || nowMillis() < ticket.startAt) return null
        val request = Request(ticket, origin, activeTrip.destination)
        recentPoints.clear()
        recentPoints.addLast(origin)
        inFlight = request
        lastStartedAt = nowMillis()
        attemptsByOrder[activeTrip.orderId] = attemptsByOrder.getOrDefault(activeTrip.orderId, 0) + 1
        return request
    }

    fun finish(request: Request, points: List<TrackingMapPoint>?, rateLimited: Boolean = false, retryAfterMs: Long? = null,
        distanceMeters: Double? = null, durationMs: Long? = null, failure: Failure? = null) {
        val activeTrip = trip ?: return
        if (request != inFlight || _display.value.ticket != request.ticket) return
        inFlight = null
        if (rateLimited || retryAfterMs != null || failure != null) {
            val retryable = failure == Failure.TRANSIENT
            val temporary = !rateLimited && retryAfterMs != null && temporaryRetries < 2
            if (failure == Failure.REJECTED || failure == Failure.CONTEXT_CHANGED) {
                // A rejected order or changed context must never resurrect prior geometry.
                remaining = emptyList()
            }
            if (temporary) {
                temporaryRetries++
                retryNotBefore = nowMillis() + requireNotNull(retryAfterMs).coerceIn(15_000L, 60_000L)
            }
            val retry = temporary || (!rateLimited && retryable && transientRetries.add(activeTrip.orderId))
            if (!retry && (failure != Failure.CONTEXT_CHANGED || !transientRetries.add(activeTrip.orderId))) {
                stoppedOrders.add(activeTrip.orderId)
            }
            if (rejoin(activeTrip)) return
            if (retry) schedule(activeTrip) else _display.value = Display(failed = true)
            return
        }
        if (points == null || points.size < 2 || points.any { !it.isValid } ||
            points.all { it == points.first() } || distanceMeters(points.first(), request.from) > EndpointMeters ||
            distanceMeters(points.last(), request.to) > EndpointMeters
        ) {
            remaining = emptyList()
            if (points != null) stoppedOrders.add(activeTrip.orderId)
            _display.value = Display(failed = true)
            return
        }

        temporaryRetries = 0
        retryNotBefore = 0L
        transientRetries.remove(activeTrip.orderId)
        // Only use fixes since this request started. Older misses belonged to the old path.
        misses.clear()
        for (point in recentPoints) observe(point, nearestOnRoute(point, points))
        val latestMatch = nearestOnRoute(requireNotNull(latestFix).point(), points)
        if (latestMatch.distanceMeters > TrimMeters && rejoin(activeTrip)) return
        if (misses.size >= OffRouteFixes) {
            schedule(activeTrip)
            return
        }
        this.distanceMeters = distanceMeters?.takeIf { it.isFinite() && it > 0 }
        this.durationMs = durationMs?.takeIf { it > 0 }
        originalLength = points.lengthMeters()
        remaining = points
        if (latestMatch.distanceMeters <= TrimMeters) {
            showMatched(activeTrip, latestMatch)
        } else {
            // Never draw a mismatched cached response before a subsequent fix confirms it.
            _display.value = Display()
        }
    }

    private fun schedule(activeTrip: Trip) {
        if (activeTrip.orderId in stoppedOrders ||
            attemptsByOrder.getOrDefault(activeTrip.orderId, 0) >= MaxAttemptsPerOrder
        ) {
            _display.value = Display(failed = true)
            return
        }
        // Keep geometry private while awaiting a replacement, so rejoining the
        // original path can cancel an unnecessary request without presenting stale data.
        misses.clear()
        val startAt = maxOf(nowMillis(), retryNotBefore, (lastStartedAt ?: -RequestIntervalMs) + RequestIntervalMs)
        _display.value = Display(
            route = TrackingRouteUpdate.Updating(activeTrip.orderId),
            ticket = Ticket(++nextTicketId, startAt),
        )
    }
}

private const val DistinctFixMeters = 3.0
private const val RoundingMeters = 0.000001
private const val MaxWaitingFixes = 32
private const val OffRouteFixes = 3
private const val OffRouteMeters = 45.0
private const val TrimMeters = 30.0
private const val EndpointMeters = 100.0
private const val RequestIntervalMs = 15_000L
private const val MaxAttemptsPerOrder = 10
private const val MetersPerDegree = 111_195.0

private fun TrackingLocation.point() = TrackingMapPoint(lat, lng)

private data class RouteMatch(val nextIndex: Int, val point: TrackingMapPoint, val distanceMeters: Double)

private fun nearestOnRoute(fix: TrackingMapPoint, points: List<TrackingMapPoint>): RouteMatch {
    val longitudeScale = MetersPerDegree * cos(Math.toRadians(fix.lat))
    return points.zipWithNext().mapIndexed { index, (start, end) ->
        val x = (end.lng - start.lng) * longitudeScale
        val y = (end.lat - start.lat) * MetersPerDegree
        val lengthSquared = x * x + y * y
        val fraction = if (lengthSquared == 0.0) 0.0 else
            (((fix.lng - start.lng) * longitudeScale * x + (fix.lat - start.lat) * MetersPerDegree * y) /
                lengthSquared).coerceIn(0.0, 1.0)
        val projected = TrackingMapPoint(
            start.lat + (end.lat - start.lat) * fraction,
            start.lng + (end.lng - start.lng) * fraction,
        )
        RouteMatch(index + 1, projected, distanceMeters(projected, fix))
    }.minBy { it.distanceMeters }
}

private fun List<TrackingMapPoint>.after(match: RouteMatch): List<TrackingMapPoint> {
    val tail = drop(match.nextIndex)
    return if (match.point == tail.first() && tail.size > 1) tail else listOf(match.point) + tail
}

private fun List<TrackingMapPoint>.lengthMeters(): Double =
    (1 until size).sumOf { distanceMeters(this[it - 1], this[it]) }

private fun distanceMeters(first: TrackingMapPoint, second: TrackingMapPoint): Double = hypot(
    (first.lat - second.lat) * MetersPerDegree,
    (first.lng - second.lng) * MetersPerDegree * cos(Math.toRadians(second.lat)),
)
