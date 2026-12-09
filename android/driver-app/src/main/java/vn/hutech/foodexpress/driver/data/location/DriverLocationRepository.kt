package vn.hutech.foodexpress.driver.data.location

import java.io.IOException
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton
import android.os.SystemClock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import vn.hutech.foodexpress.driver.data.auth.DriverAuthRepository

sealed interface DriverLocationResult {
    data object Recorded : DriverLocationResult
    data object AlreadyRecorded : DriverLocationResult
    data object SessionExpired : DriverLocationResult
    data class Failed(val message: String) : DriverLocationResult
}

@Singleton
class DriverLocationRepository @Inject constructor(
    private val api: DriverLocationApi,
    private val auth: DriverAuthRepository,
) {
    private val writes = Mutex()
    private var measurementSession: String? = null
    private var attemptedNanos = 0L
    private var confirmedNanos = 0L
    private var confirmedAt = 0L
    fun lastConfirmationNanos(): Long = confirmedAt.takeIf { measurementSession == auth.currentAccessToken() } ?: 0L

    suspend fun record(
        fix: DriverLocationFix,
        nowNanos: Long,
        expectedSession: String? = null,
        mode: DriverGpsMode = DriverGpsMode.BEFORE_DELIVERY,
    ): DriverLocationResult = writes.withLock {
        recordLocked(fix, nowNanos, expectedSession, mode)
    }

    private suspend fun recordLocked(fix: DriverLocationFix, nowNanos: Long, expectedSession: String?, mode: DriverGpsMode): DriverLocationResult {
        val actualNow = maxOf(nowNanos, SystemClock.elapsedRealtimeNanos())
        if (DriverLocationPolicy.problem(fix, actualNow, mode) != null) {
            return DriverLocationResult.Failed("Vị trí chưa đủ mới hoặc chính xác. Vui lòng thử lại GPS.")
        }
        val token = auth.currentAccessToken() ?: return DriverLocationResult.SessionExpired
        if (expectedSession != null && token != expectedSession) return DriverLocationResult.SessionExpired
        if (measurementSession != token) { measurementSession = token; attemptedNanos = 0L; confirmedNanos = 0L; confirmedAt = 0L }
        if (fix.elapsedNanos <= attemptedNanos) return if (fix.elapsedNanos == confirmedNanos) DriverLocationResult.AlreadyRecorded
            else DriverLocationResult.Failed("Đang chờ vị trí mới để xác minh lại kết nối.")
        attemptedNanos = fix.elapsedNanos // Never replay an uncertain measurement as a new Backend location.
        val requestStarted = actualNow
        return withTimeoutOrNull(DriverLocationPolicy.HTTP_TIMEOUT_MS) {
            val response = try {
                api.recordLocation("Bearer $token", DriverLocationRequest(fix.lat, fix.lng))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                return@withTimeoutOrNull DriverLocationResult.Failed("Chưa xác nhận được vị trí. Ứng dụng sẽ thử lại với vị trí mới khi có kết nối.")
            } catch (_: Exception) {
                return@withTimeoutOrNull DriverLocationResult.Failed("Máy chủ chưa xác nhận vị trí hợp lệ. Đang chờ vị trí mới.")
            }
            if (auth.currentAccessToken() != token) { response.errorBody()?.close(); return@withTimeoutOrNull DriverLocationResult.SessionExpired }
            if (response.code() == 201) {
                val body = response.body()
                val lat = (body?.lat as? Number)?.toDouble()
                val lng = (body?.lng as? Number)?.toDouble()
                val timeValid = try { LocalDateTime.parse(body?.recordedAt); true } catch (_: Exception) { false }
                if (lat != null && lng != null && lat.isFinite() && lng.isFinite()
                    && abs(lat - fix.lat) <= 0.0000001 && abs(lng - fix.lng) <= 0.0000001 && timeValid
                ) {
                    confirmedNanos = fix.elapsedNanos; confirmedAt = requestStarted
                    DriverLocationResult.Recorded
                } else DriverLocationResult.Failed("Máy chủ chưa xác nhận vị trí hợp lệ. Vui lòng thử lại.")
            } else {
                response.errorBody()?.close()
                when (response.code()) {
                    401 -> DriverLocationResult.SessionExpired
                    400 -> DriverLocationResult.Failed("Máy chủ không chấp nhận tọa độ. Vui lòng lấy lại GPS.")
                    403 -> DriverLocationResult.Failed("Không có quyền gửi vị trí. Vui lòng tải lại hồ sơ để xác minh quyền.")
                    404 -> DriverLocationResult.Failed("Không tìm thấy hồ sơ tài xế. Vui lòng tải lại hồ sơ.")
                    else -> DriverLocationResult.Failed("Máy chủ chưa xác nhận vị trí. Vui lòng thử lại khi có kết nối.")
                }
            }
        } ?: DriverLocationResult.Failed("Chưa nhận được xác nhận vị trí. Ứng dụng sẽ thử lại với vị trí mới.")
    }
}
