package vn.hutech.foodexpress.customer.restaurants.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
) {
    val state by viewModel.uiState.collectAsState()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val event by viewModel.event.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var picking by remember { mutableStateOf<MenuItemDto?>(null) }

    LaunchedEffect(event) {
        when (val e = event) {
            DetailEvent.NeedLogin -> { viewModel.consumeEvent(); onRequireLogin() }
            is DetailEvent.Message -> { viewModel.consumeEvent(); snackbar.showSnackbar(e.text) }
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
            onConfirm = { optionIds, quantity ->
                picking = null
                viewModel.addToCart(item, optionIds, quantity)
            },
        )
    }
    val onAdd: (MenuItemDto) -> Unit = { item ->
        if (item.optionGroups.isEmpty()) viewModel.addToCart(item, emptyList(), 1) else picking = item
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
                title = { Text(state.restaurant?.name ?: "Chi tiết quán", maxLines = 1) },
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
            state.isLoading -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Orange)
            }

            state.error != null -> Column(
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
                val selectedCatId = state.selectedCategoryId ?: categories.firstOrNull()?.id
                val selectedItems = categories.find { it.id == selectedCatId }?.items ?: emptyList()

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    // Cover image
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .background(Color(0xFFE0E0E0)),
                        ) {
                            if (restaurant.coverUrl != null) {
                                CatalogImage(
                                    model = restaurant.coverUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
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
                                    if (isOpen) "🟢 Đang mở" else "🔴 Đã đóng",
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
                            Text(
                                text = restaurant.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                            )
                            if (restaurant.cuisines.isNotEmpty()) {
                                Text(
                                    text = restaurant.cuisines.joinToString(" · ") { it.name },
                                    color = Orange,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text("⭐ ${String.format("%.1f", restaurant.avgRating)} (${restaurant.ratingCount})", fontSize = 13.sp)
                                Text("🕐 ${restaurant.prepTimeMinutes} phút", fontSize = 13.sp)
                                Text("💳 Min ${restaurant.minOrderAmount / 1000}k", fontSize = 13.sp)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("📍 ${restaurant.address}", fontSize = 13.sp, color = Color.Gray)
                            if (!restaurant.phone.isNullOrBlank()) {
                                Text("📞 ${restaurant.phone}", fontSize = 13.sp, color = Color.Gray)
                            }
                            if (!restaurant.description.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(restaurant.description, fontSize = 13.sp, color = Color(0xFF555555))
                            }
                        }
                    }

                    // Combo cua quan (dat truoc thuc don de khach thay ngay)
                    val combos = menu?.comboList.orEmpty()
                    if (menu != null && combos.isNotEmpty()) {
                        item {
                            Text(
                                "🎁 Combo tiết kiệm",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
                            )
                        }
                        items(combos, key = { "combo-${it.id}" }) { combo ->
                            ComboCard(
                                combo = combo,
                                saving = comboSaving(combo, menu),
                                onAdd = { viewModel.addCombo(combo) },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }
                    }

                    // Menu category tabs
                    if (categories.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Thực đơn",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                            val selectedIndex = categories.indexOfFirst { it.id == selectedCatId }.coerceAtLeast(0)
                            ScrollableTabRow(
                                selectedTabIndex = selectedIndex,
                                containerColor = Color.White,
                                contentColor = Orange,
                                edgePadding = 8.dp,
                            ) {
                                categories.forEachIndexed { idx, cat ->
                                    Tab(
                                        selected = idx == selectedIndex,
                                        onClick = { viewModel.selectCategory(cat.id) },
                                        text = { Text("${cat.name} (${cat.items.size})") },
                                    )
                                }
                            }
                        }
                    }

                    // Menu items
                    items(selectedItems, key = { it.id }) { item ->
                        MenuItemCard(
                            item = item,
                            onAdd = { onAdd(item) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }

                    if (selectedItems.isEmpty() && !state.isLoading) {
                        item {
                            Text(
                                "Nhóm món này chưa có món ăn.",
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

@Composable
private fun MenuItemCard(
    item: MenuItemDto,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(10.dp)),
    ) {
        Row(modifier = Modifier.padding(12.dp)) {
            // Item image
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFF5F5F5)),
                contentAlignment = Alignment.Center,
            ) {
                if (item.imageUrl != null) {
                    CatalogImage(
                        model = item.imageUrl,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                    )
                } else {
                    Text("🍴", fontSize = 28.sp)
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!item.description.isNullOrBlank()) {
                            Text(
                                text = item.description,
                                fontSize = 12.sp,
                                color = Color.Gray,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                    if (!item.isAvailable) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFEEEEEE), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text("Hết món", fontSize = 11.sp, color = Color.Gray)
                        }
                    }
                }

                // Option groups summary
                if (item.optionGroups.isNotEmpty()) {
                    Text(
                        text = item.optionGroups.joinToString(", ") { it.name },
                        fontSize = 11.sp,
                        color = Orange,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${item.price.toLocaleString()}đ",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Orange,
                    )
                    if (item.isAvailable) {
                        Button(
                            onClick = onAdd,
                            colors = ButtonDefaults.buttonColors(containerColor = Orange),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp),
                        ) {
                            Text("+ Thêm", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        if (!item.isAvailable) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
            )
        }
    }
}

/** The combo: ten, cac mon trong combo, so tien tiet kiem so voi mua le, gia combo. */
@Composable
internal fun ComboCard(
    combo: ComboDto,
    saving: Long,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFFFFF4EE), RoundedCornerShape(10.dp)),
    ) {
        Row(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                if (combo.imageUrl != null) {
                    CatalogImage(
                        model = combo.imageUrl,
                        contentDescription = combo.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                    )
                } else {
                    Text("🎁", fontSize = 30.sp)
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = combo.name,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!combo.isAvailable) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFEEEEEE), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text("Tạm hết", fontSize = 11.sp, color = Color.Gray)
                        }
                    }
                }
                Text(
                    text = comboItemsText(combo),
                    fontSize = 12.sp,
                    color = Color(0xFF555555),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (saving > 0) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .background(Color(0xFFE8F5E9), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text("Tiết kiệm ${formatVnd(saving)}", fontSize = 11.sp, color = Color(0xFF2E7D32), fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${combo.price.toLocaleString()}đ",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Orange,
                    )
                    if (combo.isAvailable) {
                        Button(
                            onClick = onAdd,
                            colors = ButtonDefaults.buttonColors(containerColor = Orange),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp),
                        ) {
                            Text("+ Thêm", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        if (!combo.isAvailable) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
            )
        }
    }
}

// Extension helper
private fun Long.toLocaleString(): String =
    String.format("%,d", this).replace(',', '.')

/** Thanh cuoi man: so mon trong gio + tong tien, bam de mo gio hang. */
@Composable
private fun CartBar(cart: Cart, onOpenCart: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(horizontal = 16.dp, vertical = 10.dp),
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
