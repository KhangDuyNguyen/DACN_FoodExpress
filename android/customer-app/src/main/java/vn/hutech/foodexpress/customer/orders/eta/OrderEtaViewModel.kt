package vn.hutech.foodexpress.customer.orders.eta

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.customer.auth.CustomerSession
import vn.hutech.foodexpress.customer.common.httpStatus
import javax.inject.Inject

/** ETA cho man theo doi don: tai khi man dang hien, don con dang giao thi 30 giay tai lai 1 lan. */
@HiltViewModel
class OrderEtaViewModel @Inject constructor(
    private val api: OrderEtaApi,
    private val session: CustomerSession,
) : ViewModel() {
    private val current = MutableStateFlow<EtaView?>(null)
    val view: StateFlow<EtaView?> = current.asStateFlow()

    private var job: Job? = null
    private var watchedOrder: Long? = null

    fun start(orderId: Long) {
        if (watchedOrder != orderId) current.value = null
        watchedOrder = orderId
        job?.cancel()
        job = viewModelScope.launch {
            pollOrderEta(fetch = { fetch(orderId) }, onView = { current.value = it }, wait = { delay(REFRESH_MS) })
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    private suspend fun fetch(orderId: Long): EtaFetch {
        val sent = session.bearer() ?: return EtaFetch.Failed(retry = false)
        return try {
            EtaFetch.Loaded(api.eta(sent, orderId))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            when (error.httpStatus()) {
                401 -> {
                    session.onUnauthorized(sent)
                    EtaFetch.Failed(retry = false)
                }
                403, 404 -> EtaFetch.Failed(retry = false)
                else -> EtaFetch.Failed(retry = true)
            }
        }
    }

    private companion object {
        const val REFRESH_MS = 30_000L
    }
}

/** ETA cua [orderId], chi tai khi man hinh dang hien (an app thi dung, mo lai thi tai ngay). */
@Composable
internal fun rememberOrderEta(orderId: Long, viewModel: OrderEtaViewModel = hiltViewModel()): EtaView? {
    LifecycleStartEffect(orderId) {
        viewModel.start(orderId)
        onStopOrDispose { viewModel.stop() }
    }
    return viewModel.view.collectAsStateWithLifecycle().value
}
