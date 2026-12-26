package vn.hutech.foodexpress.driver.data.location

enum class DriverGpsMode(val maxAgeMillis: Long, val maxAccuracyMeters: Float, val intervalMillis: Long) {
    BEFORE_DELIVERY(30_000L, 100f, 5_000L),
    DELIVERING(15_000L, 50f, 2_000L);

    val uploadIntervalMillis get() = if (this == DELIVERING) 2_000L else 20_000L

    companion object {
        fun forOrderStatus(status: String?) = if (status == "DELIVERING") DELIVERING else BEFORE_DELIVERY
    }
}

object DriverLocationPolicy {
    const val ACQUIRE_TIMEOUT_MS = 20_000L
    const val FIX_INTERVAL_MS = 5_000L
    const val UPLOAD_INTERVAL_MS = 20_000L
    const val DELIVERY_GRACE_MS = 120_000L
    const val HTTP_TIMEOUT_MS = 12_000L
    const val OFF_RETRY_MS = 20_000L
    const val BACKEND_ELIGIBILITY_MS = 60_000L

    fun problem(fix: DriverLocationFix, nowNanos: Long, mode: DriverGpsMode = DriverGpsMode.BEFORE_DELIVERY): DriverGpsStatus? = when {
        !fix.lat.isFinite() || !fix.lng.isFinite() || fix.lat !in -90.0..90.0 || fix.lng !in -180.0..180.0 -> DriverGpsStatus.ERROR
        fix.timeMillis <= 0 || fix.elapsedNanos <= 0 || fix.elapsedNanos > nowNanos -> DriverGpsStatus.STALE
        nowNanos - fix.elapsedNanos > mode.maxAgeMillis * 1_000_000 -> DriverGpsStatus.STALE
        fix.accuracyMeters == null || !fix.accuracyMeters.isFinite() || fix.accuracyMeters < 0 || fix.accuracyMeters > mode.maxAccuracyMeters -> DriverGpsStatus.INACCURATE
        else -> null
    }

    fun graceExceeded(nowNanos: Long, lastValidNanos: Long): Boolean =
        nowNanos >= lastValidNanos && nowNanos - lastValidNanos >= DELIVERY_GRACE_MS * 1_000_000
}

data class DriverLocationFix(
    val lat: Double, val lng: Double, val elapsedNanos: Long,
    val timeMillis: Long, val accuracyMeters: Float?,
)

enum class DriverGpsStatus { STOPPED, NO_PERMISSION, APPROXIMATE, SERVICES_OFF, WAITING, READY, STALE, INACCURATE, ERROR }

data class DriverGpsSnapshot(val status: DriverGpsStatus = DriverGpsStatus.STOPPED, val fix: DriverLocationFix? = null) {
    val message: String get() = when (status) {
        DriverGpsStatus.STOPPED -> "Vị trí sẽ được cập nhật khi bạn bật nhận đơn."
        DriverGpsStatus.NO_PERMISSION, DriverGpsStatus.APPROXIMATE -> "Vui lòng cho phép sử dụng vị trí chính xác để tiếp tục hoạt động."
        DriverGpsStatus.SERVICES_OFF -> "Dịch vụ vị trí đang tắt. Vui lòng bật lại vị trí."
        DriverGpsStatus.WAITING, DriverGpsStatus.STALE, DriverGpsStatus.INACCURATE -> "Tín hiệu định vị hơi yếu. Ứng dụng đang tự động xác minh lại."
        DriverGpsStatus.READY -> "Vị trí đã xác định."
        DriverGpsStatus.ERROR -> "Chưa cập nhật được vị trí hiện tại. Ứng dụng đang thử lại."
    }
}

/** One retained valid measurement per policy. Callback arrival order is not measurement order. */
class DriverFixSelection {
    private val best = mutableMapOf<DriverGpsMode, DriverLocationFix>()
    private var observed: DriverLocationFix? = null

    fun offer(fix: DriverLocationFix, nowNanos: Long) {
        if (observed == null || fix.elapsedNanos > observed!!.elapsedNanos) observed = fix
        for (mode in DriverGpsMode.entries) {
            if (DriverLocationPolicy.problem(fix, nowNanos, mode) != null) continue
            val previous = best[mode]
            if (previous == null || fix.elapsedNanos > previous.elapsedNanos ||
                (fix.elapsedNanos == previous.elapsedNanos && fix.accuracyMeters!! < previous.accuracyMeters!!)) best[mode] = fix
        }
    }

    fun snapshot(nowNanos: Long, mode: DriverGpsMode): DriverGpsSnapshot {
        val valid = best[mode]?.takeIf { DriverLocationPolicy.problem(it, nowNanos, mode) == null }
        if (valid != null) return DriverGpsSnapshot(DriverGpsStatus.READY, valid)
        return DriverGpsSnapshot(observed?.let { DriverLocationPolicy.problem(it, nowNanos, mode) } ?: DriverGpsStatus.WAITING)
    }

    fun clear() { best.clear(); observed = null }
}
