package vn.hutech.foodexpress.driver.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

// Shared by foreground acquisition and the single running location service.
@Singleton
class DriverForegroundLocationSource @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var requested = false
    private var intervalMillis = DriverLocationPolicy.FIX_INTERVAL_MS
    private var listening = false
    private var registeredProviders = emptySet<String>()
    private val selection = DriverFixSelection()
    private var mode = DriverGpsMode.BEFORE_DELIVERY
    @Suppress("OVERRIDE_DEPRECATION")
    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!requested) return
            selection.offer(DriverLocationFix(location.latitude, location.longitude, location.elapsedRealtimeNanos,
                location.time, location.accuracy.takeIf { location.hasAccuracy() }), nowNanos())
        }
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
        @Deprecated("Required on API 26")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    fun nowNanos(): Long = SystemClock.elapsedRealtimeNanos()

    fun start(nextMode: DriverGpsMode = DriverGpsMode.BEFORE_DELIVERY): DriverGpsSnapshot {
        mode = nextMode
        if (intervalMillis != nextMode.intervalMillis) {
            removeListeners()
            intervalMillis = nextMode.intervalMillis
        }
        requested = true
        return refresh()
    }

    fun stop() {
        requested = false
        removeListeners()
        selection.clear()
    }

    fun refresh(): DriverGpsSnapshot {
        if (!requested) return DriverGpsSnapshot()
        val precise = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!precise) {
            removeListeners(); selection.clear()
            return DriverGpsSnapshot(if (coarse) DriverGpsStatus.APPROXIMATE else DriverGpsStatus.NO_PERMISSION)
        }
        return try {
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { manager.allProviders.contains(it) && manager.isProviderEnabled(it) }
            val enabled = if (Build.VERSION.SDK_INT >= 28) manager.isLocationEnabled else providers.isNotEmpty()
            if (!enabled || providers.isEmpty()) {
                removeListeners(); selection.clear()
                DriverGpsSnapshot(DriverGpsStatus.SERVICES_OFF)
            } else {
                if (!listening || providers.toSet() != registeredProviders) {
                    removeListeners()
                    providers.forEach { manager.requestLocationUpdates(it, intervalMillis, 0f, listener, Looper.getMainLooper()) }
                    listening = true
                    registeredProviders = providers.toSet()
                }
                selection.snapshot(nowNanos(), mode)
            }
        } catch (_: SecurityException) {
            removeListeners(); selection.clear()
            DriverGpsSnapshot(DriverGpsStatus.NO_PERMISSION)
        } catch (_: Exception) {
            removeListeners()
            DriverGpsSnapshot(DriverGpsStatus.ERROR)
        }
    }

    private fun removeListeners() {
        try { manager.removeUpdates(listener) } catch (_: Exception) { /* Permission may have been revoked. */ }
        listening = false
        registeredProviders = emptySet()
    }
}
