package vn.hutech.foodexpress.customer.orders.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import vn.hutech.foodexpress.customer.orders.data.api.CreateReviewRequest
import vn.hutech.foodexpress.customer.orders.data.api.OrderApiService
import vn.hutech.foodexpress.customer.orders.data.api.OrderSummary
import vn.hutech.foodexpress.customer.orders.data.api.ReviewResponse
import vn.hutech.foodexpress.customer.auth.CustomerSession
import vn.hutech.foodexpress.customer.common.httpStatus
import vn.hutech.foodexpress.customer.common.userMessage
import javax.inject.Inject

data class MyOrdersUiState(
    val isLoading: Boolean = false,
    val status: String? = null,
    val orders: List<OrderSummary> = emptyList(),
    val page: Int = 0,
    val totalPages: Int = 0,
    val error: String? = null,
)

sealed class ReviewState {
    data object Idle : ReviewState()
    data object Loading : ReviewState()
    data class Loaded(val review: ReviewResponse) : ReviewState()   // Đã có review
    data object NotFound : ReviewState()                            // Chưa review
    data object Submitting : ReviewState()
    data object Success : ReviewState()
    data class Error(val msg: String) : ReviewState()
}

@HiltViewModel
class MyOrdersViewModel @Inject constructor(
    private val api: OrderApiService,
    private val session: CustomerSession,
) : ViewModel() {

    // Token lay tu phien dang nhap cua khach (CustomerSession); man nay chi mo duoc sau khi dang nhap.
    private val bearer: String get() = session.bearer().orEmpty()

    private fun unauthorized(error: Throwable, sent: String) {
        if (error.httpStatus() == 401) session.onUnauthorized(sent)
    }

    private val _uiState = MutableStateFlow(MyOrdersUiState())
    val uiState: StateFlow<MyOrdersUiState> = _uiState

    private val _reviewState = MutableStateFlow<ReviewState>(ReviewState.Idle)
    val reviewState: StateFlow<ReviewState> = _reviewState

    private var listRequest: Job? = null

    // The navigation entry can keep this ViewModel while another screen changes the order.
    fun onResume() {
        listRequest?.cancel()
        loadOrders(_uiState.value.page, replace = true)
    }

    fun loadPage(page: Int) = loadOrders(page)

    fun filter(status: String?) {
        if (status == _uiState.value.status || _uiState.value.isLoading) return
        _uiState.value = MyOrdersUiState(status = status)
        loadOrders(0)
    }

    private fun loadOrders(page: Int, replace: Boolean = false) {
        if (!replace && _uiState.value.isLoading) return
        val selected = _uiState.value.status
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        val sent = bearer
        listRequest = viewModelScope.launch {
            runCatching {
                api.getMyOrders(
                    authorization = sent,
                    page = page,
                    size = 10,
                    status = selected,
                )
            }.onSuccess { resp ->
                if (!isActive) return@launch
                _uiState.value = MyOrdersUiState(
                    isLoading = false,
                    status = selected,
                    orders = resp.items,
                    page = resp.page,
                    totalPages = resp.totalPages,
                )
            }.onFailure { err ->
                if (!isActive) return@launch
                unauthorized(err, sent)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = err.userMessage("Lỗi tải đơn hàng"),
                )
            }
        }
    }

    fun loadReview(orderId: Long) {
        _reviewState.value = ReviewState.Loading
        viewModelScope.launch {
            runCatching { api.getOrderReview(bearer, orderId) }
                .onSuccess { _reviewState.value = ReviewState.Loaded(it) }
                .onFailure { _reviewState.value = ReviewState.NotFound }
        }
    }

    fun submitReview(orderId: Long, restaurantRating: Int, driverRating: Int?, comment: String?) {
        _reviewState.value = ReviewState.Submitting
        viewModelScope.launch {
            runCatching {
                api.createReview(
                    bearer, orderId,
                    CreateReviewRequest(restaurantRating, driverRating, comment?.takeIf { it.isNotBlank() })
                )
            }.onSuccess { _reviewState.value = ReviewState.Success }
                .onFailure { _reviewState.value = ReviewState.Error(it.userMessage("Lỗi gửi đánh giá")) }
        }
    }

    fun resetReviewState() { _reviewState.value = ReviewState.Idle }
}
