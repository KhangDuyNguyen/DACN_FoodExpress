package vn.hutech.foodexpress.customer.tracking

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ImageRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import vn.hutech.foodexpress.customer.common.formatVnd

internal interface VietQrApi {
    @GET("orders/{id}/vietqr")
    suspend fun read(@Path("id") id: Long, @Header("Authorization") bearer: String): VietQrPayment
}

@HiltViewModel
internal class VietQrViewModel @Inject constructor(retrofit: Retrofit) : ViewModel() {
    val api: VietQrApi = retrofit.create(VietQrApi::class.java)
}

// No application bearer, redirects or automatic retries for the external image.
private val imageFetcher by lazy {
    val client = OkHttpClient.Builder().followRedirects(false).retryOnConnectionFailure(false).build()
    OkHttpNetworkFetcherFactory(callFactory = { client })
}

@Composable
internal fun VietQrCard(
    orderId: Long, code: String, total: BigDecimal, token: String, onRefresh: () -> Unit,
    model: VietQrViewModel = hiltViewModel(),
) {
    key(orderId, code, total, token) {
        var payment by remember { mutableStateOf<VietQrPayment?>(null) }
        var error by remember { mutableStateOf(false) }
        var deadline by remember { mutableLongStateOf(0L) }
        var remaining by remember { mutableLongStateOf(0L) }
        val owner = LocalLifecycleOwner.current
        val refresh by rememberUpdatedState(onRefresh)
        var attempt by remember { mutableIntStateOf(0) }
        LaunchedEffect(owner, attempt) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                payment = null
                error = false
                val stopAt = SystemClock.elapsedRealtime() + 18 * 60_000L
                while (isActive) {
                    if (SystemClock.elapsedRealtime() >= stopAt) {
                        payment = null
                        error = true
                        break
                    }
                    val start = SystemClock.elapsedRealtime()
                    val snapshot = try {
                        model.api.read(orderId, "Bearer $token")
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                    if (!isActive) break
                    if (snapshot == null || !snapshot.matches(orderId, code, total)) {
                        payment = null
                        error = true
                        break
                    }
                    if (snapshot.orderStatus != "PENDING_PAYMENT") {
                        payment = null
                        if (snapshot.orderStatus in setOf("PLACED", "ACCEPTED", "PREPARING", "READY_FOR_PICKUP", "DELIVERING", "DELIVERED", "CANCELLED")) refresh()
                        else error = true
                        break
                    }
                    deadline = start + (snapshot.remainingSeconds ?: 0).coerceIn(0L, 900L) * 1000
                    remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0) / 1000
                    payment = snapshot
                    delay(3_000)
                }
            }
        }
        LaunchedEffect(owner, deadline) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0) / 1000
                    if (remaining == 0L) break
                    delay(500)
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("VietQR · SePay Test Mode", fontWeight = FontWeight.Bold)
                Text("Chỉ mô phỏng giao dịch trên SePay. Không chuyển tiền thật.", color = TrackingColors.OrangeText)
                val data = payment
                when {
                    error -> {
                        Text("Chưa xác minh được thanh toán. Nếu đã gửi giao dịch, đừng gửi lại.")
                        TextButton(onClick = { attempt++ }) { Text("Kiểm tra lại") }
                    }
                    data == null -> Text("Đang kiểm tra thanh toán…")
                    remaining <= 0 -> Text("Đã hết giờ. Đang chờ máy chủ cập nhật trạng thái đơn.")
                    (data.heldAmount?.signum() ?: 0) > 0 -> Text("Có giao dịch chưa khớp. Liên hệ hỗ trợ trước khi thử lại.")
                    else -> {
                        Text("Còn " + remaining / 60 + ":" + (remaining % 60).toString().padStart(2, '0'))
                        val url = data.safeImage()
                        if (url != null) {
                            val context = LocalContext.current
                            val request = remember(context, url) {
                                ImageRequest.Builder(context).data(url).fetcherFactory(imageFetcher)
                                    .diskCachePolicy(CachePolicy.DISABLED).memoryCachePolicy(CachePolicy.DISABLED).build()
                            }
                            var failed by remember(url) { mutableStateOf(false) }
                            if (failed) Text("Không tải được ảnh QR. Dùng thông tin bên dưới để mô phỏng.")
                            else AsyncImage(request, "Mã VietQR thử nghiệm", Modifier.size(220.dp).align(Alignment.CenterHorizontally),
                                onError = { failed = true })
                            SelectionContainer {
                                Column {
                                    Text("Ngân hàng: ${data.bank} · ${data.accountNumber}")
                                    Text("Chủ tài khoản: ${data.accountName}")
                                    Text("Số tiền: ${formatVnd(total)}", fontWeight = FontWeight.Bold)
                                    Text("Nội dung: $code", fontWeight = FontWeight.Bold)
                                }
                            }
                        } else Text("Không xác minh được thông tin mã QR. Vui lòng liên hệ hỗ trợ.")
                    }
                }
            }
        }
    }
}
