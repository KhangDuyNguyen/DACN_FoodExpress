package vn.hutech.foodexpress.customer.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.customer.auth.CustomerAuthApi
import vn.hutech.foodexpress.customer.auth.CustomerSession
import vn.hutech.foodexpress.customer.auth.CustomerUser
import vn.hutech.foodexpress.customer.auth.UpdateProfileRequest
import vn.hutech.foodexpress.customer.common.BrandOrange
import vn.hutech.foodexpress.customer.common.ErrorRed
import vn.hutech.foodexpress.customer.common.NETWORK_ERROR_MESSAGE
import vn.hutech.foodexpress.customer.common.PrimaryButton
import vn.hutech.foodexpress.customer.common.ScreenBackground
import vn.hutech.foodexpress.customer.common.SuccessGreen
import vn.hutech.foodexpress.customer.common.parseApiError

private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

/** Kiem tra form ho so (cung luat UpdateProfileRequest o backend). */
fun validateProfile(fullName: String, email: String): Map<String, String> = buildMap {
    if (fullName.isBlank()) put("fullName", "Vui lòng nhập họ tên")
    else if (fullName.trim().length > 100) put("fullName", "Họ tên tối đa 100 ký tự")
    if (email.isNotBlank() && !EMAIL.matches(email.trim())) put("email", "Email không hợp lệ")
}

data class ProfileUiState(
    val saving: Boolean = false,
    val refreshing: Boolean = false,
    val saved: Boolean = false,
    val message: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val api: CustomerAuthApi,
    private val session: CustomerSession,
) : ViewModel() {
    val user: StateFlow<CustomerUser?> = session.user
    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    fun refresh() {
        if (_state.value.saving || _state.value.refreshing) return
        val sent = session.bearer() ?: return
        _state.value = ProfileUiState(refreshing = true)
        viewModelScope.launch {
            try {
                val response = api.me(sent)
                if (sent == session.bearer()) {
                    if (response.code() == 401) session.onUnauthorized(sent)
                    val body = response.body()
                    if (response.isSuccessful && body != null && session.updateUser(sent, body)) {
                        _state.value = ProfileUiState()
                    } else _state.value = ProfileUiState(message = "Chưa cập nhật được hồ sơ")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = ProfileUiState(message = NETWORK_ERROR_MESSAGE)
            } finally { _state.value = _state.value.copy(refreshing = false) }
        }
    }

    fun save(fullName: String, email: String) {
        if (_state.value.saving || _state.value.refreshing) return
        val errors = validateProfile(fullName, email)
        if (errors.isNotEmpty()) {
            _state.value = ProfileUiState(fieldErrors = errors)
            return
        }
        val bearer = session.bearer() ?: return
        _state.value = ProfileUiState(saving = true)
        viewModelScope.launch {
            _state.value = try {
                val response = api.updateProfile(bearer, UpdateProfileRequest(fullName.trim(), email.trim().ifBlank { null }))
                val body = response.body()
                when {
                    bearer != session.bearer() -> ProfileUiState()
                    response.isSuccessful && body != null && session.updateUser(bearer, body) ->
                        ProfileUiState(saved = true)
                    response.code() == 401 -> { session.onUnauthorized(bearer); ProfileUiState() }
                    else -> {
                        val error = parseApiError(response.errorBody()?.string())
                        ProfileUiState(message = error.message ?: "Không lưu được hồ sơ", fieldErrors = error.fieldErrors)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                ProfileUiState(message = NETWORK_ERROR_MESSAGE)
            }
        }
    }

    fun signOut() = session.signOut()
}

@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onOrders: () -> Unit,
    onAddAddress: () -> Unit,
    onAssistant: () -> Unit,
    onSignedOut: () -> Unit,
    onChangePassword: () -> Unit = {},
    onSupport: () -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProfileContent(
        user = user,
        state = state,
        onBack = onBack,
        onSave = viewModel::save,
        onRefresh = viewModel::refresh,
        onOrders = onOrders,
        onAddAddress = onAddAddress,
        onAssistant = onAssistant,
        onChangePassword = onChangePassword,
        onSupport = onSupport,
        onSignOut = {
            viewModel.signOut()
            onSignedOut()
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileContent(
    user: CustomerUser?,
    state: ProfileUiState,
    onBack: () -> Unit,
    onSave: (fullName: String, email: String) -> Unit,
    onOrders: () -> Unit,
    onAddAddress: () -> Unit,
    onAssistant: () -> Unit,
    onSignOut: () -> Unit,
    onChangePassword: () -> Unit = {},
    onSupport: () -> Unit = {},
    onRefresh: () -> Unit = {},
) {
    var editing by rememberSaveable(user?.id) { mutableStateOf(false) }
    var fullName by rememberSaveable(user?.id) { mutableStateOf(user?.fullName.orEmpty()) }
    var email by rememberSaveable(user?.id) { mutableStateOf(user?.email.orEmpty()) }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Đăng xuất?") },
            text = { Text("Bạn sẽ cần đăng nhập lại để đặt món và xem đơn hàng.") },
            confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text("Đăng xuất", color = ErrorRed) } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Hủy") } },
        )
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tài khoản") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
            )
        },
        containerColor = ScreenBackground,
    ) { padding ->
        androidx.compose.material3.pulltorefresh.PullToRefreshBox(state.refreshing, { if (!editing && !state.saving) onRefresh() }, Modifier.padding(padding)) {
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(56.dp).background(BrandOrange, CircleShape), contentAlignment = Alignment.Center) {
                    Text(user?.fullName?.trim()?.firstOrNull()?.uppercase() ?: "?", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(user?.fullName ?: "Khách hàng", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(user?.phone.orEmpty(), color = Color.DarkGray)
                    if (!user?.email.isNullOrBlank()) Text(user?.email.orEmpty(), color = Color.DarkGray, softWrap = true)
                    if (!editing) TextButton(enabled = !state.refreshing, onClick = {
                        fullName = user?.fullName.orEmpty()
                        email = user?.email.orEmpty()
                        editing = true
                    }) { Text("Chỉnh sửa thông tin", color = BrandOrange) }
                }
            }

            if (!editing) state.message?.let { Text(it, color = ErrorRed) }
            if (editing) Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).padding(16.dp)) {
                Text("Thông tin cá nhân", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = fullName, onValueChange = { fullName = it }, label = { Text("Họ và tên") }, singleLine = true,
                    isError = state.fieldErrors["fullName"] != null,
                    supportingText = state.fieldErrors["fullName"]?.let { { Text(it, color = ErrorRed) } },
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandOrange, focusedLabelColor = BrandOrange),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true,
                    isError = state.fieldErrors["email"] != null,
                    supportingText = state.fieldErrors["email"]?.let { { Text(it, color = ErrorRed) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandOrange, focusedLabelColor = BrandOrange),
                    modifier = Modifier.fillMaxWidth(),
                )
                state.message?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
                if (state.saved) Text("Đã lưu thông tin", color = SuccessGreen, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                TextButton(enabled = !state.saving, onClick = { editing = false }) { Text("Đóng chỉnh sửa") }
                PrimaryButton("Lưu thay đổi", onClick = { onSave(fullName, email) }, loading = state.saving)
            }

            Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp))) {
                Text("Tiện ích của tôi", Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
                LinkRow(Icons.Outlined.ReceiptLong, "Đơn hàng của tôi", onOrders)
                HorizontalDivider(color = Color(0xFFF0F0F0))
                LinkRow(Icons.Outlined.Place, "Sổ địa chỉ", onAddAddress)
                HorizontalDivider(color = Color(0xFFF0F0F0))
            }
            Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp))) {
                Text("Cài đặt và hỗ trợ", Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
                LinkRow(Icons.Outlined.Lock, "Đổi mật khẩu", onChangePassword)
                HorizontalDivider(color = Color(0xFFF0F0F0))
                LinkRow(Icons.Outlined.HeadsetMic, "Hỗ trợ khách hàng", onSupport)
                HorizontalDivider(color = Color(0xFFF0F0F0))
                LinkRow(Icons.Outlined.ChatBubbleOutline, "Trợ lý chọn món", onAssistant)
            }

            OutlinedButton(onClick = { confirmSignOut = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Đăng xuất", color = ErrorRed)
            }
        }
        }
    }
}

@Composable
private fun LinkRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = BrandOrange)
        Spacer(Modifier.width(12.dp))
        Text(label, modifier = Modifier.weight(1f))
        Text("›", color = Color.Gray, fontSize = 20.sp)
    }
}
