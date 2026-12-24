package vn.hutech.foodexpress.customer.auth

import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import retrofit2.Response
import vn.hutech.foodexpress.customer.common.NETWORK_ERROR_MESSAGE

// 403 từ cổng mạng dạng HTML không chứng minh JWT bị thu hồi.
private fun Response<*>.isGatewayDenial(): Boolean {
    if (code() != 403) return false
    val types = headers().values("Content-Type")
    if (types.size > 1) return false
    val type = types.singleOrNull() ?: errorBody()?.contentType()?.toString()
    return type?.substringBefore(';')?.trim().equals("text/html", ignoreCase = true)
}

/**
 * Phien dang nhap cua khach cho ca app: giu JWT (accessTokens) va thong tin nguoi dung.
 * Cac man hinh can dang nhap (gio hang, dat don, don hang, theo doi, thong bao, ho so) doc token tu day.
 */
@Singleton
class CustomerSession @Inject constructor(
    private val api: CustomerAuthApi,
    private val store: CustomerTokenStore,
) {
    private val token = MutableStateFlow<String?>(null)
    val accessTokens: StateFlow<String?> = token.asStateFlow()

    private val currentUser = MutableStateFlow<CustomerUser?>(null)
    val user: StateFlow<CustomerUser?> = currentUser.asStateFlow()

    // Chỉ công bố phiên khi /users/me xác nhận. Bỏ phản hồi cũ khi đã đổi tài khoản.
    private enum class RestoreState { NOT_STARTED, CHECKING, FINISHED }
    private var restoreState = RestoreState.NOT_STARTED

    /** "Bearer <jwt>" cho header Authorization, null khi chua dang nhap. */
    fun bearer(): String? = token.value?.let { "Bearer $it" }

    /** Giữ token trong kho nếu chưa xác minh được để lần restore tiếp theo có thể thử lại. */
    suspend fun restore() {
        val saved = withContext(Dispatchers.IO) { readSavedToken() } ?: return
        try {
            val response = api.me("Bearer $saved")
            val me = response.body()
            val gatewayDenied = response.isGatewayDenial()
            response.errorBody()?.close()
            synchronized(this) {
                if (restoreState != RestoreState.CHECKING) return
                when {
                    response.isSuccessful && me != null && me.isActiveCustomer() -> {
                        restoreState = RestoreState.FINISHED
                        currentUser.value = me
                        token.value = saved
                    }
                    gatewayDenied -> return
                    response.isSuccessful || response.code() == 401 || response.code() == 403 -> signOut()
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Không tạo phiên hoặc xóa token đã lưu khi chưa nhận được phản hồi tin cậy.
        } finally {
            synchronized(this) {
                if (restoreState == RestoreState.CHECKING) restoreState = RestoreState.NOT_STARTED
            }
        }
    }

    @Synchronized
    private fun readSavedToken(): String? {
        if (restoreState != RestoreState.NOT_STARTED) return null
        restoreState = RestoreState.FINISHED
        val saved = runCatching { store.readToken() }.getOrNull() ?: return null
        restoreState = RestoreState.CHECKING
        return saved
    }

    suspend fun login(identifier: String, password: String): AuthOutcome {
        val response = try {
            api.login(CustomerLoginRequest(identifier.trim(), password))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            return AuthOutcome.Failed(NETWORK_ERROR_MESSAGE)
        }
        if (response.isGatewayDenial()) {
            response.errorBody()?.close()
            return AuthOutcome.Failed(NETWORK_ERROR_MESSAGE)
        }
        return apply(decideLogin(response.code(), response.body(), response.errorBody()?.string()))
    }

    suspend fun register(fullName: String, phone: String, email: String, password: String): AuthOutcome {
        val request = CustomerRegisterRequest(fullName.trim(), phone.trim(), email.trim().ifBlank { null }, password)
        val response = try {
            api.register(request)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            return AuthOutcome.Failed(
                "Chưa nhận được xác nhận đăng ký. Vui lòng kiểm tra mạng; nếu tài khoản đã được tạo, hãy đăng nhập.",
            )
        }
        return apply(decideRegister(response.code(), response.body(), response.errorBody()?.string()))
    }

    private suspend fun apply(decision: AuthDecision): AuthOutcome {
        val newToken = decision.token
        if (decision.outcome is AuthOutcome.Success && newToken != null) {
            withContext(Dispatchers.IO) {
                synchronized(this@CustomerSession) {
                    restoreState = RestoreState.FINISHED
                    runCatching { store.saveToken(newToken) }.onFailure { runCatching { store.clear() } }
                    currentUser.value = decision.user
                    token.value = newToken
                }
            }
        }
        return decision.outcome
    }

    @Synchronized
    fun updateUser(sentBearer: String, user: CustomerUser): Boolean {
        if (sentBearer != bearer() || !user.isActiveCustomer() || user.id != currentUser.value?.id) return false
        currentUser.value = user
        return true
    }

    @Synchronized
    fun signOut() {
        restoreState = RestoreState.FINISHED
        runCatching { store.clear() }
        token.value = null
        currentUser.value = null
    }

    /** API tra 401 voi token [sentBearer]: token het han/bi thu hoi thi dang xuat (bo qua neu da doi phien). */
    @Synchronized
    fun onUnauthorized(sentBearer: String?) {
        if (sentBearer != null && sentBearer == bearer()) signOut()
    }
}
