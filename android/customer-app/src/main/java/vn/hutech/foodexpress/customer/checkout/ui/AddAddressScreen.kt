package vn.hutech.foodexpress.customer.checkout.ui

import android.Manifest
import android.annotation.SuppressLint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import vn.hutech.foodexpress.customer.checkout.LookupPoint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.customer.auth.CustomerSession
import vn.hutech.foodexpress.customer.checkout.AddressRequest
import vn.hutech.foodexpress.customer.checkout.CheckoutApi
import vn.hutech.foodexpress.customer.checkout.validateAddress
import vn.hutech.foodexpress.customer.common.BrandOrange
import vn.hutech.foodexpress.customer.common.ErrorRed
import vn.hutech.foodexpress.customer.common.PrimaryButton
import vn.hutech.foodexpress.customer.common.SuccessGreen
import vn.hutech.foodexpress.customer.common.httpStatus
import vn.hutech.foodexpress.customer.common.userMessage

data class AddAddressState(
    val label: String = "Nhà riêng",
    val receiverName: String = "",
    val receiverPhone: String = "",
    val addressLine: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val isDefault: Boolean = false,
    val lookupStatus: String? = null,
    val locating: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val needLogin: Boolean = false,
    val message: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

internal fun AddAddressState.applySuggestion(point: LookupPoint, line: String?): AddAddressState {
    if (lat != point.lat || lng != point.lng || addressLine.isNotBlank() || saving || saved) return this
    val suggestion = line?.trim()?.takeIf { it.length in 1..255 }
        ?: return copy(lookupStatus = "Đã lấy vị trí. Hãy nhập địa chỉ thủ công.")
    return copy(addressLine = suggestion, lookupStatus = "Hãy kiểm tra lại số nhà và địa chỉ.",
        fieldErrors = fieldErrors - "addressLine")
}

@HiltViewModel
class AddAddressViewModel @Inject constructor(
    private val api: CheckoutApi,
    private val session: CustomerSession,
) : ViewModel() {
    private val _state = MutableStateFlow(
        AddAddressState(
            receiverName = session.user.value?.fullName.orEmpty(),
            receiverPhone = session.user.value?.phone.orEmpty(),
        ),
    )
    val state: StateFlow<AddAddressState> = _state.asStateFlow()

    fun update(transform: AddAddressState.() -> AddAddressState) { _state.value = _state.value.transform() }

    private var lookup: Job? = null
    private var generation = 0

    fun cancelLookup() {
        generation++
        lookup?.cancel()
        update { copy(lookupStatus = null) }
    }

    fun startLocating() {
        cancelLookup()
        update { copy(locating = true, message = null) }
    }

    fun editLine(value: String) {
        cancelLookup()
        update { copy(addressLine = value, fieldErrors = fieldErrors - "addressLine") }
    }

    private fun suggest(point: LookupPoint) {
        val bearer = session.bearer() ?: return
        val own = ++generation
        lookup = viewModelScope.launch {
            delay(600)
            val line = try {
                withTimeoutOrNull(4_000) { api.suggestAddress(bearer, point).addressLine }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (own != generation || session.bearer() != bearer) return@launch
            update { applySuggestion(point, line) }
        }
    }

    fun onLocation(location: Location?) = update {
        if (location == null) {
            copy(locating = false, message = "Không lấy được vị trí. Hãy bật GPS (emulator: Extended Controls → Location) rồi thử lại.")
        } else {
            val next = copy(locating = false, lat = location.latitude, lng = location.longitude, fieldErrors = fieldErrors - "location")
            if (addressLine.isNotBlank()) next.copy(lookupStatus = "Đã giữ địa chỉ đã nhập. Hãy kiểm tra với vị trí mới.")
            else {
                suggest(LookupPoint(location.latitude, location.longitude))
                next.copy(lookupStatus = "Đang tìm địa chỉ…")
            }
        }
    }

    fun onPermissionDenied() = update { copy(message = "Cần quyền vị trí để tính phí giao hàng theo khoảng cách.") }

    fun save() {
        cancelLookup()
        val s = _state.value
        val errors = validateAddress(s.receiverName, s.receiverPhone, s.addressLine, s.lat != null && s.lng != null)
        if (errors.isNotEmpty()) return update { copy(fieldErrors = errors) }
        val bearer = session.bearer() ?: return update { copy(needLogin = true) }
        update { copy(saving = true, message = null) }
        viewModelScope.launch {
            try {
                api.addAddress(
                    bearer,
                    AddressRequest(s.label.trim().ifBlank { null }, s.receiverName.trim(), s.receiverPhone.trim(), s.addressLine.trim(), s.lat!!, s.lng!!, s.isDefault),
                )
                update { copy(saving = false, saved = true) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (error.httpStatus() == 401) session.onUnauthorized(bearer)
                update { copy(saving = false, message = error.userMessage("Không lưu được địa chỉ")) }
            }
        }
    }
}

/** One deadline across GPS/network. Cancellation never publishes a late fix. */
@SuppressLint("MissingPermission")
internal fun requestCurrentLocation(context: Context, onResult: (Location?) -> Unit): () -> Unit {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val handler = Handler(Looper.getMainLooper())
    val signals = mutableListOf<CancellationSignal>()
    var finished = false
    var pending = 0
    lateinit var deadline: Runnable
    fun finish(location: Location?) {
        if (finished) return
        finished = true
        handler.removeCallbacks(deadline)
        signals.forEach { it.cancel() }
        onResult(location)
    }
    fun acceptable(location: Location?): Boolean = location != null &&
        customerFixUsable(location.latitude, location.longitude, location.accuracy.toDouble(),
            (SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / 1_000_000L)
    deadline = Runnable { finish(null) }
    val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
    if (providers.isEmpty()) { finish(null); return {} }
    handler.postDelayed(deadline, 15_000L)
    pending = providers.size
    // All callbacks use the main executor, sharing one completion/cancellation guard.
    providers.forEach { provider ->
        if (!finished) {
            val signal = CancellationSignal()
            signals.add(signal)
            try {
                LocationManagerCompat.getCurrentLocation(manager, provider, signal,
                    ContextCompat.getMainExecutor(context)) { location ->
                    if (!finished) {
                        val candidate = location?.takeIf { acceptable(it) }
                            ?: runCatching { manager.getLastKnownLocation(provider) }.getOrNull()?.takeIf { acceptable(it) }
                        pending--
                        if (candidate != null) finish(candidate) else if (pending == 0) finish(null)
                    }
                }
            } catch (_: SecurityException) { pending--; if (pending == 0) finish(null) }
              catch (_: IllegalArgumentException) { pending--; if (pending == 0) finish(null) }
        }
    }
    return {
        finished = true
        handler.removeCallbacks(deadline)
        signals.forEach { it.cancel() }
    }
}

private fun Context.hasLocationPermission() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

@Composable
fun AddAddressScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onRequireLogin: () -> Unit,
    viewModel: AddAddressViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var cancelLocation by remember { mutableStateOf<(() -> Unit)?>(null) }
    DisposableEffect(viewModel) {
        onDispose { cancelLocation?.invoke(); viewModel.cancelLookup(); viewModel.update { copy(locating = false) } }
    }
    val locate = {
        cancelLocation?.invoke()
        viewModel.startLocating()
        cancelLocation = requestCurrentLocation(context, viewModel::onLocation)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) locate() else viewModel.onPermissionDenied()
    }
    LaunchedEffect(state.saved) { if (state.saved) onSaved() }
    LaunchedEffect(state.needLogin) { if (state.needLogin) onRequireLogin() }
    AddAddressContent(
        state = state,
        onBack = onBack,
        onChange = { transform ->
            val value = viewModel.state.value.transform()
            if (value.addressLine != viewModel.state.value.addressLine) viewModel.editLine(value.addressLine)
            else viewModel.update(transform)
        },
        onLocate = {
            if (context.hasLocationPermission()) locate()
            else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        },
        onSave = viewModel::save,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAddressContent(
    state: AddAddressState,
    onBack: () -> Unit,
    onChange: (AddAddressState.() -> AddAddressState) -> Unit,
    onLocate: () -> Unit,
    onSave: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Thêm địa chỉ") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
            )
        },
        containerColor = Color.White,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Nhà riêng", "Công ty", "Khác").forEach { label ->
                    FilterChip(
                        selected = state.label == label, onClick = { onChange { copy(label = label) } }, label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFFFE0D3)),
                    )
                }
            }
            Field(state.receiverName, "Tên người nhận", state.fieldErrors["receiverName"]) { onChange { copy(receiverName = it, fieldErrors = fieldErrors - "receiverName") } }
            Field(state.receiverPhone, "Số điện thoại", state.fieldErrors["receiverPhone"], KeyboardType.Phone) { onChange { copy(receiverPhone = it, fieldErrors = fieldErrors - "receiverPhone") } }
            Field(state.addressLine, "Địa chỉ (số nhà, đường, phường, quận)", state.fieldErrors["addressLine"]) { onChange { copy(addressLine = it, fieldErrors = fieldErrors - "addressLine") } }
            OutlinedButton(onClick = onLocate, enabled = !state.locating, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.locating) "Đang lấy vị trí..." else "📍 Lấy vị trí hiện tại", color = BrandOrange)
            }
            if (state.lat != null && state.lng != null) {
                Text("✅ Đã lấy vị trí: %.5f, %.5f".format(state.lat, state.lng), color = SuccessGreen, fontSize = 13.sp)
            }
            state.lookupStatus?.let { Text(it, fontSize = 13.sp) }
            state.fieldErrors["location"]?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = state.isDefault, onCheckedChange = { onChange { copy(isDefault = it) } },
                    colors = CheckboxDefaults.colors(checkedColor = BrandOrange),
                )
                Text("Đặt làm địa chỉ mặc định")
            }
            state.message?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Lưu địa chỉ", onClick = onSave, loading = state.saving)
        }
    }
}

@Composable
private fun Field(value: String, label: String, error: String?, keyboardType: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        isError = error != null, supportingText = error?.let { { Text(it, color = ErrorRed) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandOrange, focusedLabelColor = BrandOrange),
        modifier = Modifier.fillMaxWidth(),
    )
}
