package vn.hutech.foodexpress.customer.restaurants.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import java.text.Normalizer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.hutech.foodexpress.customer.cart.Cart
import vn.hutech.foodexpress.customer.cart.ui.OptionPickerSheet
import vn.hutech.foodexpress.customer.common.formatVnd
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import vn.hutech.foodexpress.customer.CatalogImage
import vn.hutech.foodexpress.customer.cart.comboItemsText
import vn.hutech.foodexpress.customer.cart.comboSaving
import vn.hutech.foodexpress.customer.restaurants.data.model.ComboDto
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuItemDto

private val Orange = Color(0xFFFF6B35)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantDetailScreen(
    onBack: () -> Unit,
    onOpenCart: () -> Unit = {},
    onRequireLogin: () -> Unit = {},
    viewModel: RestaurantDetailViewModel = hiltViewModel(),
    initialItemId: Long? = null,
    initialComboId: Long? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val event by viewModel.event.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var picking by remember { mutableStateOf<MenuItemDto?>(null) }

    var comboPicking by remember { mutableStateOf<ComboDto?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var opened by rememberSaveable(initialItemId, initialComboId) { mutableStateOf(false) }
    val open = state.restaurant?.openStatus == "OPEN"

    LaunchedEffect(state.menu, initialItemId, initialComboId) {
        val menu = state.menu ?: return@LaunchedEffect
        if (opened || (initialItemId == null && initialComboId == null)) return@LaunchedEffect
        opened = true
        if (!open) {
            snackbar.showSnackbar("Quán đang tạm đóng cửa")
            return@LaunchedEffect
        }
        val item = menu.categories.flatMap { it.items }.find { it.id == initialItemId && it.isAvailable }
        val combo = menu.comboList.find { it.id == initialComboId && it.isAvailable }
        when {
            item != null -> picking = item
            combo != null -> comboPicking = combo
            else -> snackbar.showSnackbar("Món này hiện không khả dụng")
        }
    }
    LaunchedEffect(event) {
        when (val e = event) {
            DetailEvent.NeedLogin -> { viewModel.consumeEvent(); onRequireLogin() }
            is DetailEvent.Message -> { snackbar.showSnackbar(e.text); viewModel.consumeEvent() }
            else -> Unit
        }
    }
    (event as? DetailEvent.ConfirmReplace)?.let { confirm ->
        AlertDialog(
            onDismissRequest = viewModel::consumeEvent,
            title = { Text("Đổi quán?") },
            text = { Text("Giỏ hàng đang có món của \"${confirm.currentRestaurant}\". Xóa giỏ cũ để thêm món của quán này?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.consumeEvent()
                    viewModel.add(confirm.pending, replace = true)
                }) { Text("Xóa giỏ cũ", color = Orange) }
            },
            dismissButton = { TextButton(onClick = viewModel::consumeEvent) { Text("Giữ giỏ cũ") } },
        )
    }
    picking?.let { item ->
        OptionPickerSheet(
            item = item,
            onDismiss = { picking = null },
            onConfirm = { optionIds, quantity, note ->
                picking = null
                viewModel.addToCart(item, optionIds, quantity, note = note)
            },
        )
    }
    comboPicking?.let { combo ->
        // Reuse the quantity and note controls. Only the combo ID is sent to the cart.
        OptionPickerSheet(
            item = MenuItemDto(
                id = combo.id, name = combo.name, imageUrl = combo.imageUrl, price = combo.price,
                description = listOfNotNull(comboItemsText(combo), combo.description).joinToString("\n"),
            ),
            onDismiss = { comboPicking = null },
            onConfirm = { _, quantity, note ->
                comboPicking = null
                viewModel.addCombo(combo, quantity, note = note)
            },
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            val current = cart
            if (current != null && !current.isEmpty && current.restaurantId == state.restaurant?.id) {
                CartBar(current, onOpenCart)
            }
        },
        topBar = {
            TopAppBar(
                title = { Text(state.restaurant?.name ?: "Chi tiết quán", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
            )
        },
        containerColor = Color(0xFFF8F9FA),
    ) { padding ->
        when {
            state.isLoading && state.restaurant == null -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Orange)
            }

            state.error != null && state.restaurant == null -> Column(
                Modifier.fillMaxSize().padding(padding).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("😕", fontSize = 48.sp)
                Spacer(Modifier.height(8.dp))
                Text(state.error ?: "Lỗi kết nối", color = Color.Gray)
                Spacer(Modifier.height(12.dp))
                Button(onClick = viewModel::retry) { Text("Thử lại") }
            }

            else -> {
                val restaurant = state.restaurant!!
                val menu = state.menu
                val categories = menu?.categories ?: emptyList()
                val selected = state.selectedCategoryId
                val filter = remember(query) { menuSearchKey(query) }
                val selectedItems = remember(menu, selected, filter) {
                    categories.filter { selected == null || selected == it.id }
                        .flatMap { it.items }.filter { menuSearchKey(it.name).contains(filter) }
                }
                val combos = remember(menu, selected, filter) {
                    if (selected != null) emptyList()
                    else menu?.comboList.orEmpty().filter { menuSearchKey(it.name).contains(filter) }
                }
                androidx.compose.material3.pulltorefresh.PullToRefreshBox(state.isLoading, viewModel::retry, Modifier.padding(padding)) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        if (state.error != null) item {
                            TextButton(onClick = viewModel::retry) { Text("Chưa cập nhật được thực đơn · Thử lại") }
                        }
                        // Cover image
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(152.dp)
                                    .background(Color(0xFFE0E0E0)),
                            ) {
                                if (restaurant.coverUrl != null) {
                                    CatalogImage(
                                        model = restaurant.coverUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().alpha(if (open) 1f else 0.55f),
                                    )
                                }
                                // Open status badge
                                val isOpen = restaurant.openStatus == "OPEN"
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(12.dp)
                                        .background(
                                            if (isOpen) Color(0xFF2E7D32) else Color(0xFFC62828),
                                            RoundedCornerShape(8.dp),
                                        )
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        if (isOpen) "Đang mở" else "Tạm đóng cửa",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }

                        // Info section
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White)
                                    .padding(16.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CatalogImage(restaurant.logoUrl, null, ContentScale.Fit,
                                        Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(restaurant.name, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                        if (restaurant.cuisines.isNotEmpty()) {
                                            Text(restaurant.cuisines.joinToString(" · ") { it.name }, color = Orange, fontSize = 13.sp)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                val facts = listOfNotNull(
                                    if (restaurant.ratingCount > 0) "★ %.1f (%d)".format(restaurant.avgRating, restaurant.ratingCount) else null,
                                    restaurant.prepTimeMinutes.takeIf { it > 0 }?.let { "Chuẩn bị $it phút" },
                                    restaurant.minOrderAmount.takeIf { it > 0 }?.let { "Tối thiểu ${formatVnd(it)}" },
                                )
                                if (facts.isNotEmpty()) Text(facts.joinToString("  ·  "), fontSize = 13.sp)
                                Text(restaurant.address, fontSize = 13.sp, color = Color.DarkGray)
                                if (!restaurant.phone.isNullOrBlank()) {
                                    Text("📞 ${restaurant.phone}", fontSize = 13.sp, color = Color.Gray)
                                }
                                if (!restaurant.description.isNullOrBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(restaurant.description, fontSize = 13.sp, color = Color(0xFF555555))
                                }
                            }
                        }

                        item {
                            OutlinedTextField(
                                value = query, onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(18.dp), singleLine = true,
                                placeholder = { Text("Tìm trong thực đơn") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Xóa tìm kiếm")
                                    }
                                },
                            )
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MenuFilter("Tất cả", selected == null) { viewModel.selectCategory(null) }
                                categories.forEach { cat ->
                                    MenuFilter(cat.name, selected == cat.id) { viewModel.selectCategory(cat.id) }
                                }
                            }
                        }
                        if (menu != null && combos.isNotEmpty()) {
                            item {
                                Text(
                                    "Combo",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
                                )
                            }
                            items(combos, key = { "combo-${it.id}" }) { combo ->
                                ComboCard(
                                    combo = combo,
                                    saving = comboSaving(combo, menu),
                                    onAdd = { comboPicking = combo },
                                    open = open,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                )
                            }
                        }

                        if (selectedItems.isNotEmpty()) {
                            item {
                                Text("Thực đơn · ${selectedItems.size} món", fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                            }
                        }
                        items(selectedItems, key = { it.id }) { item ->
                            MenuItemCard(
                                item = item,
                                open = open,
                                onAdd = { picking = item },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }

                        if (selectedItems.isEmpty() && combos.isEmpty() && !state.isLoading) {
                            item {
                                Text(
                                    if (filter.isNotEmpty()) "Không tìm thấy món phù hợp." else "Hiện chưa có món.",
                                    color = Color.Gray,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun menuSearchKey(value: String): String =
    Normalizer.normalize(value.trim().lowercase(), Normalizer.Form.NFD)
        .filterNot { it.category == CharCategory.NON_SPACING_MARK }.replace('đ', 'd')

@Composable
private fun MenuFilter(name: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(name) },
        shape = RoundedCornerShape(18.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Color(0xFFFFECDD), selectedLabelColor = Color(0xFF9B3700),
        ),
    )
}

@Composable
private fun MenuItemCard(item: MenuItemDto, open: Boolean, onAdd: () -> Unit, modifier: Modifier) {
    MenuCard(
        item.name, item.imageUrl, item.price, item.description.orEmpty(), item.isAvailable,
        open, onAdd, modifier, hint = item.optionGroups.joinToString(" · ") { it.name },
    )
}

@Composable
internal fun ComboCard(
    combo: ComboDto,
    saving: Long,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    open: Boolean = true,
) {
    MenuCard(
        combo.name, combo.imageUrl, combo.price, comboItemsText(combo), combo.isAvailable,
        open, onAdd, modifier, hint = if (saving > 0) "Tiết kiệm ${formatVnd(saving)}" else "",
        combo = true,
    )
}

@Composable
private fun MenuCard(
    name: String, image: String?, price: Long, description: String, available: Boolean,
    open: Boolean, onAdd: () -> Unit, modifier: Modifier, hint: String, combo: Boolean = false,
) {
    val enabled = available && open
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (combo) Color(0xFFFFF2E6) else Color.White)
            .clickable(enabled = enabled, onClickLabel = "Chọn $name", onClick = onAdd)
            .padding(12.dp),
    ) {
        CatalogImage(image, null, ContentScale.Crop,
            Modifier.size(86.dp).clip(RoundedCornerShape(12.dp)).alpha(if (enabled) 1f else 0.5f))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            if (description.isNotBlank()) {
                Text(description, fontSize = 13.sp, color = Color.DarkGray, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            if (hint.isNotBlank()) {
                Text(hint, fontSize = 12.sp, color = if (combo) Color(0xFF23713B) else Color(0xFF9B3700))
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(formatVnd(price), fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                if (enabled) {
                    Button(
                        onClick = onAdd, colors = ButtonDefaults.buttonColors(containerColor = Orange),
                        modifier = Modifier.heightIn(min = 40.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) { Text("+ Thêm", fontSize = 13.sp) }
                }
            }
            if (!enabled) Text(if (!available) "Hết món" else "Tạm đóng cửa", color = Color(0xFF9F2C22), fontSize = 13.sp)
        }
    }
}

/** Thanh cuoi man: so mon trong gio + tong tien, bam de mo gio hang. */
@Composable
private fun CartBar(cart: Cart, onOpenCart: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("🛒 ${cart.itemCount} món trong giỏ", fontWeight = FontWeight.SemiBold)
            Text(formatVnd(cart.subtotal), color = Orange, fontWeight = FontWeight.Bold)
        }
        Button(onClick = onOpenCart, colors = ButtonDefaults.buttonColors(containerColor = Orange)) {
            Text("Xem giỏ hàng")
        }
    }
}
