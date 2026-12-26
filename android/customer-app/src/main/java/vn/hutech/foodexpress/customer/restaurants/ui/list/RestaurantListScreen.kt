package vn.hutech.foodexpress.customer.restaurants.ui.list

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.core.notification.InboxBell
import vn.hutech.foodexpress.customer.CatalogImage
import vn.hutech.foodexpress.customer.checkout.ui.requestCurrentLocation
import vn.hutech.foodexpress.customer.common.formatVnd
import vn.hutech.foodexpress.customer.restaurants.data.model.RestaurantSummaryDto

private val Orange = Color(0xFF16A34A)
private val Ink = Color(0xFF14243C)
private val Muted = Color(0xFF546276)

@Composable
fun RestaurantListScreen(
    onRestaurantClick: (Long) -> Unit,
    onOrdersClick: () -> Unit = {},
    viewModel: RestaurantListViewModel = hiltViewModel(),
    unreadNotifications: Int? = null,
    onNotificationsClick: (() -> Unit)? = null,
    cartCount: Int = 0,
    onCartClick: (() -> Unit)? = null,
    onProfileClick: (() -> Unit)? = null,
    onAssistantClick: (() -> Unit)? = null,
    onAddressClick: () -> Unit = {},
    onOpenDish: ((Long, Long) -> Unit)? = null,
    onOpenCombo: ((Long, Long) -> Unit)? = null,
    header: (@Composable (List<RestaurantSummaryDto>, String) -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val explore: () -> Unit = {
        focus.clearFocus()
        scope.launch { list.animateScrollToItem(2) }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onReturn() }
    val dishes = remember(state.restaurants, state.menus, state.keyword, state.menuLimit) { discover(state) }

    Scaffold(
        topBar = {
            Row(
                Modifier.fillMaxWidth().background(Color.White).statusBarsPadding().padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).clickable(onClick = onAddressClick).padding(vertical = 5.dp)) {
                    Text(buildAnnotatedString {
                        append("Food")
                        withStyle(SpanStyle(color = Orange)) { append("Express") }
                    }, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocationOn, null, Modifier.size(15.dp), tint = Orange)
                        Text(state.address?.takeIf { it.isNotBlank() } ?: "Địa chỉ giao hàng",
                            color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false))
                        Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(18.dp), tint = Ink)
                    }
                }
                if (onNotificationsClick != null) InboxBell(Orange, unreadNotifications, onNotificationsClick)
                if (onCartClick != null) {
                    IconButton(onClick = onCartClick) {
                        BadgedBox(badge = {
                            if (cartCount > 0) Badge(containerColor = Orange, contentColor = Color.White) {
                                Text(cartCount.toString())
                            }
                        }) { Icon(Icons.Rounded.ShoppingCart, "Giỏ hàng", tint = Ink) }
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                val colors = NavigationBarItemDefaults.colors(
                    indicatorColor = Color(0xFFDCFCE7), selectedIconColor = Orange, selectedTextColor = Orange,
                    unselectedIconColor = Muted, unselectedTextColor = Muted,
                )
                NavigationBarItem(true, { scope.launch { list.animateScrollToItem(0) } },
                    { Icon(Icons.Rounded.Home, null) }, label = { Text("Trang chủ") }, colors = colors)
                NavigationBarItem(false, onOrdersClick, { Icon(Icons.Rounded.ReceiptLong, null) },
                    label = { Text("Đơn hàng") }, colors = colors)
                if (onAssistantClick != null) NavigationBarItem(false, onAssistantClick,
                    { Icon(Icons.Rounded.ChatBubbleOutline, null) }, label = { Text("Trợ lý") }, colors = colors)
                if (onProfileClick != null) NavigationBarItem(false, onProfileClick, { Icon(Icons.Rounded.Person, null) },
                    label = { Text("Tài khoản") }, colors = colors)
            }
        },
        containerColor = Color(0xFFF7F8FA),
    ) { padding ->
        androidx.compose.material3.pulltorefresh.PullToRefreshBox(state.isLoading && state.restaurants.isNotEmpty(), viewModel::refreshVisible, Modifier.padding(padding)) {
            LazyColumn(
                state = list, modifier = Modifier.fillMaxSize().consumeWindowInsets(padding).imePadding(),
                contentPadding = PaddingValues(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item("search") {
                    Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = state.keyword, onValueChange = viewModel::onKeywordChange,
                            modifier = Modifier.weight(1f).background(Color.White, RoundedCornerShape(16.dp)),
                            placeholder = { Text("Tìm món, quán…", maxLines = 1, fontSize = 14.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            trailingIcon = if (state.keyword.isBlank()) null else ({
                                IconButton(onClick = { viewModel.onKeywordChange("") }) { Icon(Icons.Rounded.Close, "Xóa") }
                            }),
                            singleLine = true, shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                        )
                        NearbyControl(state.nearby, viewModel::setNearby)
                    }
                }
                item("campaigns") {
                    CustomerPromoCarousel(
                        onExplore = explore,
                        onCombo = state.combo?.let { (shop, id) ->
                            { onOpenCombo?.invoke(shop, id) ?: onRestaurantClick(shop) }
                        },
                        onVoucher = onCartClick ?: explore,
                        onOrders = onOrdersClick,
                    )
                }
                item("cuisine") {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Ink, selectedLabelColor = Color.White, containerColor = Color.White,
                        )
                        FilterChip(state.selectedCuisineId == null, { viewModel.onCuisineSelected(null) },
                            { Text("Tất cả") }, colors = colors, shape = CircleShape)
                        state.cuisines.forEach { cuisine ->
                            FilterChip(state.selectedCuisineId == cuisine.id, { viewModel.onCuisineSelected(cuisine.id) },
                                { Text(cuisine.name) }, colors = colors, shape = CircleShape)
                        }
                    }
                    SectionTitle(if (state.nearby) "Quán gần bạn" else "Khám phá quán")
                    if (state.nearby) Text("Khoảng cách đường chim bay", color = Muted, fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp))
                }
                if (state.error != null) item {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(state.error.orEmpty(), Modifier.weight(1f))
                        TextButton(onClick = viewModel::retry) { Text("Thử lại") }
                    }
                }
                if (state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Orange) }
                if (state.restaurants.isEmpty() && !state.isLoading && state.error == null) item {
                    Text("Chưa có quán phù hợp. Hãy thử từ khóa hoặc danh mục khác.",
                        color = Muted, modifier = Modifier.padding(16.dp))
                }
                if (state.restaurants.isNotEmpty()) {
                    item("shops") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.restaurants, key = { it.id }) { shop ->
                                RestaurantCard(shop) { onRestaurantClick(shop.id) }
                            }
                            if (state.hasMore) item {
                                TextButton(onClick = viewModel::loadMore, enabled = !state.isLoading) { Text("Xem thêm quán") }
                            }
                        }
                    }
                    if (header != null) item("suggestions") { header(state.restaurants, state.keyword) }
                    item("discover") { SectionTitle("Khám phá món ngon") }
                    items(dishes.chunked(2), key = { "dish-" + it.first().second.id }) { row ->
                        Row(Modifier.padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { (shop, dish) ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.White)
                                    .clickable { onOpenDish?.invoke(shop.id, dish.id) ?: onRestaurantClick(shop.id) }) {
                                    CatalogImage(dish.imageUrl, dish.name, ContentScale.Crop, Modifier.fillMaxWidth().aspectRatio(1.6f))
                                    Column(Modifier.padding(10.dp)) {
                                        Text(dish.name, color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                                            maxLines = 2, minLines = 2, lineHeight = 18.sp, overflow = TextOverflow.Ellipsis)
                                        Text(shop.name, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.clickable { onRestaurantClick(shop.id) })
                                        Text(formatVnd(dish.price), color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    item("more") {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            when {
                                state.menusLoading -> LinearProgressIndicator(color = Orange)
                                state.menuFailed -> {
                                    Text("Một số thực đơn chưa tải được.", color = Muted)
                                    TextButton(onClick = { viewModel.loadMenus() }) { Text("Thử lại") }
                                }
                                else -> {
                                    if (dishes.isEmpty()) Text("Chưa có món phù hợp trong thực đơn đã tải.", color = Muted)
                                    if (state.restaurants.count { it.openStatus == "OPEN" } > state.menuLimit) {
                                        OutlinedButton(onClick = { viewModel.loadMenus(more = true) }) { Text("Xem thêm món", color = Orange) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NearbyControl(enabled: Boolean, onPoint: (Pair<Double, Double>?) -> Unit) {
    val context = LocalContext.current
    var cancel by remember { mutableStateOf<(() -> Unit)?>(null) }
    var waiting by remember { mutableStateOf(false) }
    fun failed() {
        waiting = false
        android.widget.Toast.makeText(context, "Không lấy được vị trí. Kiểm tra quyền và GPS rồi thử lại.",
            android.widget.Toast.LENGTH_LONG).show()
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.none { it }) failed() else {
            cancel = requestCurrentLocation(context) { fix ->
                if (fix == null) failed() else {
                    waiting = false
                    onPoint(fix.latitude to fix.longitude)
                }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { cancel?.invoke() } }
    TextButton(onClick = {
        if (enabled) onPoint(null) else {
            waiting = true
            request.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }, enabled = !waiting) {
        if (waiting) CircularProgressIndicator(Modifier.size(22.dp), color = Orange) else {
            Icon(if (enabled) Icons.Rounded.Close else Icons.Rounded.MyLocation, null, Modifier.size(18.dp), tint = Orange)
            Text(" Gần tôi", color = Ink)
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, fontWeight = FontWeight.Bold, color = Ink, fontSize = 18.sp,
        modifier = Modifier.padding(start = 16.dp, top = 4.dp))
}

@Composable
private fun RestaurantCard(shop: RestaurantSummaryDto, onClick: () -> Unit) {
    val open = shop.openStatus == "OPEN"
    val front = storefront(shop.logoUrl)
    Column(Modifier.width(238.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).clickable(onClick = onClick)) {
        Box {
            CatalogImage(front ?: shop.logoUrl, shop.name, if (front == null) ContentScale.Fit else ContentScale.Crop,
                Modifier.fillMaxWidth().height(107.dp))
            Text(if (open) "Đang mở" else "Tạm đóng", color = Color.White, fontSize = 11.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.padding(9.dp)
                    .background(if (open) Color(0xFF15804D) else Muted, CircleShape).padding(horizontal = 9.dp, vertical = 3.dp))
        }
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            CatalogImage(shop.logoUrl, null, ContentScale.Fit, Modifier.size(40.dp).clip(CircleShape))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(shop.name, color = Ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val details = buildList {
                    shop.distanceKm?.let { add(String.format("%.1f km", it)) }
                    if (shop.ratingCount > 0) add(String.format("★ %.1f", shop.avgRating))
                    if (shop.prepTimeMinutes > 0) add("Soạn ${shop.prepTimeMinutes} phút")
                    if (isEmpty()) shop.cuisineName?.let { add(it) }
                }
                Text(details.joinToString(" · "), color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
