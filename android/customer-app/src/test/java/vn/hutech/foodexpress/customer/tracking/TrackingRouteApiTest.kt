package vn.hutech.foodexpress.customer.tracking

import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class TrackingRouteApiTest {
    @Test fun geoJsonKeepsLongitudeLatitudeOrderAndOrderOwnership() {
        val route = Gson().fromJson("""{"orderId":37,"geometry":{"type":"LineString","coordinates":[[106.7,10.77],[106.71,10.78]]}}""", TrackingRouteWire::class.java)
        assertEquals(listOf(TrackingMapPoint(10.77,106.7),TrackingMapPoint(10.78,106.71)),route.pointsFor(37))
        assertNull(route.pointsFor(38))
    }
    @Test fun missingInvalidOrDegenerateGeometryNeverBecomesAnInventedRoute() {
        assertNull(TrackingRouteWire(37,null).pointsFor(37))
        assertNull(TrackingRouteWire(37,TrackingRouteGeometry("Point",listOf(listOf(106.7,10.77)))).pointsFor(37))
        assertNull(TrackingRouteWire(37,TrackingRouteGeometry("LineString",listOf(listOf(106.7,10.77),listOf(106.7,10.77)))).pointsFor(37))
        assertNull(TrackingRouteWire(37,TrackingRouteGeometry("LineString",listOf(listOf(106.7,10.77),listOf(181.0,10.78)))).pointsFor(37))
    }
}
