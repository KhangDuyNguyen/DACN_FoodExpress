package vn.hutech.foodexpress.customer.restaurants.ui.list

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.customer.R

private data class Promo(val art: Int, val title: String, val caption: String, val label: String, val open: () -> Unit)

@Composable
fun CustomerPromoCarousel(
    onExplore: () -> Unit,
    onCombo: (() -> Unit)?,
    onVoucher: () -> Unit,
    onOrders: () -> Unit,
) {
    val slides = listOf(
        Promo(R.drawable.promo_delivery, "Giao hàng tiết kiệm", "Xem phí giao trước khi đặt món.", "Khám phá quán", onExplore),
        if (onCombo != null) Promo(R.drawable.promo_combo, "Combo tiết kiệm", "Chọn trọn bữa trong một lần đặt.", "Xem combo", onCombo)
        else Promo(R.drawable.promo_combo, "Khám phá thực đơn", "Chọn món ngon cho bữa ăn của bạn.", "Khám phá quán", onExplore),
        Promo(R.drawable.promo_voucher, "Voucher và ưu đãi", "Nhập mã hợp lệ khi thanh toán.", "Mở giỏ hàng", onVoucher),
        Promo(R.drawable.promo_tracking, "Đặt món, theo dõi đơn", "Xem từng bước giao hàng.", "Đơn của tôi", onOrders),
    )
    val pager = rememberPagerState(initialPage = 40000) { 80000 }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val drag by pager.interactionSource.collectIsDraggedAsState()
    val scope = rememberCoroutineScope()
    var paused by rememberSaveable { mutableStateOf(false) }
    val touch = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val current = pager.currentPage % slides.size
    var holding by remember { mutableStateOf(false) }
    val reduced = (scope.coroutineContext[androidx.compose.ui.MotionDurationScale]?.scaleFactor ?: 1f) == 0f
    val autoplay = !reduced && !holding && !paused && !drag && !pressed && lifecycle == Lifecycle.State.RESUMED
    // A programmatic animation also changes isScrollInProgress and currentPage.
    // Keying this effect on either would cancel its own transition mid-frame.
    LaunchedEffect(pager, autoplay) {
        if (!autoplay) return@LaunchedEffect
        while (true) {
            delay(12_000)
            if (pager.isScrollInProgress) continue
            if (pager.currentPage == pager.pageCount - 1) pager.scrollToPage(40003)
            pager.animateScrollToPage(pager.currentPage + 1)
        }
    }
    Column(Modifier.fillMaxWidth().pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            holding = true
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
            } finally {
                holding = false
            }
        }
    }) {
        HorizontalPager(pager, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))) { page ->
            val slide = slides[page % slides.size]
            Box(Modifier.fillMaxWidth().background(Color(0xFFF0FDF4)), contentAlignment = Alignment.CenterStart) {
                Spacer(Modifier.fillMaxWidth().aspectRatio(2f))
                Image(painterResource(slide.art), null, Modifier.matchParentSize(),
                    alignment = Alignment.CenterEnd, contentScale = ContentScale.Fit)
                Column(Modifier.fillMaxWidth(.52f).padding(start = 14.dp, top = 13.dp, bottom = 9.dp, end = 3.dp)) {
                    Text(slide.title, color = Color(0xFF10223B), fontSize = 20.sp, lineHeight = 23.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(5.dp))
                    Text(slide.caption, color = Color(0xFF404858), fontSize = 12.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(6.dp))
                    Button(slide.open, interactionSource = touch,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFBF4000), contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(slide.label, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth()) {
            Row(Modifier.align(Alignment.Center)) {
                slides.forEachIndexed { i, slide ->
                    IconButton(onClick = {
                        if (i == current && !reduced) paused = !paused
                        else scope.launch { pager.animateScrollToPage(pager.currentPage - current + i) }
                    },
                        modifier = Modifier.semantics { contentDescription = "${i+1} / 4 · ${slide.title}" +
                            if (i != current || reduced) "" else if (paused) " · Tiếp tục chuyển banner" else " · Tạm dừng chuyển banner" }) {
                        Box(Modifier.size(if (i == current) 22.dp else 8.dp, 8.dp)
                            .background(if (i == current) Color(0xFF16A34A) else Color(0xFFD6D9DD), CircleShape))
                    }
                }
            }
            if (paused && !reduced) androidx.compose.material3.TextButton(onClick = { paused = false }, modifier = Modifier.align(Alignment.CenterEnd)) {
                Text("Tiếp tục", fontSize = 12.sp)
            }
        }
    }
}
