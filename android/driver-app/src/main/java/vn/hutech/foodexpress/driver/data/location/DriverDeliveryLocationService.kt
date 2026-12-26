package vn.hutech.foodexpress.driver.data.location

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import vn.hutech.foodexpress.driver.MainActivity
import vn.hutech.foodexpress.driver.data.auth.DriverAuthRepository
import vn.hutech.foodexpress.driver.data.order.CurrentOrderResult
import vn.hutech.foodexpress.driver.data.order.DriverCurrentOrderSource
import vn.hutech.foodexpress.driver.data.profile.DriverProfile
import vn.hutech.foodexpress.driver.data.profile.DriverProfileRepository
import vn.hutech.foodexpress.driver.data.profile.DriverProfileResult
import vn.hutech.foodexpress.driver.data.offer.DriverOfferRepository
import vn.hutech.foodexpress.driver.data.offer.OffersResult
import vn.hutech.foodexpress.driver.notification.DriverNotificationRuntime
import vn.hutech.foodexpress.core.notification.InboxSystemNotifications
import javax.inject.Inject

/** Single GPS owner from confirmed Online until manual Offline/logout/restriction. */
@AndroidEntryPoint
class DriverDeliveryLocationService : Service() {
    @Inject lateinit var auth: DriverAuthRepository
    @Inject lateinit var orders: DriverCurrentOrderSource
    @Inject lateinit var profiles: DriverProfileRepository
    @Inject lateinit var gps: DriverForegroundLocationSource
    @Inject lateinit var locations: DriverLocationRepository
    @Inject lateinit var offers: DriverOfferRepository
    @Inject internal lateinit var notifications: DriverNotificationRuntime
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tracking: Job? = null
    private var owner: Long? = null
    private var orderStatus: String? = null
    private var orderKnown = false
    private var commandGeneration = 0L
    private var notificationKey = ""
    private var strongWarning = false
    private var terminal: DriverLocationRuntimeState? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getLongExtra(OwnerId, 0L) ?: 0L
        val token = auth.currentAccessToken()
        if (id <= 0 || token == null || auth.currentOwnerId() != id || !canReadGps(this)) {
            stopSelf(); return START_NOT_STICKY
        }
        if (owner == id && tracking?.isActive == true && DriverLocationRuntime.current(id) != null) return START_NOT_STICKY
        val command = ++commandGeneration
        tracking?.cancel(); owner = id; terminal = null; orderKnown = false; orderStatus = null
        notificationKey = ""; strongWarning = false
        DriverLocationRuntime.bind(id, token, auth::currentAccessToken)
        try {
            ServiceCompat.startForeground(this, NotificationId, trackingNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } catch (_: SecurityException) { stopSelf(); return START_NOT_STICKY }
        isTracking = true
        tracking = scope.launch {
            try { track(id, token) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* No implicit Online/Offline/order write on a service failure. */ }
            finally { if (command == commandGeneration) stopSelf() }
        }
        return START_NOT_STICKY
    }

    private suspend fun track(id: Long, token: String) {
        var mode = DriverGpsMode.BEFORE_DELIVERY
        var profile: DriverProfile? = null
        var verifiedOrder = false
        var profileVerified = false
        var nextVerify = 0L
        var nextProfile = 0L
        var nextOffers = 0L
        var nextUpload = locations.lastConfirmationNanos().takeIf { it > 0 }?.plus(DriverLocationPolicy.UPLOAD_INTERVAL_MS * 1_000_000) ?: 0L
        var lastAttemptedMeasurement = 0L
        var lastValid = gps.nowNanos()
        var previousMode = mode
        var networkIssue = false
        fun owned() = auth.currentAccessToken() == token && auth.currentOwnerId() == id && DriverLocationRuntime.current(id) != null
        while (owned()) {
            val now = gps.nowNanos()
            val pendingFix = gps.refresh().fix
            val uploadDue = now >= nextUpload && pendingFix != null && pendingFix.elapsedNanos > lastAttemptedMeasurement
            if (now >= nextVerify || uploadDue) {
                val current = orders.load()
                if (!owned()) return
                when (current) {
                    CurrentOrderResult.SessionExpired -> {
                        terminal = DriverLocationRuntimeState(id, running = false, sessionExpired = true); return
                    }
                    is CurrentOrderResult.Loaded -> {
                        orderKnown = true; orderStatus = current.order?.status
                        mode = DriverGpsMode.forOrderStatus(orderStatus)
                        verifiedOrder = true; networkIssue = false
                    }
                    is CurrentOrderResult.Failed -> { verifiedOrder = false; networkIssue = true }
                }
                nextVerify = gps.nowNanos() + (if (mode == DriverGpsMode.DELIVERING) 2_000L else 5_000L) * 1_000_000
            }
            if (now >= nextProfile) {
                when (val loaded = profiles.getProfile()) {
                    DriverProfileResult.SessionExpired -> {
                        terminal = DriverLocationRuntimeState(id, running = false, sessionExpired = true); return
                    }
                    is DriverProfileResult.Loaded -> {
                        if (!owned()) return
                        profile = loaded.profile; profileVerified = true
                        if (profile.status != "APPROVED" || profile.isOnline != true) {
                            terminal = DriverLocationRuntimeState(id, running = false, profile = profile); return
                        }
                    }
                    is DriverProfileResult.Failed -> { profileVerified = false; networkIssue = true }
                }
                nextProfile = gps.nowNanos() + 10_000_000_000L
            }
            if (!owned()) return
            if (mode != previousMode) { lastValid = gps.nowNanos(); previousMode = mode; nextUpload = 0L }
            val snapshot = gps.start(mode)
            val tick = gps.nowNanos()
            if (snapshot.status == DriverGpsStatus.READY) lastValid = snapshot.fix!!.elapsedNanos
            val fix = snapshot.fix
            if (verifiedOrder && profileVerified && profile?.isOnline == true && snapshot.status == DriverGpsStatus.READY && fix != null && fix.elapsedNanos > lastAttemptedMeasurement && tick >= nextUpload) {
                lastAttemptedMeasurement = fix.elapsedNanos
                val response = locations.record(fix, tick, token, mode)
                if (!owned()) return
                when (response) {
                    DriverLocationResult.SessionExpired -> {
                        terminal = DriverLocationRuntimeState(id, running = false, sessionExpired = true); return
                    }
                    DriverLocationResult.Recorded -> { networkIssue = false; nextUpload = gps.nowNanos() + mode.uploadIntervalMillis * 1_000_000 }
                    DriverLocationResult.AlreadyRecorded -> Unit
                    is DriverLocationResult.Failed -> { networkIssue = true; nextUpload = gps.nowNanos() + 2_000_000_000L }
                }
            }
            // UI polling owns foreground; service owns background. Never sends accept/reject.
            if (!notifications.foreground && verifiedOrder && profileVerified && orderStatus == null && profile?.isOnline == true && !DriverLocationRuntime.hasPendingDecision(id)) {
                if (tick >= nextOffers) {
                    when (val loaded = offers.load()) {
                        OffersResult.SessionExpired -> {
                            terminal = DriverLocationRuntimeState(id, running = false, sessionExpired = true); return
                        }
                        is OffersResult.Loaded -> {
                            if (!owned()) return
                            try { notifications.syncBackgroundOffers(loaded, token) }
                            catch (cancelled: CancellationException) { throw cancelled }
                            catch (_: Exception) { networkIssue = true }
                        }
                        is OffersResult.Failed -> { networkIssue = true }
                    }
                    nextOffers = gps.nowNanos() + 4_000_000_000L
                }
            } else if (orderStatus != null || DriverLocationRuntime.hasPendingDecision(id)) notifications.cancelOfferNotifications()
            if (!owned()) return
            DriverLocationRuntime.publish(DriverLocationRuntimeState(id, mode = mode, gps = snapshot, profile = profile,
                networkIssue = networkIssue || !verifiedOrder || !profileVerified, deliveryGraceExceeded = mode == DriverGpsMode.DELIVERING && snapshot.status != DriverGpsStatus.READY && DriverLocationPolicy.graceExceeded(gps.nowNanos(), lastValid),
                lastUploadConfirmedNanos = locations.lastConfirmationNanos(), alertsAvailable = InboxSystemNotifications.canPost(this)))
            strongWarning = mode == DriverGpsMode.DELIVERING && snapshot.status != DriverGpsStatus.READY && DriverLocationPolicy.graceExceeded(gps.nowNanos(), lastValid)
            val key = "$orderKnown:$orderStatus:$strongWarning"
            if (notificationKey != key && InboxSystemNotifications.canPost(this)) {
                getSystemService(NotificationManager::class.java).notify(NotificationId, trackingNotification())
                // Permission may be granted after the initial Online/service start.
                // Only commit the displayed revision after a notification was actually posted.
                notificationKey = key
            }
            delay(250)
        }
    }

    override fun onDestroy() {
        commandGeneration++; isTracking = false; scope.cancel(); gps.stop(); notifications.cancelOfferNotifications()
        val end = terminal
        if (end != null && DriverLocationRuntime.current(end.ownerId) != null) DriverLocationRuntime.publish(end)
        else DriverLocationRuntime.clear()
        stopForeground(STOP_FOREGROUND_REMOVE); super.onDestroy()
    }

    private fun trackingNotification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(Channel, "Hoạt động tài xế", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val title = when {
            !orderKnown -> "Food Express — Đang xác minh trạng thái"
            orderStatus == "DELIVERING" -> "Food Express — Đang giao hàng"
            orderStatus != null -> "Food Express — Đang thực hiện đơn hàng"
            else -> "Food Express — Đang chờ đơn hàng"
        }
        return Notification.Builder(this, Channel).setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(title).setContentText(if (strongWarning) "Chưa cập nhật được vị trí trong hơn 2 phút. Vui lòng kiểm tra định vị." else "Ứng dụng đang cập nhật vị trí và lời mời nhận đơn.")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).build()
    }

    companion object {
        private const val Channel = "driver-delivery-location"
        private const val OwnerId = "ownerId"
        private const val NotificationId = 61
        @Volatile internal var isTracking = false
            private set
        internal fun canReadGps(context: Context) = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        internal fun start(context: Context, ownerId: Long) {
            if (!canReadGps(context)) return
            try { ContextCompat.startForegroundService(context, Intent(context, DriverDeliveryLocationService::class.java).putExtra(OwnerId, ownerId)) }
            catch (_: IllegalStateException) { Log.w("DriverLocation", "Open Driver App to resume location service") }
            catch (_: SecurityException) { Log.w("DriverLocation", "Precise location permission required") }
        }
        internal fun stop(context: Context) { context.stopService(Intent(context, DriverDeliveryLocationService::class.java)) }
    }
}
