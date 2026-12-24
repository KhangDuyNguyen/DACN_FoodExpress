package vn.hutech.foodexpress.customer.tracking

import android.graphics.Rect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import vn.hutech.foodexpress.customer.orders.eta.EtaView

/** Destination for the selected order. The app's customer session owns [accessTokens]. */
@Composable
internal fun CustomerOrderTracking(
    orderId: Long,
    accessTokens: StateFlow<String?>,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    details: TrackingOrderDetails? = null,
    route: TrackingRouteUpdate? = null,
    onDriverMarkerPosition: ((TrackingMapPoint, Rect) -> Unit)? = null,
    eta: EtaView? = null,
    viewModel: OrderTrackingViewModel = hiltViewModel(),
) {
    val token by accessTokens.collectAsStateWithLifecycle()
    val currentTracking by viewModel.state.collectAsStateWithLifecycle()
    val loadedDetails = if (details == null) rememberTrackingOrderDetails(orderId, accessTokens, currentTracking?.forSelection(orderId, token)?.status) else null
    val plannedRoute by viewModel.route.collectAsStateWithLifecycle()
    val configured = VietmapTrackingResources.isConfigured
    var mapRetries by remember(orderId, token) { mutableIntStateOf(0) }
    var mapStatus by remember(orderId, token) {
        mutableStateOf(if (configured) TrackingMapStatus.Loading else TrackingMapStatus.Unavailable)
    }
    OrderTrackingRoute(
        orderId = orderId,
        accessTokens = accessTokens,
        onBack = onBack,
        onSignIn = onSignIn,
        details = details ?: loadedDetails,
        route = route ?: plannedRoute.route,
        routeFailed = route == null && plannedRoute.failed,
        mapStatus = mapStatus,
        onRetryMap = if (configured && mapRetries < 1) ({ mapRetries++; mapStatus = TrackingMapStatus.Loading }) else null,
        mapContent = if (configured) ({ layers ->
            VietmapTrackingMap(layers, { mapStatus = it }, onDriverMarkerPosition)
        }) else null,
        eta = eta,
        viewModel = viewModel,
    )
}
