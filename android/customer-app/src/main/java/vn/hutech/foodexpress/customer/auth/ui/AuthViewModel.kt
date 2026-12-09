package vn.hutech.foodexpress.customer.auth.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.customer.auth.AuthOutcome
import vn.hutech.foodexpress.customer.auth.CustomerSession
import vn.hutech.foodexpress.customer.auth.validateLogin
import vn.hutech.foodexpress.customer.auth.validateRegister

data class AuthFormState(
    val submitting: Boolean = false,
    val message: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

@HiltViewModel
class AuthViewModel @Inject constructor(private val session: CustomerSession) : ViewModel() {
    private val _state = MutableStateFlow(AuthFormState())
    val state: StateFlow<AuthFormState> = _state.asStateFlow()

    fun clearFieldError(field: String) {
        val current = _state.value
        if (field in current.fieldErrors) _state.value = current.copy(fieldErrors = current.fieldErrors - field)
    }

    fun login(identifier: String, password: String, onSuccess: () -> Unit) {
        val errors = validateLogin(identifier, password)
        if (errors.isNotEmpty()) {
            _state.value = AuthFormState(fieldErrors = errors)
            return
        }
        submit({ session.login(identifier, password) }, onSuccess)
    }

    fun register(
        fullName: String,
        phone: String,
        email: String,
        password: String,
        confirmPassword: String,
        onSuccess: () -> Unit,
    ) {
        val errors = validateRegister(fullName, phone, email, password, confirmPassword)
        if (errors.isNotEmpty()) {
            _state.value = AuthFormState(fieldErrors = errors)
            return
        }
        submit({ session.register(fullName, phone, email, password) }, onSuccess)
    }

    private fun submit(call: suspend () -> AuthOutcome, onSuccess: () -> Unit) {
        if (_state.value.submitting) return
        _state.value = AuthFormState(submitting = true)
        viewModelScope.launch {
            when (val outcome = call()) {
                AuthOutcome.Success -> {
                    _state.value = AuthFormState()
                    onSuccess()
                }
                is AuthOutcome.Failed -> _state.value = AuthFormState(message = outcome.message, fieldErrors = outcome.fieldErrors)
            }
        }
    }
}
