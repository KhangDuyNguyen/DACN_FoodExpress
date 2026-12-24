package vn.hutech.foodexpress.customer.tracking

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import vn.vietmap.vietmapsdk.camera.CameraUpdateFactory
import vn.vietmap.vietmapsdk.geometry.LatLng
import vn.vietmap.vietmapsdk.geometry.LatLngBounds
import vn.vietmap.vietmapsdk.maps.MapView
import vn.vietmap.vietmapsdk.maps.Style
import vn.vietmap.vietmapsdk.maps.VietMapGL
import vn.vietmap.vietmapsdk.maps.VietMapGLOptions
import kotlin.math.roundToInt

@Composable
internal fun VietmapTrackingMap(
    layers: TrackingMapLayers,
    onStatus: (TrackingMapStatus) -> Unit,
    onDriverMarkerPosition: ((TrackingMapPoint, Rect) -> Unit)? = null,
    hideLogo: Boolean = true,
    onPick: ((TrackingMapPoint) -> Unit)? = null,
    controls: @Composable () -> Unit = {},
) {
    // Give the order header and the lightweight map placeholder a frame before native SDK startup.
    var shellDrawn by remember { mutableStateOf(false) }
    if (!shellDrawn) {
        LaunchedEffect(Unit) {
            androidx.compose.runtime.withFrameNanos { }
            shellDrawn = true
        }
        return
    }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latestPick by rememberUpdatedState(onPick)
    val latestOnStatus by rememberUpdatedState(onStatus)
    val mapView = remember(context, hideLogo) {
        runCatching {
            VietmapTrackingResources.initialize(context)
            val options = VietMapGLOptions.createFromAttributes(context).textureMode(true)
            if (hideLogo) options.logoEnabled(false)
            MapView(context, options)
        }.getOrNull()
    }
    if (mapView == null) {
        LaunchedEffect(Unit) { latestOnStatus(TrackingMapStatus.Unavailable) }
        return
    }

    var map by remember(mapView) { mutableStateOf<VietMapGL?>(null) }
    var styleLoaded by remember(mapView) { mutableStateOf(false) }
    var initialCameraSet by remember(mapView) { mutableStateOf(false) }
    var ready by remember(mapView) { mutableStateOf(false) }
    var size by remember(mapView) { mutableStateOf(IntSize.Zero) }
    var cameraUpdate by remember(mapView) { mutableIntStateOf(0) }

    var following by remember(mapView) { mutableStateOf(true) }
    var lastCameraFix by remember(mapView) { mutableStateOf<TrackingMapPoint?>(null) }
    var fittedPair by remember(mapView) { mutableStateOf(false) }
    DisposableEffect(mapView, lifecycle) {
        var disposed = false
        if (runCatching { mapView.onCreate(null) }.isFailure) {
            latestOnStatus(TrackingMapStatus.Unavailable)
            return@DisposableEffect onDispose { runCatching { mapView.onDestroy() } }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)

        val failure = MapView.OnDidFailLoadingMapListener {
            Log.w(VietmapTrackingResources.LogTag, "VIETMAP style or tiles could not load")
            if (!disposed) latestOnStatus(TrackingMapStatus.Unavailable)
        }
        val frame = MapView.OnDidFinishRenderingFrameListener { fullyRendered ->
            if (!disposed && fullyRendered && styleLoaded && initialCameraSet && !ready) {
                // Require vector features before revealing the city map and its markers.
                val vietMap = map ?: return@OnDidFinishRenderingFrameListener
                val viewport = RectF(0f, 0f, mapView.width.toFloat(), mapView.height.toFloat())
                // A small center sample avoids collecting every feature on the common path.
                val center = RectF(viewport).apply { inset(width() * .4f, height() * .4f) }
                if (vietMap.queryRenderedFeatures(center).isNotEmpty() ||
                    vietMap.queryRenderedFeatures(viewport).isNotEmpty()) {
                    ready = true
                    latestOnStatus(TrackingMapStatus.Ready)
                }
            }
        }
        val tap = VietMapGL.OnMapClickListener { point ->
            val pick = latestPick
            if (!disposed && ready && pick != null && point.longitude in -180.0..180.0) {
                pick(TrackingMapPoint(point.latitude, point.longitude))
                true
            } else false
        }
        val cameraMove = VietMapGL.OnCameraMoveListener { if (!disposed) cameraUpdate++ }
        val gesture = VietMapGL.OnCameraMoveStartedListener { reason ->
            if (!disposed && reason == VietMapGL.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                following = false
            }
        }
        mapView.addOnDidFailLoadingMapListener(failure)
        mapView.addOnDidFinishRenderingFrameListener(frame)
        mapView.getMapAsync { vietMap ->
            if (disposed) return@getMapAsync
            map = vietMap
            vietMap.addOnMapClickListener(tap)
            vietMap.addOnCameraMoveListener(cameraMove)
            vietMap.addOnCameraMoveStartedListener(gesture)
            runCatching {
                vietMap.setStyle(Style.Builder().fromUri(VietmapTrackingResources.streetStyleUri())) {
                    if (!disposed) styleLoaded = true
                }
            }.onFailure {
                if (!disposed) latestOnStatus(TrackingMapStatus.Unavailable)
            }
        }

        onDispose {
            disposed = true
            map?.removeOnCameraMoveStartedListener(gesture)
            map?.removeOnMapClickListener(tap)
            map?.removeOnCameraMoveListener(cameraMove)
            mapView.removeOnDidFailLoadingMapListener(failure)
            mapView.removeOnDidFinishRenderingFrameListener(frame)
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
        }
    }

    val padding = with(LocalDensity.current) { 70.dp.roundToPx() }
    LaunchedEffect(map, size, layers.driverPoint, layers.deliveryPoint, layers.pickupPoint, layers.isDriverPointStale, following, ready) {
        val vietMap = map ?: return@LaunchedEffect
        if (size.width == 0 || size.height == 0) return@LaunchedEffect
        if (latestPick != null) {
            val center = layers.deliveryPoint ?: TrackingMapPoint(10.7769, 106.7009)
            if (initialCameraSet && center == lastCameraFix) return@LaunchedEffect
            initialCameraSet = true
            lastCameraFix = center
            vietMap.moveCamera(CameraUpdateFactory.newLatLngZoom(center.toLatLng(),
                if (layers.deliveryPoint == null) 12.0 else 16.0))
            return@LaunchedEffect
        }
        if (!following) return@LaunchedEffect
        val points = listOfNotNull(layers.driverPoint, layers.deliveryPoint, layers.pickupPoint).filter { it.isValid }.distinct()
        if (points.isEmpty()) return@LaunchedEffect
        val fix = layers.driverPoint
        if (initialCameraSet && (fittedPair || fix == null || points.size < 2)) {
            if (ready && fix != null && fix != lastCameraFix && !layers.isDriverPointStale) {
                lastCameraFix = fix
                vietMap.easeCamera(CameraUpdateFactory.newLatLng(fix.toLatLng()), 450)
            }
            return@LaunchedEffect
        }
        lastCameraFix = fix
        val camera = if (points.size >= 2) {
            fittedPair = fix != null
            val bounds = LatLngBounds.Builder().includes(points.map { it.toLatLng() }).build()
            CameraUpdateFactory.newLatLngBounds(bounds, padding.coerceAtMost(minOf(size.width, size.height) / 4))
        } else {
            CameraUpdateFactory.newLatLngZoom(points.single().toLatLng(), 16.0)
        }
        initialCameraSet = true
        vietMap.moveCamera(camera)
        cameraUpdate++
    }
    LaunchedEffect(mapView, ready) {
        if (!ready) {
            delay(25_000)
            Log.w(VietmapTrackingResources.LogTag, "VIETMAP map rendering timed out")
            latestOnStatus(TrackingMapStatus.Unavailable)
        }
    }

    Box(Modifier.fillMaxSize().clipToBounds()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize().onSizeChanged { size = it },
        )
        if (ready) {
            val projection = map?.projection
            val routePath = remember(projection, layers.routePoints, cameraUpdate, size) {
                if (projection == null || layers.routePoints.isEmpty()) {
                    null
                } else {
                    val points = layers.routePoints.map { projection.toScreenLocation(it.toLatLng()) }
                    Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                }
            }
            if (routePath != null) {
                Canvas(Modifier.fillMaxSize()) {
                    drawPath(
                        routePath,
                        Color.White,
                        style = Stroke(7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawPath(
                        routePath,
                        Color(0xFF7044CE),
                        style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
            val pickup = remember(projection, layers.pickupPoint, cameraUpdate, size) {
                layers.pickupPoint?.let { projection?.toScreenLocation(it.toLatLng()) }
            }
            if (pickup != null) MapMarkerAt(pickup) {
                androidx.compose.material3.Surface(
                    color = Color(0xFF047857), shape = androidx.compose.foundation.shape.CircleShape,
                    shadowElevation = 3.dp,
                ) {
                    Text("Quán", color = Color.White, modifier = Modifier.padding(10.dp))
                }
            }
            val delivery = remember(projection, layers.deliveryPoint, cameraUpdate, size) {
                layers.deliveryPoint?.let { projection?.toScreenLocation(it.toLatLng()) }
            }
            val driver = remember(projection, layers.driverPoint, cameraUpdate, size) {
                layers.driverPoint?.let { projection?.toScreenLocation(it.toLatLng()) }
            }
            if (delivery != null) MapMarkerAt(delivery) { TrackingDeliveryMarker() }
            val driverPoint = layers.driverPoint
            if (driver != null && driverPoint != null) {
                val diameter = with(LocalDensity.current) { 44.dp.roundToPx() }
                val positionModifier = if (onDriverMarkerPosition != null && !layers.isDriverPointStale) {
                    Modifier.onGloballyPositioned { coordinates ->
                        val bounds = coordinates.boundsInWindow()
                        val left = (bounds.center.x - diameter / 2f).roundToInt()
                        val top = bounds.top.roundToInt()
                        onDriverMarkerPosition(driverPoint, Rect(left, top, left + diameter, top + diameter))
                    }
                } else {
                    Modifier
                }
                MapMarkerAt(driver) { TrackingDriverMarker(layers.isDriverPointStale, positionModifier) }
            }
            if (driverPoint != null && !following) {
                FilledTonalButton(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                    onClick = {
                        lastCameraFix = driverPoint
                        following = true
                        map?.easeCamera(CameraUpdateFactory.newLatLngZoom(driverPoint.toLatLng(), 16.0), 450)
                    },
                ) { Text(if (layers.isDriverPointStale) "Vị trí cuối" else "Về tài xế") }
            }
            controls()
        }
    }
}

private fun TrackingMapPoint.toLatLng() = LatLng(lat, lng)

@Composable
private fun MapMarkerAt(point: PointF, marker: @Composable () -> Unit) {
    Layout(content = marker, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val content = measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val iconCenter = 22.dp.roundToPx()
        layout(constraints.maxWidth, constraints.maxHeight) {
            content.place(point.x.roundToInt() - content.width / 2, point.y.roundToInt() - iconCenter)
        }
    }
}
