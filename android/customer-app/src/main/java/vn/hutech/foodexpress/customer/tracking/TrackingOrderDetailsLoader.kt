package vn.hutech.foodexpress.customer.tracking

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import java.math.BigDecimal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path

internal data class TrackingDetailWire(val id: Long?, val driver: TrackingDriverWire?, val deliveryAddress: String?, val totalAmount: BigDecimal?,
    val restaurant: TrackingRestaurantWire? = null, val paymentMethod: String? = null)
internal data class TrackingRestaurantWire(val name: String?, val logoUrl: String?)
internal data class TrackingDriverWire(val name: String?, val licensePlate: String?)
internal interface TrackingDetailApi {
    @GET("orders/{id}/driver-photo")
    suspend fun photo(@Path("id") id: Long, @Header("Authorization") bearer: String): okhttp3.ResponseBody
    @GET("orders/{id}")
    suspend fun read(@Path("id") id: Long, @Header("Authorization") bearer: String): TrackingDetailWire
}

@HiltViewModel
internal class TrackingOrderDetailsLoader @Inject constructor(retrofit: Retrofit) : ViewModel() {
    private val api = retrofit.create(TrackingDetailApi::class.java)
    private var job: Job? = null
    private var generation = 0L
    private var selection: Pair<Long, String?>? = null
    val state = MutableStateFlow<TrackingOrderDetails?>(null)

    fun select(orderId: Long, token: String?) {
        val expected = ++generation
        job?.cancel()
        selection = orderId to token
        state.value = null
        if (token.isNullOrBlank()) return
        job = viewModelScope.launch {
            val result = try { api.read(orderId, "Bearer $token") }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { return@launch }
            if (generation == expected && result.id == orderId) {
                val info = TrackingOrderDetails(orderId, result.driver?.name, result.driver?.licensePlate,
                    result.deliveryAddress, result.totalAmount, result.restaurant?.name, result.restaurant?.logoUrl,
                    paymentMethod = result.paymentMethod)
                state.value = info
                if (result.driver == null) return@launch
                val photo = try {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        api.photo(orderId, "Bearer $token").use { body ->
                            val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
                            android.graphics.BitmapFactory.decodeStream(body.byteStream(), null, options)
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) { null }
                if (generation == expected && photo != null) state.value = info.copy(avatar = photo)
            }
        }
    }
    fun clear() { generation++; job?.cancel(); state.value = null; selection = null }
    fun forSelection(orderId: Long, token: String?) = state.value.takeIf { selection == (orderId to token) }
}

@Composable
internal fun rememberTrackingOrderDetails(orderId: Long, tokens: StateFlow<String?>, refreshStatus: String? = null): TrackingOrderDetails? {
    val loader: TrackingOrderDetailsLoader = hiltViewModel()
    val token by tokens.collectAsStateWithLifecycle()
    val details by loader.state.collectAsStateWithLifecycle()
    LaunchedEffect(orderId, token, refreshStatus) {
        // Wait for the authorized snapshot. Loading also on the initial null status
        // duplicated the detail request and could start an unnecessary photo read.
        if (refreshStatus != null && !token.isNullOrBlank()) loader.select(orderId, token)
        else loader.clear()
    }
    DisposableEffect(loader, orderId) { onDispose { loader.clear() } }
    return details?.takeIf { !token.isNullOrBlank() && loader.forSelection(orderId, token) === it }
}
