package vn.hutech.foodexpress.customer.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.customer.ai.AiApi
import vn.hutech.foodexpress.customer.ai.ChatRequest
import vn.hutech.foodexpress.customer.ai.SuggestedItem
import vn.hutech.foodexpress.customer.ai.chatMarkdown
import vn.hutech.foodexpress.customer.auth.CustomerSession
import vn.hutech.foodexpress.customer.common.BrandOrange
import vn.hutech.foodexpress.customer.common.ScreenBackground
import vn.hutech.foodexpress.customer.common.formatVnd
import vn.hutech.foodexpress.customer.common.userMessage

data class ChatMessage(
    val fromUser: Boolean,
    val text: String,
    val suggestions: List<SuggestedItem> = emptyList(),
    val failed: Boolean = false,
)

data class ChatUiState(
    val messages: List<ChatMessage> = listOf(
        ChatMessage(false, "Xin chào! Mình là trợ lý chọn món của FoodExpress. Bạn muốn ăn gì, ngân sách bao nhiêu?"),
    ),
    val sending: Boolean = false,
    val mockMode: Boolean = false,
)

val CHAT_STARTERS = listOf("Gợi ý món cơm dưới 50k", "Món gì cay cay?", "Đồ uống giải nhiệt", "Món chay ngon")

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val api: AiApi,
    private val session: CustomerSession,
) : ViewModel() {
    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()
    private var conversationId: String? = null

    fun send(text: String) {
        val message = text.trim().take(500)
        if (message.isEmpty() || _state.value.sending) return
        _state.value = _state.value.copy(messages = _state.value.messages + ChatMessage(true, message), sending = true)
        viewModelScope.launch {
            val reply = try {
                val response = api.chat(session.bearer(), ChatRequest(message, conversationId, null))
                conversationId = response.conversationId ?: conversationId
                _state.value = _state.value.copy(mockMode = response.mode.equals("MOCK", ignoreCase = true))
                ChatMessage(false, response.reply, response.suggestedItems.orEmpty().filter { it.available })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                ChatMessage(false, error.userMessage("Trợ lý đang bận, bạn thử lại sau nhé."), failed = true)
            }
            _state.value = _state.value.copy(messages = _state.value.messages + reply, sending = false)
        }
    }
}

@Composable
fun ChatScreen(
    onBack: () -> Unit,
    onOpenRestaurant: (Long) -> Unit,
    viewModel: ChatViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChatContent(state, onBack, onSend = viewModel::send, onOpenRestaurant = onOpenRestaurant)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatContent(
    state: ChatUiState,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onOpenRestaurant: (Long) -> Unit,
    initialInput: String = "",
) {
    var input by rememberSaveable { mutableStateOf(initialInput) }
    val listState = rememberLazyListState()
    LaunchedEffect(state.messages.size, state.sending) {
        listState.animateScrollToItem(maxOf(0, state.messages.size - 1 + if (state.sending) 1 else 0))
    }
    val send = {
        onSend(input)
        input = ""
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("🤖 Trợ lý chọn món")
                        Text(
                            if (state.mockMode) "Chế độ thử (chưa cấu hình LLM)" else "Gợi ý từ thực đơn thật",
                            fontSize = 12.sp, color = Color.Gray,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
            )
        },
        containerColor = ScreenBackground,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.messages) { message -> MessageBubble(message, onOpenRestaurant) }
                if (state.sending) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = BrandOrange, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Trợ lý đang soạn trả lời...", color = Color.Gray, fontSize = 13.sp)
                        }
                    }
                }
                if (state.messages.size == 1) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CHAT_STARTERS.take(2).forEach { starter -> AssistChip(onClick = { onSend(starter) }, label = { Text(starter, fontSize = 12.sp) }) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CHAT_STARTERS.drop(2).forEach { starter -> AssistChip(onClick = { onSend(starter) }, label = { Text(starter, fontSize = 12.sp) }) }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().background(Color.White).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it.take(500) },
                    placeholder = { Text("Hỏi món cay, giá dưới 50k...") },
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandOrange),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = send, enabled = input.isNotBlank() && !state.sending) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gửi", tint = if (input.isNotBlank()) BrandOrange else Color.LightGray)
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage, onOpenRestaurant: (Long) -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start) {
        Box(
            Modifier
                .widthIn(max = 300.dp)
                .background(
                    when {
                        message.fromUser -> BrandOrange
                        message.failed -> Color(0xFFFFEBEE)
                        else -> Color.White
                    },
                    RoundedCornerShape(14.dp),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (message.fromUser) Text(message.text, color = Color.White) else Text(chatMarkdown(message.text))
        }
        message.suggestions.forEach { item ->
            Row(
                Modifier
                    .padding(top = 6.dp)
                    .widthIn(max = 300.dp)
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(10.dp))
                    .clickable { onOpenRestaurant(item.restaurantId) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(item.itemName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.restaurantName.orEmpty(), fontSize = 12.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(formatVnd(item.price), color = BrandOrange, fontWeight = FontWeight.Bold)
                Text("  ›", color = BrandOrange, fontSize = 18.sp)
            }
        }
    }
}
