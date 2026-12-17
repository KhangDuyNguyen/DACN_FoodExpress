package vn.hutech.foodexpress.customer.restaurants.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.customer.restaurants.data.api.RestaurantApiService
import vn.hutech.foodexpress.customer.restaurants.data.model.CuisineDto
import vn.hutech.foodexpress.customer.restaurants.data.model.RestaurantSummaryDto
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.collectLatest
import vn.hutech.foodexpress.customer.account.AccountApi
import vn.hutech.foodexpress.customer.auth.CustomerSession
import vn.hutech.foodexpress.customer.checkout.defaultAddress
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuDto
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuItemDto

data class RestaurantListUiState(
    val isLoading: Boolean = false,
    val restaurants: List<RestaurantSummaryDto> = emptyList(),
    val cuisines: List<CuisineDto> = emptyList(),
    val selectedCuisineId: Int? = null,
    val keyword: String = "",
    val error: String? = null,
    val hasMore: Boolean = false,  // Fix 7: default false tránh trigger loadMore sớm
    val page: Int = 0,
    val nearby: Boolean = false,
    val address: String? = null,
    val menus: Map<Long, MenuDto> = emptyMap(),
    val menusLoading: Boolean = false,
    val menuFailed: Boolean = false,
    val menuLimit: Int = 2,
    val combo: Pair<Long, Long>? = null,
)

@HiltViewModel
class RestaurantListViewModel @Inject constructor(
    private val api: RestaurantApiService,
    private val account: AccountApi,
    private val session: CustomerSession,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RestaurantListUiState())
    val uiState: StateFlow<RestaurantListUiState> = _uiState

    private var restaurantRequest: Job? = null

    private var menuRequest: Job? = null
    private var addressRequest: Job? = null
    private var location: Pair<Double, Double>? = null
    private var lastRefresh = 0L

    fun setNearby(point: Pair<Double, Double>?) {
        location = point
        _uiState.value = _uiState.value.copy(nearby = point != null)
        retry()
    }

    fun onReturn() {
        val elapsed = android.os.SystemClock.elapsedRealtime() - lastRefresh
        if (elapsed >= 15_000 && !_uiState.value.isLoading) retry()
        refreshAddress()
    }

    private fun refreshAddress() {
        addressRequest?.cancel()
        val bearer = session.bearer() ?: return
        addressRequest = viewModelScope.launch {
            val address = runCatching { defaultAddress(account.addresses(bearer)) }.getOrNull()
            ensureActive()
            if (bearer == session.bearer()) _uiState.value = _uiState.value.copy(address = address?.addressLine)
        }
    }

    init {
        viewModelScope.launch {
            session.accessTokens.collectLatest {
                _uiState.value = _uiState.value.copy(address = null)
                refreshAddress()
            }
        }
        loadCuisines()
        loadRestaurants(reset = true, keyword = "", cuisineId = null)
    }

    // Match the Web discovery strategy. Fetch only a pair of menus per expansion.
    fun loadMenus(more: Boolean = false) {
        val state = _uiState.value
        val limit = state.menuLimit + if (more) 2 else 0
        val shops = state.restaurants.filter { it.openStatus == "OPEN" }.take(limit)
        val missing = shops.filter { it.id !in state.menus }
        if (missing.isEmpty()) return
        menuRequest?.cancel()
        _uiState.value = state.copy(menusLoading = true, menuFailed = false, menuLimit = limit)
        menuRequest = viewModelScope.launch {
            val fresh = missing.map { shop ->
                async {
                    runCatching { api.getRestaurantMenu(shop.id) }.getOrNull()
                        ?.takeIf { it.restaurantId == shop.id }
                }
            }.awaitAll().filterNotNull()
            ensureActive()
            val menus = state.menus + fresh.associateBy { it.restaurantId }
            val combo = shops.take(2).firstNotNullOfOrNull { shop ->
                val menu = menus[shop.id] ?: return@firstNotNullOfOrNull null
                menu.comboList.firstOrNull {
                    it.enabled && it.isAvailable && vn.hutech.foodexpress.customer.cart.comboSaving(it, menu) > 0
                }
                    ?.let { shop.id to it.id }
            }
            _uiState.value = _uiState.value.copy(
                menus = menus, menusLoading = false, menuFailed = fresh.size < missing.size,
                combo = if (state.keyword.isBlank() && state.selectedCuisineId == null && !state.nearby)
                    combo else state.combo,
            )
        }
    }

    fun onKeywordChange(kw: String) {
        if (kw == _uiState.value.keyword) return
        _uiState.value = _uiState.value.copy(keyword = kw)
        loadRestaurants(reset = true, keyword = kw, cuisineId = _uiState.value.selectedCuisineId, typing = true)
    }

    fun onCuisineSelected(cuisineId: Int?) {
        val kw = _uiState.value.keyword
        _uiState.value = _uiState.value.copy(selectedCuisineId = cuisineId)
        // Fix 3: truyền cuisineId trực tiếp vào hàm
        loadRestaurants(reset = true, keyword = kw, cuisineId = cuisineId)
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || !state.hasMore) return
        loadRestaurants(reset = false, keyword = state.keyword, cuisineId = state.selectedCuisineId)
    }

    fun refreshVisible() {
        val state = _uiState.value
        if (!state.isLoading && !state.menusLoading)
            loadRestaurants(reset = true, keyword = state.keyword, cuisineId = state.selectedCuisineId, preserve = true)
    }

    fun retry() {
        val state = _uiState.value
        if (state.cuisines.isEmpty()) loadCuisines()
        loadRestaurants(reset = true, keyword = state.keyword, cuisineId = state.selectedCuisineId)
    }

    private fun loadCuisines() {
        viewModelScope.launch {
            runCatching { api.getCuisines() }
                .onSuccess { _uiState.value = _uiState.value.copy(cuisines = it) }
        }
    }

    // Fix 3: keyword và cuisineId truyền trực tiếp — không đọc từ stale state snapshot
    private fun loadRestaurants(reset: Boolean, keyword: String, cuisineId: Int?, typing: Boolean = false, preserve: Boolean = false) {
        restaurantRequest?.cancel()
        val currentPage = if (reset) 0 else _uiState.value.page
        val currentList = if (reset) emptyList() else _uiState.value.restaurants

        if (reset && !preserve) {
            menuRequest?.cancel()
            _uiState.value = _uiState.value.copy(
                restaurants = emptyList(), menus = emptyMap(), menusLoading = false,
                menuFailed = false, menuLimit = 2, hasMore = false,
            )
        }
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)

        restaurantRequest = viewModelScope.launch {
            if (typing) delay(400)
            runCatching {
                api.searchRestaurants(
                    keyword = keyword.takeIf { it.isNotBlank() },
                    cuisineId = cuisineId,
                    page = currentPage,
                    size = 20,
                    lat = location?.first,
                    lng = location?.second,
                )
            }.onSuccess { resp ->
                ensureActive()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    menus = if (preserve) emptyMap() else _uiState.value.menus,
                    restaurants = (currentList + resp.data).distinctBy { it.id },
                    page = currentPage + 1,
                    // Fix 4: dùng totalPages thay vì so sánh size
                    hasMore = (currentPage + 1) < resp.totalPages,
                )
                lastRefresh = android.os.SystemClock.elapsedRealtime()
                if (reset) loadMenus()
            }.onFailure { err ->
                ensureActive()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = restaurantLoadError(err),
                )
            }
        }
    }
}

internal fun restaurantLoadError(error: Throwable): String = when (error) {
    is java.net.SocketTimeoutException -> "Tải danh sách quán quá lâu. Vui lòng thử lại."
    is java.io.IOException -> "Không thể kết nối. Hãy kiểm tra mạng và thử lại."
    else -> "Chưa tải được danh sách quán. Vui lòng thử lại."
}

private val marks = Regex("\\p{M}+")
private fun String.foldVietnamese() = java.text.Normalizer.normalize(lowercase(), java.text.Normalizer.Form.NFD)
    .replace(marks, "").replace('đ', 'd')

internal fun matchesDish(search: String, shop: String, dish: String): Boolean {
    val term = search.trim().foldVietnamese()
    return term.isEmpty() || term in shop.foldVietnamese() || term in dish.foldVietnamese()
}

internal fun discover(state: RestaurantListUiState): List<Pair<RestaurantSummaryDto, MenuItemDto>> {
    val seen = mutableSetOf<Long>()
    val menus = state.restaurants.filter { it.openStatus == "OPEN" }.take(state.menuLimit).map { shop ->
        state.menus[shop.id]?.takeIf { it.restaurantId == shop.id }?.categories.orEmpty()
            .flatMap { it.items }.filter { it.isAvailable && matchesDish(state.keyword, shop.name, it.name) && seen.add(it.id) }
            .map { shop to it }
    }
    return menus.chunked(2).flatMap { pair ->
        (0 until pair.maxOf { it.size }).flatMap { index -> pair.mapNotNull { it.getOrNull(index) } }
    }
}

internal fun storefront(logo: String?): String? {
    val path = logo?.substringBefore('?')?.substringBefore('#') ?: return null
    val slug = Regex("""(?:https?://[^/]+)?/catalog/goal3/([a-z]+)-logo\.png""")
        .matchEntire(path)?.groupValues?.get(1) ?: return null
    return "/catalog/goal3/$slug-front.webp"
}
