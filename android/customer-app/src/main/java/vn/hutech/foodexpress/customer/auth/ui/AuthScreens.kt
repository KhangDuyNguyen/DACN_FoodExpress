package vn.hutech.foodexpress.customer.auth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.hutech.foodexpress.customer.R
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import vn.hutech.foodexpress.customer.common.BrandOrange
import vn.hutech.foodexpress.customer.common.ErrorRed
import vn.hutech.foodexpress.customer.common.PrimaryButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthScaffold(title: String, onBack: (() -> Unit)?, content: @Composable () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
            )
        },
        containerColor = Color.White,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { content() }
    }
}

@Composable
private fun Brand(subtitle: String) {
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(R.drawable.foodexpress_rider),
        null, modifier = Modifier.height(52.dp),
    )
    Text(buildAnnotatedString {
        append("Food")
        withStyle(SpanStyle(color = BrandOrange)) { append("Express") }
    }, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF14243C))
    Spacer(Modifier.height(4.dp))
    Text(subtitle, color = Color.Gray, textAlign = TextAlign.Center)
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    password: Boolean = false,
    onDone: (() -> Unit)? = null,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it, color = ErrorRed) } },
        visualTransformation = if (password && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (password) {
            {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (visible) "Ẩn mật khẩu" else "Hiện mật khẩu",
                    )
                }
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandOrange, focusedLabelColor = BrandOrange),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun LoginScreen(
    onBack: (() -> Unit)?,
    onLoggedIn: () -> Unit,
    onRegister: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LoginContent(
        state = state,
        onBack = onBack,
        onSubmit = { identifier, password -> viewModel.login(identifier, password, onLoggedIn) },
        onRegister = onRegister,
        onFieldEdited = viewModel::clearFieldError,
    )
}

/** Giao dien dang nhap, khong phu thuoc ViewModel (de xem truoc va chup anh man hinh). */
@Composable
fun LoginContent(
    state: AuthFormState,
    onBack: (() -> Unit)?,
    onSubmit: (identifier: String, password: String) -> Unit,
    onRegister: () -> Unit,
    onFieldEdited: (String) -> Unit,
    initialIdentifier: String = "",
) {
    val focus = LocalFocusManager.current
    var identifier by rememberSaveable { mutableStateOf(initialIdentifier) }
    var password by rememberSaveable { mutableStateOf("") }
    val submit = {
        focus.clearFocus()
        onSubmit(identifier, password)
    }

    AuthScaffold("Đăng nhập", onBack) {
        Brand("Đăng nhập để đặt món và theo dõi đơn hàng")
        FormField(
            identifier, { identifier = it; onFieldEdited("identifier") },
            "Số điện thoại hoặc email", state.fieldErrors["identifier"], KeyboardType.Email,
        )
        FormField(
            password, { password = it; onFieldEdited("password") },
            "Mật khẩu", state.fieldErrors["password"], KeyboardType.Password, ImeAction.Done,
            password = true, onDone = submit,
        )
        state.message?.let {
            Text(it, color = ErrorRed, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Đăng nhập", onClick = submit, loading = state.submitting)
        TextButton(onClick = onRegister) { Text("Chưa có tài khoản? Đăng ký", color = BrandOrange) }

    }
}

@Composable
fun RegisterScreen(
    onBack: () -> Unit,
    onRegistered: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RegisterContent(
        state = state,
        onBack = onBack,
        onSubmit = { form -> viewModel.register(form.fullName, form.phone, form.email, form.password, form.confirmPassword, onRegistered) },
        onFieldEdited = viewModel::clearFieldError,
    )
}

data class RegisterForm(
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
)

/** Giao dien dang ky, khong phu thuoc ViewModel. */
@Composable
fun RegisterContent(
    state: AuthFormState,
    onBack: () -> Unit,
    onSubmit: (RegisterForm) -> Unit,
    onFieldEdited: (String) -> Unit,
    initialForm: RegisterForm = RegisterForm(),
) {
    val focus = LocalFocusManager.current
    var fullName by rememberSaveable { mutableStateOf(initialForm.fullName) }
    var phone by rememberSaveable { mutableStateOf(initialForm.phone) }
    var email by rememberSaveable { mutableStateOf(initialForm.email) }
    var password by rememberSaveable { mutableStateOf(initialForm.password) }
    var confirm by rememberSaveable { mutableStateOf(initialForm.confirmPassword) }
    val submit = {
        focus.clearFocus()
        onSubmit(RegisterForm(fullName, phone, email, password, confirm))
    }

    AuthScaffold("Đăng ký", onBack) {
        Brand("Tạo tài khoản khách hàng để bắt đầu đặt món")
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FormField(fullName, { fullName = it; onFieldEdited("fullName") }, "Họ và tên", state.fieldErrors["fullName"])
            FormField(phone, { phone = it; onFieldEdited("phone") }, "Số điện thoại", state.fieldErrors["phone"], KeyboardType.Phone)
            FormField(email, { email = it; onFieldEdited("email") }, "Email (không bắt buộc)", state.fieldErrors["email"], KeyboardType.Email)
            FormField(password, { password = it; onFieldEdited("password") }, "Mật khẩu (8–72 ký tự)", state.fieldErrors["password"], KeyboardType.Password, password = true)
            FormField(
                confirm, { confirm = it; onFieldEdited("confirmPassword") },
                "Nhập lại mật khẩu", state.fieldErrors["confirmPassword"], KeyboardType.Password, ImeAction.Done,
                password = true, onDone = submit,
            )
        }
        state.message?.let {
            Text(it, color = ErrorRed, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Tạo tài khoản", onClick = submit, loading = state.submitting)
        TextButton(onClick = onBack) { Text("Đã có tài khoản? Đăng nhập", color = BrandOrange) }
    }
}
