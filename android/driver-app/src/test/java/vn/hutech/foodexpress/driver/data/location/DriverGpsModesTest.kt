package vn.hutech.foodexpress.driver.data.location

import org.junit.Assert.*
import org.junit.After
import org.junit.Test

class DriverGpsModesTest {
    private val now = 1_000_000_000_000L
    private fun fix(ageMs: Long = 0, accuracy: Float = 20f) =
        DriverLocationFix(10.0, 106.0, now - ageMs * 1_000_000, 1_700_000_000_000L - ageMs, accuracy)
    @After fun cleanup() { DriverLocationRuntime.clear(); DriverLocationRuntime.decisionPending(1, false) }

    @Test fun beforeDeliveryBoundaries() {
        assertNull(DriverLocationPolicy.problem(fix(30_000, 100f), now))
        assertEquals(DriverGpsStatus.STALE, DriverLocationPolicy.problem(fix(30_001), now))
        assertEquals(DriverGpsStatus.INACCURATE, DriverLocationPolicy.problem(fix(0, 100.01f), now))
        assertEquals(5_000L, DriverGpsMode.BEFORE_DELIVERY.intervalMillis)
    }
    @Test fun deliveringBoundaries() {
        assertNull(DriverLocationPolicy.problem(fix(15_000, 50f), now, DriverGpsMode.DELIVERING))
        assertEquals(DriverGpsStatus.STALE, DriverLocationPolicy.problem(fix(15_001), now, DriverGpsMode.DELIVERING))
        assertEquals(DriverGpsStatus.INACCURATE, DriverLocationPolicy.problem(fix(0, 50.01f), now, DriverGpsMode.DELIVERING))
        assertEquals(2_000L, DriverGpsMode.DELIVERING.intervalMillis)
    }
    @Test fun stationaryNewMeasurementIsAccepted() {
        val s = DriverFixSelection(); val first = fix(5_000); val next = fix()
        s.offer(first, now); s.offer(next, now)
        assertEquals(first.lat, next.lat, 0.0); assertEquals(next, s.snapshot(now, DriverGpsMode.BEFORE_DELIVERY).fix)
    }
    @Test fun invalidCallbackCannotReplaceValidMeasurement() {
        val s=DriverFixSelection();val good=fix(1_000)
        s.offer(good,now);s.offer(fix(0,150f),now)
        assertEquals(good,s.snapshot(now,DriverGpsMode.BEFORE_DELIVERY).fix)
        assertEquals(good,s.snapshot(now,DriverGpsMode.DELIVERING).fix)
        s.offer(fix().copy(lat=Double.NaN),now)
        assertEquals(good,s.snapshot(now,DriverGpsMode.BEFORE_DELIVERY).fix)
    }
    @Test fun expiredGoodPointIsNeverReused() {
        val s=DriverFixSelection();s.offer(fix(),now)
        assertNull(s.snapshot(now+30_000_000_001L,DriverGpsMode.BEFORE_DELIVERY).fix)
        assertNull(s.snapshot(now+15_000_000_001L,DriverGpsMode.DELIVERING).fix)
    }
    @Test fun lateCallbackCannotMoveBackwards() {
        val s=DriverFixSelection();val recent=fix();s.offer(recent,now);s.offer(fix(3_000).copy(lat=11.0),now)
        assertEquals(recent,s.snapshot(now,DriverGpsMode.BEFORE_DELIVERY).fix)
    }
    @Test fun modesRetainIndependentValidCandidates() {
        val s=DriverFixSelection();val accurate=fix(2_000,40f);val newer=fix(0,90f)
        s.offer(accurate,now);s.offer(newer,now)
        assertEquals(newer,s.snapshot(now,DriverGpsMode.BEFORE_DELIVERY).fix)
        assertEquals(accurate,s.snapshot(now,DriverGpsMode.DELIVERING).fix)
        assertNull(s.snapshot(now+14_000_000_000L,DriverGpsMode.DELIVERING).fix)
        assertEquals(newer,s.snapshot(now+14_000_000_000L,DriverGpsMode.BEFORE_DELIVERY).fix)
    }
    @Test fun onlyActualDeliveringUsesStrictMode() {
        for(status in listOf(null,"PLACED","PREPARING","READY_FOR_PICKUP","DELIVERED"))
            assertEquals(DriverGpsMode.BEFORE_DELIVERY,DriverGpsMode.forOrderStatus(status))
        assertEquals(DriverGpsMode.DELIVERING,DriverGpsMode.forOrderStatus("DELIVERING"))
    }
    @Test fun graceIsNotRealtimeFixAge() {
        assertFalse(DriverLocationPolicy.graceExceeded(now+119_999_000_000L,now))
        assertTrue(DriverLocationPolicy.graceExceeded(now+120_000_000_000L,now))
        assertEquals(DriverGpsStatus.STALE,DriverLocationPolicy.problem(fix(),now+16_000_000_000L,DriverGpsMode.DELIVERING))
        val fresh=fix().copy(elapsedNanos=now+120_000_000_000L)
        assertFalse(DriverLocationPolicy.graceExceeded(fresh.elapsedNanos,fresh.elapsedNanos))
    }
    @Test fun measurementTimeIsNeverRewritten() {
        val s=DriverFixSelection();val original=fix(20_000);s.offer(original,now)
        assertEquals(original.elapsedNanos,s.snapshot(now,DriverGpsMode.BEFORE_DELIVERY).fix!!.elapsedNanos)
        assertNull(s.snapshot(now+11_000_000_000L,DriverGpsMode.BEFORE_DELIVERY).fix)
    }
    @Test fun invalidClockAndAccuracyAreRejected() {
        for(p in listOf(fix().copy(elapsedNanos=now+1),fix().copy(timeMillis=0),fix().copy(elapsedNanos=0)))
            assertEquals(DriverGpsStatus.STALE,DriverLocationPolicy.problem(p,now))
        for(a in listOf(Float.NaN,Float.POSITIVE_INFINITY,-1f))assertEquals(DriverGpsStatus.INACCURATE,DriverLocationPolicy.problem(fix(0,a),now))
    }
    @Test fun serviceLeaseRejectsOtherAccountOrChangedSession() {
        var token: String?="session-a";DriverLocationRuntime.bind(1,"session-a"){token}
        assertNotNull(DriverLocationRuntime.current(1));assertNull(DriverLocationRuntime.current(2))
        token="session-b";assertNull(DriverLocationRuntime.current(1))
        token=null;assertNull(DriverLocationRuntime.current(1))
    }
    @Test fun stopAndPendingDecisionAreOwnerScoped() {
        DriverLocationRuntime.bind(1,"a"){"a"};DriverLocationRuntime.decisionPending(1,true)
        assertTrue(DriverLocationRuntime.hasPendingDecision(1));assertFalse(DriverLocationRuntime.hasPendingDecision(2))
        DriverLocationRuntime.requestStop(2);assertNotNull(DriverLocationRuntime.current(1))
        DriverLocationRuntime.requestStop(1);assertNull(DriverLocationRuntime.current(1))
    }
}
