package vn.hutech.foodexpress.customer.tracking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class TrackingRoutePlannerTest {
    private var now = 0L
    private val planner = TrackingRoutePlanner { now }
    private val start = TrackingMapPoint(10.7744, 106.7010)
    private val mid = TrackingMapPoint(10.7754, 106.7020)
    private val destination = TrackingMapPoint(10.7772, 106.7050)
    private val route = listOf(start, mid, destination)
    private val detour = (0..3).map { TrackingMapPoint(10.7744 + it * 0.0001, 106.703 + it * 0.0001) }

    @Test
    fun forwardFixTrimsExistingGeometryWithoutARequestOrBacktracking() {
        loadInitialRoute()
        planner.update(state(mid))
        val remaining = listOf(mid, destination)
        assertEquals(remaining, readyPoints())
        assertNull(planner.display.value.ticket)
        planner.update(state(TrackingMapPoint(10.77539, 106.70199)))
        assertEquals(remaining, readyPoints())
    }

    @Test
    fun onlyConsecutiveOffRouteFixesQueueARateLimitedRequest() {
        loadInitialRoute()
        planner.update(state(detour[0]))
        assertEquals(route, readyPoints())
        planner.update(state(mid))

        val first = state(detour[0])
        planner.update(first)
        planner.update(first)
        planner.update(state(detour[1]))
        assertNull(planner.display.value.ticket)

        planner.update(state(detour[2]))
        val ticket = requireNotNull(planner.display.value.ticket)
        assertTrue(planner.display.value.route is TrackingRouteUpdate.Updating)
        assertEquals(15_000L, ticket.startAt)
        assertNull(planner.begin(ticket))
        planner.update(state(detour[3]))
        now = ticket.startAt
        assertEquals(detour[3], planner.begin(ticket)?.from)
    }

    @Test
    fun disconnectDropsTheRouteAndAnOlderResponseCannotOverwriteAReplacement() {
        planner.update(state(start))
        val old = begin()
        planner.update(state(start).copy(connection = TrackingConnection.Disconnected))
        assertNull(planner.display.value.route)
        assertNull(planner.display.value.ticket)

        planner.update(state(detour[0]))
        val replacement = begin()
        val replacementPoints = listOf(detour[0], destination)
        planner.finish(replacement, replacementPoints)
        planner.finish(old, route)
        assertEquals(replacementPoints, readyPoints())
    }

    @Test
    fun threeNewOffRouteFixesDuringARequestKeepObsoleteGeometryHidden() {
        planner.update(state(start))
        val old = begin()
        detour.take(3).forEach { planner.update(state(it)) }
        planner.finish(old, route)
        assertTrue(planner.display.value.route is TrackingRouteUpdate.Updating)
        assertNotEquals(old.ticket, planner.display.value.ticket)
        assertEquals(detour[2], begin().from)
    }

    @Test
    fun missingPointsAndFailedOrInvalidResponsesDoNotShowARoute() {
        planner.update(state(start).copy(deliveryPoint = null))
        assertNull(planner.display.value.ticket)
        planner.update(state(start))
        val failing = begin()
        planner.finish(failing, null)
        assertTrue(planner.display.value.failed)
        assertNull(planner.display.value.route)

        planner.clear()
        planner.update(state(start))
        planner.finish(begin(), listOf(mid, mid))
        assertTrue(planner.display.value.failed)
        assertNull(planner.display.value.route)
    }

    @Test
    fun serverRateLimitStopsRouteRequestsAcrossReconnectButKeepsGpsStateIndependent() {
        planner.update(state(start))
        planner.finish(begin(), null, rateLimited = true)
        planner.update(state(mid))
        assertTrue(planner.display.value.failed)
        assertNull(planner.display.value.ticket)
        planner.update(state(mid).copy(connection = TrackingConnection.Disconnected))
        planner.update(state(destination))
        assertNull(planner.display.value.ticket)
        assertTrue(planner.display.value.failed)
        planner.update(state(start).copy(orderId = 2))
        assertTrue(planner.display.value.ticket != null)
    }

    @Test
    fun unsuccessfulRequestsStopAtTenPerOrderWithoutResetOnClear() {
        repeat(10) { index ->
            planner.update(state(TrackingMapPoint(start.lat + index * 0.00001, start.lng)))
            planner.finish(begin(), null)
        }
        planner.clear()
        planner.update(state(destination))
        assertTrue(planner.display.value.failed)
        assertNull(planner.display.value.ticket)
    }

    @Test fun temporaryCooldownRecoversButExhaustedStillStops() {
        planner.update(state(start))
        planner.finish(begin(), null, retryAfterMs = 20_000L)
        val ticket = requireNotNull(planner.display.value.ticket)
        assertEquals(20_000L, ticket.startAt)
        assertNull(planner.begin(ticket))
        now = ticket.startAt
        planner.finish(requireNotNull(planner.begin(ticket)), route, distanceMeters = 1000.0, durationMs = 120_000L)
        val ready = planner.display.value.route as TrackingRouteUpdate.Ready
        assertEquals(1000.0, ready.distanceMeters!!, 0.0)
        assertEquals(120_000L, ready.durationMs)
    }

    @Test fun temporary429RetriesAreBoundedWithoutGpsLoop() {
        planner.update(state(start))
        repeat(3) { planner.finish(begin(), null, retryAfterMs = 15_000L) }
        planner.update(state(mid))
        assertNull(planner.display.value.ticket)
        assertTrue(planner.display.value.failed)
    }

    @Test
    fun stationaryAndJitteringFixesDoNotConsumeReroutes() {
        loadInitialRoute()
        val stopped = state(detour[0])
        repeat(30) { index ->
            val location = requireNotNull(stopped.latestLocation)
            planner.update(stopped.copy(latestLocation = location.copy(
                lat = location.lat + (index % 2) * 0.00001,
                recordedAt = location.recordedAt.plusSeconds(index.toLong()),
            )))
        }
        assertNull(planner.display.value.ticket)
        assertEquals(route, readyPoints())
    }

    @Test
    fun rejoinBeforeCooldownCancelsTicketAndTrimsRemainingMetrics() {
        planner.update(state(start))
        planner.finish(begin(), route, distanceMeters = 1000.0, durationMs = 120_000L)
        detour.take(3).forEach { planner.update(state(it)) }
        val pending = requireNotNull(planner.display.value.ticket)
        planner.update(state(mid))
        val ready = planner.display.value.route as TrackingRouteUpdate.Ready
        assertEquals(listOf(mid, destination), ready.points)
        assertTrue(requireNotNull(ready.distanceMeters) in 650.0..750.0)
        assertEquals(ready.distanceMeters!! * 120, ready.durationMs!!.toDouble(), 1.0)
        now = pending.startAt
        assertNull(planner.begin(pending))
    }

    @Test
    fun exhaustedOrderOnlyRecoversAConfirmedRejoinAndNeverCallsAgain() {
        loadInitialRoute()
        detour.take(3).forEach { planner.update(state(it)) }
        planner.finish(begin(), null, rateLimited = true)
        planner.update(state(detour[3]))
        assertNull(planner.display.value.route)
        planner.update(state(mid))
        assertEquals(listOf(mid, destination), readyPoints())
        detour.take(3).forEach { planner.update(state(it)) }
        assertNull(planner.display.value.ticket)
        assertNull(planner.display.value.route)
        assertTrue(planner.display.value.failed)
    }

    @Test
    fun transientTimeoutRetriesOnceAndTerminalClearsRecoveredGeometry() {
        loadInitialRoute()
        detour.take(3).forEach { planner.update(state(it)) }
        planner.finish(begin(), null, failure = TrackingRoutePlanner.Failure.TRANSIENT)
        val retry = requireNotNull(planner.display.value.ticket)
        assertEquals(now + 15_000L, retry.startAt)
        planner.finish(begin(), null, failure = TrackingRoutePlanner.Failure.TRANSIENT)
        assertNull(planner.display.value.ticket)
        planner.update(state(mid))
        assertEquals(listOf(mid, destination), readyPoints())
        planner.update(state(start).copy(status = "DELIVERED"))
        assertNull(planner.display.value.route)
    }

    @Test
    fun authorizationFailureClearsLastConfirmedPath() {
        loadInitialRoute()
        detour.take(3).forEach { planner.update(state(it)) }
        planner.finish(begin(), null, failure = TrackingRoutePlanner.Failure.REJECTED)
        planner.update(state(mid))
        assertNull(planner.display.value.ticket)
        assertNull(planner.display.value.route)
    }

    @Test
    fun inFlightRejectedRerouteCanRecoverCurrentConfirmedPosition() {
        loadInitialRoute()
        detour.take(3).forEach { planner.update(state(it)) }
        val request = begin()
        planner.update(state(mid))
        planner.finish(request, null, failure = TrackingRoutePlanner.Failure.UNAVAILABLE)
        assertEquals(listOf(mid, destination), readyPoints())
    }

    @Test
    fun providerReplacementReplacesHiddenRouteAndUpdatesMetrics() {
        loadInitialRoute()
        detour.take(3).forEach { planner.update(state(it)) }
        val request = begin()
        val next = listOf(request.from, detour.last(), destination)
        planner.finish(request, next, distanceMeters = 700.0, durationMs = 80_000L)
        assertEquals(next, readyPoints())
        val ready = planner.display.value.route as TrackingRouteUpdate.Ready
        assertEquals(700.0, ready.distanceMeters!!, 0.0)
        assertEquals(80_000L, ready.durationMs)
        planner.update(state(detour.last()).copy(expiredFix = true))
        assertNull(planner.display.value.route)
    }

    @Test
    fun limitedRouteSurvivesSilencePrivatelyButNeverSurvivesTerminal() {
        loadInitialRoute()
        detour.take(3).forEach { planner.update(state(it)) }
        planner.finish(begin(), null, rateLimited = true)
        planner.update(state(mid).copy(expiredFix = true))
        assertNull(planner.display.value.route)
        planner.update(state(mid).copy(connection = TrackingConnection.Disconnected))
        assertNull(planner.display.value.route)
        planner.update(state(mid))
        assertEquals(listOf(mid, destination), readyPoints())
        assertNull(planner.display.value.ticket)
        planner.update(state(mid).copy(status = "DELIVERED"))
        planner.update(state(mid))
        assertNull(planner.display.value.route)
        assertNull(planner.display.value.ticket)
    }

    @Test
    fun expiredThenReconnectedTimeoutRestoresOnlyRematchedGeometry() {
        loadInitialRoute()
        planner.update(state(start).copy(expiredFix = true))
        planner.update(state(start).copy(connection = TrackingConnection.Disconnected))
        assertNull(planner.display.value.route)
        planner.update(state(mid))
        planner.finish(begin(), null, failure = TrackingRoutePlanner.Failure.TRANSIENT)
        assertEquals(listOf(mid, destination), readyPoints())
        assertNull(planner.display.value.ticket)
    }

    @Test
    fun expiredThenRejectedNeverRestoresGeometry() {
        loadInitialRoute()
        planner.update(state(start).copy(expiredFix = true))
        planner.update(state(mid))
        planner.finish(begin(), null, failure = TrackingRoutePlanner.Failure.REJECTED)
        planner.update(state(destination))
        assertNull(planner.display.value.route)
        assertNull(planner.display.value.ticket)
    }

    @Test
    fun temporarySnapshotFailureHidesGeometryUntilAuthorizedRefreshAndRematch() {
        loadInitialRoute()
        planner.update(state(start).copy(connection = TrackingConnection.Disconnected))
        planner.update(state(mid).copy(problem = TrackingProblem.Unavailable))
        assertNull(planner.display.value.route)
        assertNull(planner.display.value.ticket)
        planner.update(state(mid))
        planner.finish(begin(), null, rateLimited = true)
        assertEquals(listOf(mid, destination), readyPoints())
        planner.update(state(mid).copy(problem = TrackingProblem.AccessDenied))
        planner.update(state(mid))
        assertNull(planner.display.value.route)
        assertNull(planner.display.value.ticket)
    }

    private fun loadInitialRoute() {
        planner.update(state(start))
        planner.finish(begin(), route)
        assertEquals(route, readyPoints())
    }

    private fun begin(): TrackingRoutePlanner.Request {
        val ticket = requireNotNull(planner.display.value.ticket)
        now = ticket.startAt
        return requireNotNull(planner.begin(ticket))
    }

    private fun readyPoints() = (planner.display.value.route as TrackingRouteUpdate.Ready).points

    private fun state(point: TrackingMapPoint) = OrderTrackingState(
        orderId = 1,
        status = "DELIVERING",
        latestLocation = TrackingLocation(point.lat, point.lng, LocalDateTime.of(2026, 11, 19, 17, 40)),
        connection = TrackingConnection.Connected,
        deliveryPoint = destination,
    )
}
