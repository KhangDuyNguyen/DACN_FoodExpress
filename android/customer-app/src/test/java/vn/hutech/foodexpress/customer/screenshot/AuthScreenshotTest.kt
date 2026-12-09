package vn.hutech.foodexpress.customer.screenshot

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.hutech.foodexpress.customer.auth.ui.AuthFormState
import vn.hutech.foodexpress.customer.auth.ui.LoginContent
import vn.hutech.foodexpress.customer.auth.ui.RegisterContent
import vn.hutech.foodexpress.customer.auth.ui.RegisterForm

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class AuthScreenshotTest {
    @Test
    fun login() = captureScreen("auth-01-dang-nhap") {
        LoginContent(AuthFormState(), onBack = {}, onSubmit = { _, _ -> }, onRegister = {}, onFieldEdited = {})
    }

    @Test
    fun loginWrongPassword() = captureScreen("auth-02-dang-nhap-sai-mat-khau") {
        LoginContent(
            AuthFormState(message = "Sai số điện thoại/email hoặc mật khẩu."),
            onBack = {}, onSubmit = { _, _ -> }, onRegister = {}, onFieldEdited = {},
            initialIdentifier = "0911000001",
        )
    }

    @Test
    fun registerWithErrors() = captureScreen("auth-03-dang-ky-loi") {
        RegisterContent(
            AuthFormState(fieldErrors = mapOf(
                "phone" to "Số điện thoại phải gồm 10 chữ số, bắt đầu bằng 0",
                "confirmPassword" to "Mật khẩu nhập lại không khớp",
            )),
            onBack = {}, onSubmit = {}, onFieldEdited = {},
            initialForm = RegisterForm("Nguyễn Văn A", "09123", "", "Demo@12345", "Demo@1234"),
        )
    }
}
