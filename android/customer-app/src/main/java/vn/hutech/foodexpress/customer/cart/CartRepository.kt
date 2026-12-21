package vn.hutech.foodexpress.customer.cart

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import vn.hutech.foodexpress.customer.auth.CustomerSession
import vn.hutech.foodexpress.customer.common.httpStatus
import vn.hutech.foodexpress.customer.common.userMessage

sealed interface CartOutcome {
    data class Done(val cart: Cart) : CartOutcome
    /** Chua dang nhap hoac phien het han. */
    data object NeedLogin : CartOutcome
    data class Failed(val message: String) : CartOutcome
}

/** Gio hang cua khach dang dang nhap, dung chung cho bieu tuong gio, man chi tiet quan, gio hang, dat don. */
@Singleton
class CartRepository @Inject constructor(
    private val api: CartApi,
    private val session: CustomerSession,
) {
    // Associate snapshots with their session. A late refresh must not undo a newer edit or checkout.
    private class Snapshot(val bearer: String, val cart: Cart)
    private val current = MutableStateFlow<Snapshot?>(null)
    private val requests = Mutex()
    private var generation = 0L

    /** Gio hien tai; dang xuat thi thanh null ngay. */
    val cart: Flow<Cart?> = combine(current, session.accessTokens) { saved, token ->
        saved?.takeIf { token != null && it.bearer == "Bearer $token" }?.cart
    }

    fun snapshot(): Cart? = current.value?.takeIf { it.bearer == session.bearer() }?.cart

    suspend fun refresh(): CartOutcome = call { api.getCart(it) }

    suspend fun add(menuItemId: Long, quantity: Int, optionIds: List<Long>, replaceCart: Boolean, note: String? = null): CartOutcome =
        call { api.addItem(it, AddCartItemRequest(menuItemId, quantity, note, replaceCart, optionIds)) }

    suspend fun addCombo(comboId: Long, quantity: Int, replaceCart: Boolean, note: String? = null): CartOutcome =
        call { api.addCombo(it, AddComboRequest(comboId, quantity, note, replaceCart)) }

    suspend fun setQuantity(line: CartLine, quantity: Int): CartOutcome =
        if (quantity <= 0) call { api.removeItem(it, line.id) }
        else call { api.updateItem(it, line.id, UpdateCartItemRequest(quantity, line.note)) }

    suspend fun remove(lineId: Long): CartOutcome = call { api.removeItem(it, lineId) }

    /** Dat don xong: server da xoa gio, chi can xoa ban luu tren may. */
    fun markOrdered() {
        generation++
        current.value = null
    }

    private suspend fun call(request: suspend (String) -> Cart): CartOutcome {
        val bearer = session.bearer() ?: return CartOutcome.NeedLogin
        val started = generation
        return try {
            requests.withLock {
                if (session.bearer() != bearer) return CartOutcome.NeedLogin
                if (started != generation) return CartOutcome.Failed("Giỏ hàng đã thay đổi. Vui lòng tải lại.")
                val cart = request(bearer)
                if (session.bearer() != bearer) return CartOutcome.NeedLogin
                if (started != generation) return CartOutcome.Failed("Giỏ hàng đã thay đổi. Vui lòng tải lại.")
                current.value = Snapshot(bearer, cart)
                CartOutcome.Done(cart)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (error.httpStatus() == 401) {
                session.onUnauthorized(bearer)
                CartOutcome.NeedLogin
            } else {
                CartOutcome.Failed(error.userMessage("Không cập nhật được giỏ hàng"))
            }
        }
    }
}
