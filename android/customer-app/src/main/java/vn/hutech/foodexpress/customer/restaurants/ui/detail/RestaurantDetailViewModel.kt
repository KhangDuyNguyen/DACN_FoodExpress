package vn.hutech.foodexpress.customer.restaurants.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.customer.auth.CustomerSession
import vn.hutech.foodexpress.customer.cart.Cart
import vn.hutech.foodexpress.customer.cart.CartOutcome
import vn.hutech.foodexpress.customer.cart.CartRepository
import vn.hutech.foodexpress.customer.cart.needsReplaceConfirmation
import vn.hutech.foodexpress.customer.common.userMessage
import vn.hutech.foodexpress.customer.restaurants.data.model.ComboDto
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuItemDto
import vn.hutech.foodexpress.customer.restaurants.data.api.RestaurantApiService
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuDto
import vn.hutech.foodexpress.customer.restaurants.data.model.RestaurantDetailDto
import javax.inject.Inject

data class RestaurantDetailUiState(
    val isLoading: Boolean = true,
    val restaurant: RestaurantDetailDto? = null,
    val menu: MenuDto? = null,
    val error: String? = null,
    val selectedCategoryId: Long? = null,
)

/** Mon hoac combo dang cho them vao gio (khi phai hoi khach xoa gio cua quan khac). */
sealed interface PendingAdd {
    val name: String
    val quantity: Int
    val note: String?

    data class Item(val item: MenuItemDto, val optionIds: List<Long>, override val quantity: Int, override val note: String? = null) : PendingAdd {
        override val name: String get() = item.name
    }

    data class Combo(val combo: ComboDto, override val quantity: Int, override val note: String? = null) : PendingAdd {
        override val name: String get() = combo.name
    }
}

sealed interface DetailEvent {
    data object NeedLogin : DetailEvent
    data class ConfirmReplace(val pending: PendingAdd, val currentRestaurant: String) : DetailEvent
    data class Message(val text: String) : DetailEvent
}

@HiltViewModel
class RestaurantDetailViewModel @Inject constructor(
    private val api: RestaurantApiService,
    private val cartRepository: CartRepository,
    private val session: CustomerSession,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    // Fix 5: không dùng checkNotNull — xử lý gracefully thay vì crash
    private val restaurantId: Long? = savedStateHandle["restaurantId"]

    private val _uiState = MutableStateFlow(RestaurantDetailUiState())
    val uiState: StateFlow<RestaurantDetailUiState> = _uiState

    /** Gio hang hien tai (thanh "Xem gio hang" o cuoi man). */
    val cart: StateFlow<Cart?> = cartRepository.cart.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _event = MutableStateFlow<DetailEvent?>(null)
    val event: StateFlow<DetailEvent?> = _event

    private var adding = false

    fun consumeEvent() { _event.value = null }

    fun addToCart(item: MenuItemDto, optionIds: List<Long>, quantity: Int, replace: Boolean = false, note: String? = null) =
        add(PendingAdd.Item(item, optionIds, quantity, note), replace)

    fun addCombo(combo: ComboDto, quantity: Int = 1, replace: Boolean = false, note: String? = null) =
        add(PendingAdd.Combo(combo, quantity, note), replace)

    /** Them mon/combo vao gio. Gio dang co mon quan khac thi hoi truoc (replace = true sau khi khach dong y). */
    fun add(pending: PendingAdd, replace: Boolean = false) {
        val restaurantId = restaurantId ?: return
        if (session.bearer() == null) {
            _event.value = DetailEvent.NeedLogin
            return
        }
        if (_uiState.value.restaurant?.openStatus != "OPEN") {
            _event.value = DetailEvent.Message("Quán đang tạm đóng cửa")
            return
        }
        if (adding) return
        adding = true
        viewModelScope.launch {
            try {
                if (!replace) {
                    val current = cartRepository.snapshot() ?: when (val refreshed = cartRepository.refresh()) {
                        is CartOutcome.Done -> refreshed.cart
                        is CartOutcome.Failed -> {
                            _event.value = DetailEvent.Message(refreshed.message)
                            return@launch
                        }
                        CartOutcome.NeedLogin -> {
                            _event.value = DetailEvent.NeedLogin
                            return@launch
                        }
                    }
                    if (needsReplaceConfirmation(current, restaurantId)) {
                        _event.value = DetailEvent.ConfirmReplace(pending, current.restaurantName ?: "quán khác")
                        return@launch
                    }
                }
                val result = when (pending) {
                    is PendingAdd.Item -> cartRepository.add(pending.item.id, pending.quantity, pending.optionIds, replace, pending.note)
                    is PendingAdd.Combo -> cartRepository.addCombo(pending.combo.id, pending.quantity, replace, pending.note)
                }
                _event.value = when (result) {
                    is CartOutcome.Done -> DetailEvent.Message("Đã thêm ${pending.quantity} × ${pending.name} vào giỏ")
                    CartOutcome.NeedLogin -> DetailEvent.NeedLogin
                    is CartOutcome.Failed -> DetailEvent.Message(result.message)
                }
            } finally {
                adding = false
            }
        }
    }

    init {
        if (restaurantId == null) {
            _uiState.value = RestaurantDetailUiState(
                isLoading = false,
                error = "ID quán không hợp lệ. Vui lòng quay lại và thử lại.",
            )
        } else {
            load()
            if (session.bearer() != null) viewModelScope.launch { cartRepository.refresh() }
        }
    }

    fun retry() {
        if (restaurantId != null && !_uiState.value.isLoading) load()
    }

    fun selectCategory(categoryId: Long?) {
        _uiState.value = _uiState.value.copy(selectedCategoryId = categoryId)
    }

    private fun load() {
        if (restaurantId == null) return
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            runCatching {
                coroutineScope {
                    val detailDeferred = async { api.getRestaurantDetail(restaurantId) }
                    val menuDeferred = async { api.getRestaurantMenu(restaurantId) }
                    Pair(detailDeferred.await(), menuDeferred.await())
                }
            }.onSuccess { (detail, menu) ->
                _uiState.value = RestaurantDetailUiState(
                    isLoading = false,
                    restaurant = detail,
                    menu = menu,
                    selectedCategoryId = _uiState.value.selectedCategoryId?.takeIf { id -> menu.categories.any { it.id == id } },
                )
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = err.userMessage("Không tải được thông tin quán"),
                )
            }
        }
    }
}
