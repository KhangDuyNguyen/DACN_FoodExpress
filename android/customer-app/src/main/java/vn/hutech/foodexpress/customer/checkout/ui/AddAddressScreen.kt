package vn.hutech.foodexpress.customer.checkout.ui

import vn.hutech.foodexpress.customer.checkout.AddressLookupApi
import vn.hutech.foodexpress.customer.checkout.PlaceHit
import vn.hutech.foodexpress.customer.checkout.PlaceChoice
import vn.hutech.foodexpress.customer.checkout.PlaceQuery
import vn.hutech.foodexpress.customer.tracking.*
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
    val editing: Long? = null,
    val confirmed: Boolean = false,
    val hits: List<PlaceHit> = emptyList(),
    val locating: Boolean = false,
    val resolving: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val needLogin: Boolean = false,
    val message: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

internal fun AddAddressState.applySuggestion(point: LookupPoint, line: String?, originalLine: String = ""): AddAddressState {
    if (lat != point.lat || lng != point.lng || addressLine != originalLine || saving || saved) return this
    val suggestion = line?.trim()?.takeIf { it.length in 1..255 }
        ?: return copy(confirmed = false, lookupStatus = "Đã lấy vị trí. Hãy nhập địa chỉ thủ công.")
    return copy(addressLine = suggestion, confirmed = false, lookupStatus = "Hãy kiểm tra lại số nhà và địa chỉ.",
        fieldErrors = fieldErrors - "addressLine")
}

@HiltViewModel
class AddAddressViewModel @Inject constructor(
    private val api: CheckoutApi,
    private val places: AddressLookupApi,
    private val savedState: androidx.lifecycle.SavedStateHandle,
    private val session: CustomerSession,
) : ViewModel() {
    private val _state = MutableStateFlow(
        AddAddressState(
            receiverName = session.user.value?.fullName.orEmpty(),
            receiverPhone = session.user.value?.phone.orEmpty(),
        ),
    )
    val state: StateFlow<AddAddressState> = _state.asStateFlow()

    private val owner = session.user.value?.id

    fun update(transform: AddAddressState.() -> AddAddressState) {
        val next = _state.value.transform()
        _state.value = next
        if (owner == null || next.saved || next.needLogin || session.user.value?.id != owner) {
            savedState.remove<android.os.Bundle>("addressDraft")
        } else if (!next.saving) {
            savedState["addressDraft"] = android.os.Bundle().apply {
                putLong("user", owner)
                putLong("edit", next.editing ?: 0L)
                putString("label", next.label)
                putString("name", next.receiverName)
                putString("phone", next.receiverPhone)
                putString("line", next.addressLine)
                next.lat?.let { putDouble("lat", it) }
                next.lng?.let { putDouble("lng", it) }
                putBoolean("default", next.isDefault)
            }
        }
    }

    private var lookup: Job? = null
    private var generation = 0

    init {
        val id = savedState.get<Long>("editId") ?: 0L
        val draft = savedState.get<android.os.Bundle>("addressDraft")
        if (draft != null && owner != null && draft.getLong("user") == owner && draft.getLong("edit") == id) {
            _state.value = AddAddressState(
                label = draft.getString("label").orEmpty(), receiverName = draft.getString("name").orEmpty(),
                receiverPhone = draft.getString("phone").orEmpty(), addressLine = draft.getString("line").orEmpty(),
                lat = draft.getDouble("lat").takeIf { draft.containsKey("lat") },
                lng = draft.getDouble("lng").takeIf { draft.containsKey("lng") },
                editing = id.takeIf { it > 0 }, isDefault = draft.getBoolean("default"),
            )
        } else if (id > 0) {
            update { copy(editing = id, saving = true) }
            viewModelScope.launch {
                val bearer = session.bearer() ?: return@launch update { copy(needLogin = true) }
                try {
                    val row = api.addresses(bearer).first { it.id == id }
                    if (session.bearer() != bearer) return@launch update { copy(needLogin = true) }
                    update {
                        copy(receiverName = row.receiverName, receiverPhone = row.receiverPhone, label = row.label.orEmpty(),
                            addressLine = row.addressLine, lat = row.lat, lng = row.lng, isDefault = row.isDefault, saving = false)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    update { copy(message = "Không thể đọc địa chỉ. Hãy quay lại sổ địa chỉ.") }
                }
            }
        }
    }

    fun cancelLookup() {
        generation++
        lookup?.cancel()
        update { copy(lookupStatus = null, locating = false, resolving = false, hits = emptyList(), confirmed = false) }
    }

    fun startLocating() {
        cancelLookup()
        update { copy(locating = true, message = null) }
    }

    fun editLine(value: String) {
        cancelLookup()
        update { copy(addressLine = value, fieldErrors = fieldErrors - "addressLine") }
    }

    private fun failure(e: Exception) = if (e.httpStatus() == 429)
        "Đã đạt giới hạn tra cứu. Hãy nhập địa chỉ và chọn ghim."
        else "Không thể tra địa chỉ. Hãy nhập thủ công và chọn ghim."

    fun search(value: String) {
        if (value.length > 160) return
        cancelLookup()
        val text = value.trim()
        update { copy(message = null) }
        if (text.length < 3) return
        val own = generation
        val bearer = session.bearer() ?: return
        val s = state.value
        val focus = if (s.lat != null && s.lng != null) LookupPoint(s.lat, s.lng) else null
        update { copy(resolving = true, lookupStatus = "Đang tìm địa điểm…") }
        lookup = viewModelScope.launch {
            delay(600)
            try {
                val rows = withTimeoutOrNull(5_000) { places.search(bearer, PlaceQuery(text, focus)) }
                if (generation != own || session.bearer() != bearer) return@launch
                if (rows?.size == 1) {
                    select(rows.single())
                    return@launch
                }
                update { copy(hits = rows.orEmpty(), lookupStatus = when {
                    rows == null -> "Tra cứu quá thời gian. Chọn ghim và nhập thủ công."
                    rows.isEmpty() -> "Không tìm thấy. Thử tên đường hoặc chọn ghim."
                    else -> "Chọn địa điểm phù hợp."
                }) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (own == generation) update { copy(lookupStatus = failure(e)) }
            } finally {
                if (own == generation) update { copy(resolving = false) }
            }
        }
    }

    fun select(hit: PlaceHit) {
        cancelLookup()
        val own = generation
        val bearer = session.bearer() ?: return
        update { copy(resolving = true, lookupStatus = "Đang xác định vị trí…") }
        lookup = viewModelScope.launch {
            try {
                val pin = requireNotNull(withTimeoutOrNull(5_000) { places.select(bearer, PlaceChoice(hit.refId)) })
                if (generation != own || session.bearer() != bearer) return@launch
                val line = requireNotNull(pin.addressLine).trim()
                require(line.length in 1..255 && pin.lat != null && pin.lat in -90.0..90.0 &&
                        pin.lng != null && pin.lng in -180.0..180.0)
                update { copy(lat = pin.lat, lng = pin.lng, addressLine = line, confirmed = false,
                    lookupStatus = "Kiểm tra số nhà và ghim giao hàng.", fieldErrors = fieldErrors - "addressLine" - "location") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (own == generation) update { copy(lookupStatus = failure(e)) }
            } finally {
                if (own == generation) update { copy(resolving = false) }
            }
        }
    }

    fun pin(point: LookupPoint) {
        if (state.value.saving) return
        cancelLookup()
        val originalLine = state.value.addressLine
        update { copy(lat = point.lat, lng = point.lng, message = null,
            fieldErrors = fieldErrors - "location", resolving = true, lookupStatus = "Đang tìm địa chỉ…") }
        val own = generation
        val bearer = session.bearer() ?: return update { copy(resolving = false, needLogin = true) }
        lookup = viewModelScope.launch {
            delay(600)
            try {
                val line = withTimeoutOrNull(5_000) { api.suggestAddress(bearer, point).addressLine }
                if (own != generation || session.bearer() != bearer) return@launch
                update { applySuggestion(point, line, originalLine) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (own == generation) update { copy(lookupStatus = failure(e)) }
            } finally {
                if (own == generation) update { copy(resolving = false) }
            }
        }
    }

    fun onLocation(location: Location?) {
        if (!state.value.locating) return
        if (location == null) update { copy(locating = false, message = "Không lấy được vị trí chính xác. Kiểm tra GPS hoặc chọn ghim.") }
        else pin(LookupPoint(location.latitude, location.longitude))
    }

    fun onPermissionDenied() = update { copy(message = "Chưa có quyền vị trí. Bạn vẫn có thể tìm địa điểm hoặc chọn ghim.") }

    fun save() {
        val s = _state.value
        if (s.saving || s.saved) return
        if (owner == null || session.user.value?.id != owner) return update { copy(needLogin = true) }
        if (!s.confirmed || s.locating || s.resolving) return update {
            copy(message = "Hãy kiểm tra và xác nhận địa chỉ khớp ghim.")
        }
        cancelLookup()
        val errors = validateAddress(s.receiverName, s.receiverPhone, s.addressLine, s.lat != null && s.lng != null)
        if (errors.isNotEmpty()) return update { copy(fieldErrors = errors) }
        val bearer = session.bearer() ?: return update { copy(needLogin = true) }
        update { copy(saving = true, message = null) }
        viewModelScope.launch {
            try {
                val body = AddressRequest(s.label.trim().ifBlank { null }, s.receiverName.trim(), s.receiverPhone.trim(), s.addressLine.trim(), s.lat!!, s.lng!!, s.isDefault)
                if (s.editing == null) api.addAddress(bearer, body) else places.edit(bearer, s.editing, body)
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
        onDispose { cancelLocation?.invoke(); viewModel.update { copy(locating = false) } }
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
        onSearch = { cancelLocation?.invoke(); viewModel.search(it) },
        onSelect = { cancelLocation?.invoke(); viewModel.select(it) },
        onPin = { cancelLocation?.invoke(); viewModel.pin(it) },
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
    onSearch: (String) -> Unit = {},
    onSelect: (PlaceHit) -> Unit = {},
    onPin: (LookupPoint) -> Unit = {},
    onSave: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.editing == null) "Thêm địa chỉ" else "Sửa địa chỉ") },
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
            if (state.saving && state.editing != null) {
                Text(state.message ?: "Đang xử lý địa chỉ…", color = Color.DarkGray)
                return@Column
            }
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
            Field(state.addressLine, "Địa chỉ giao hàng", state.fieldErrors["addressLine"]) {
                onChange { copy(addressLine = it, fieldErrors = fieldErrors - "addressLine") }
            }
            Text("Nhập địa chỉ rồi tìm trên bản đồ, hoặc chọn vị trí bên dưới.", fontSize = 13.sp)
            OutlinedButton(
                onClick = { onSearch(state.addressLine.trim()) },
                enabled = state.addressLine.trim().length in 3..160 && !state.locating && !state.resolving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Tìm trên bản đồ") }
            state.lookupStatus?.let { Text(it, fontSize = 13.sp) }
            state.hits.forEach { hit ->
                androidx.compose.material3.TextButton(onClick = { onSelect(hit) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(hit.name, color = BrandOrange)
                        Text(hit.addressLine, color = Color.DarkGray)
                    }
                }
            }
            OutlinedButton(onClick = onLocate, enabled = !state.locating, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.locating) "Đang lấy vị trí..." else "📍 Lấy vị trí hiện tại", color = BrandOrange)
            }
            if (VietmapTrackingResources.isConfigured && !androidx.compose.ui.platform.LocalInspectionMode.current) {
                var status by remember { mutableStateOf(TrackingMapStatus.Loading) }
                val destination = if (state.lat != null && state.lng != null) TrackingMapPoint(state.lat, state.lng) else null
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(236.dp)) {
                    VietmapTrackingMap(
                        TrackingMapLayers(null, destination, emptyList(), false),
                        { status = it }, hideLogo = true,
                        onPick = { if (it.isValid) onPin(LookupPoint(it.lat, it.lng)) },
                    )
                }
                Text(when (status) {
                    TrackingMapStatus.Loading -> "Đang tải bản đồ…"
                    TrackingMapStatus.Ready -> "Chạm để chỉnh ghim · Bản đồ © Vietmap"
                    TrackingMapStatus.Unavailable -> "Không tải được bản đồ. Hãy kiểm tra vị trí đã chọn."
                }, fontSize = 13.sp)
            }
            if (state.lat != null && state.lng != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(state.confirmed, enabled = !state.locating && !state.resolving,
                        onCheckedChange = { onChange { copy(confirmed = it, message = null) } })
                    Text("Địa chỉ khớp ghim. Nếu đổi địa điểm, hãy chọn lại ghim.")
                }
                Text("✅ Đã lấy vị trí: %.5f, %.5f".format(state.lat, state.lng), color = SuccessGreen, fontSize = 13.sp)
            }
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
            PrimaryButton("Lưu địa chỉ", onClick = onSave, loading = state.saving || state.resolving)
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
