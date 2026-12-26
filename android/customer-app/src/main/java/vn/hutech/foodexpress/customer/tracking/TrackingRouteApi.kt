package vn.hutech.foodexpress.customer.tracking

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path

internal interface TrackingRouteApi {
    @GET("orders/{orderId}/tracking/route")
    suspend fun read(@Path("orderId") orderId: Long, @Header("Authorization") bearer: String): TrackingRouteWire
}

internal data class TrackingRouteWire(val orderId: Long?, val geometry: TrackingRouteGeometry?,
    val distanceMeters: Double? = null, val durationMs: Long? = null) {
    fun pointsFor(expectedOrderId: Long): List<TrackingMapPoint>? {
        if (orderId != expectedOrderId || geometry?.type != "LineString") return null
        val coordinates = geometry.coordinates ?: return null
        if (coordinates.size < 2 || coordinates.any { it.size < 2 }) return null
        return coordinates.map { TrackingMapPoint(it[1], it[0]) }
            .takeIf { points -> points.all { it.isValid } && points.any { it != points.first() } }
    }
}
internal data class TrackingRouteGeometry(val type: String?, val coordinates: List<List<Double>>?)
