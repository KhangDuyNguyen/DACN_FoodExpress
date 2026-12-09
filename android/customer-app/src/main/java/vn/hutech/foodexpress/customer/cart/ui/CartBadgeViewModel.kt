package vn.hutech.foodexpress.customer.cart.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.customer.cart.Cart
import vn.hutech.foodexpress.customer.cart.CartRepository

/** So mon tren bieu tuong gio hang o man danh sach quan. */
@HiltViewModel
class CartBadgeViewModel @Inject constructor(private val repository: CartRepository) : ViewModel() {
    val cart: StateFlow<Cart?> = repository.cart.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun refresh() {
        viewModelScope.launch { repository.refresh() }
    }
}
