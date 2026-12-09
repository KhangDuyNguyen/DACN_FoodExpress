package vn.hutech.foodexpress.customer.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.google.gson.Gson
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.hutech.foodexpress.customer.ai.ChatResponse
import vn.hutech.foodexpress.customer.ai.RecommendationResponse
import vn.hutech.foodexpress.customer.ai.ui.ChatContent
import vn.hutech.foodexpress.customer.ai.ui.ChatMessage
import vn.hutech.foodexpress.customer.ai.ui.ChatUiState
import vn.hutech.foodexpress.customer.ai.ui.RecommendationsRow
import vn.hutech.foodexpress.customer.auth.CustomerUser
import vn.hutech.foodexpress.customer.common.ScreenBackground
import vn.hutech.foodexpress.customer.profile.ProfileContent
import vn.hutech.foodexpress.customer.profile.ProfileUiState

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class AccountAiScreenshotTest {
    private val gson = Gson()
    private fun fixture(name: String) = requireNotNull(javaClass.getResource("/fixtures/$name.json")).readText()

    @Test
    fun recommendations() = captureScreen("ai-01-goi-y-cho-ban") {
        Column(Modifier.fillMaxSize().background(ScreenBackground)) {
            RecommendationsRow(gson.fromJson(fixture("recommendations"), RecommendationResponse::class.java)) {}
        }
    }

    @Test
    fun chatConversation() = captureScreen("ai-02-tro-ly-chon-mon") {
        val reply = gson.fromJson(fixture("chat"), ChatResponse::class.java)
        ChatContent(
            ChatUiState(
                messages = ChatUiState().messages + listOf(
                    ChatMessage(true, "Gợi ý món cơm dưới 50k"),
                    ChatMessage(false, reply.reply, reply.suggestedItems.orEmpty().take(3)),
                ),
                mockMode = true,
            ),
            onBack = {}, onSend = {}, onOpenRestaurant = {},
        )
    }

    @Test
    fun chatStart() = captureScreen("ai-03-tro-ly-bat-dau") {
        ChatContent(ChatUiState(), onBack = {}, onSend = {}, onOpenRestaurant = {})
    }

    @Test
    fun profile() = captureScreen("account-01-tai-khoan") {
        ProfileContent(
            user = CustomerUser(7, "Khách Demo Một", "0911000001", "khach1@demo.test", "CUSTOMER", "ACTIVE"),
            state = ProfileUiState(saved = true),
            onBack = {}, onSave = { _, _ -> }, onOrders = {}, onAddAddress = {}, onAssistant = {}, onSignOut = {},
        )
    }
}
