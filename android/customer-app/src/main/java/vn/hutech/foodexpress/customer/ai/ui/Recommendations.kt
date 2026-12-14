package vn.hutech.foodexpress.customer.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import vn.hutech.foodexpress.customer.CatalogImage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.customer.ai.AiApi
import vn.hutech.foodexpress.customer.ai.RecommendationResponse
import vn.hutech.foodexpress.customer.ai.RecommendedItem
import vn.hutech.foodexpress.customer.auth.CustomerSession
import vn.hutech.foodexpress.customer.common.BrandOrange
import vn.hutech.foodexpress.customer.common.formatVnd

@HiltViewModel
class RecommendationsViewModel @Inject constructor(
    private val api: AiApi,
    private val session: CustomerSession,
) : ViewModel() {
    private val _state = MutableStateFlow<RecommendationResponse?>(null)
    val state: StateFlow<RecommendationResponse?> = _state.asStateFlow()
    private var loadedFor: String? = "unset"

    /** Tai goi y; doi phien dang nhap thi tai lai (goi y ca nhan theo lich su dat mon). */
    fun load(token: String?) {
        if (loadedFor == token) return
        loadedFor = token
        viewModelScope.launch {
            _state.value = try {
                api.recommendations(session.bearer(), 8)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Goi y la phan phu: loi thi an khu nay, khong chan man danh sach quan
                null
            }
        }
    }
}

/** Khu "Goi y cho ban" o dau man danh sach quan. */
@Composable
fun RecommendationsSection(
    token: String?,
    onOpenRestaurant: (Long) -> Unit,
    viewModel: RecommendationsViewModel = hiltViewModel(),
) {
    LaunchedEffect(token) { viewModel.load(token) }
    val response by viewModel.state.collectAsStateWithLifecycle()
    RecommendationsRow(response, onOpenRestaurant)
}

@Composable
fun RecommendationsRow(response: RecommendationResponse?, onOpenRestaurant: (Long) -> Unit) {
    val items = response?.items.orEmpty().filter { it.isAvailable }
    if (items.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
        Text("✨ Gợi ý cho bạn", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 16.dp))
        response?.message?.takeIf { it.isNotBlank() }?.let {
            Text(it, fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(horizontal = 16.dp))
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(items, key = { it.id }) { item -> RecommendedCard(item) { onOpenRestaurant(item.restaurantId) } }
        }
    }
}

@Composable
private fun RecommendedCard(item: RecommendedItem, onClick: () -> Unit) {
    Column(
        Modifier
            .width(160.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().height(96.dp).background(Color(0xFFFFE0D3)), contentAlignment = Alignment.Center) {
            if (item.imageUrl != null) {
                CatalogImage(item.imageUrl, contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(96.dp))
            } else {
                Text("🍲", fontSize = 32.sp)
            }
        }
        Column(Modifier.padding(8.dp)) {
            Text(item.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.restaurantName.orEmpty(), fontSize = 12.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(formatVnd(item.price), color = BrandOrange, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            item.reason?.takeIf { it.isNotBlank() }?.let {
                Text(it, fontSize = 11.sp, color = Color(0xFF8D6E63), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
