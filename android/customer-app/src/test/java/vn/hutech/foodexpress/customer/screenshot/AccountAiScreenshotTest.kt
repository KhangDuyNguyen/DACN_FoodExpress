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
import vn.hutech.foodexpress.customer.account.SupportTicket
import vn.hutech.foodexpress.customer.account.ui.AddressBookContent
import vn.hutech.foodexpress.customer.account.ui.AddressBookState
import vn.hutech.foodexpress.customer.account.ui.ChangePasswordContent
import vn.hutech.foodexpress.customer.account.ui.PasswordState
import vn.hutech.foodexpress.customer.account.ui.SupportContent
import vn.hutech.foodexpress.customer.account.ui.SupportState
import vn.hutech.foodexpress.customer.ai.ChatResponse
import vn.hutech.foodexpress.customer.checkout.Address
import vn.hutech.foodexpress.customer.orders.data.api.OrderSummary
import com.google.gson.reflect.TypeToken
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

    @Test
    fun changePassword() = captureScreen("account-02-doi-mat-khau") {
        ChangePasswordContent(PasswordState(fieldErrors = mapOf("currentPassword" to "Mật khẩu hiện tại không đúng")), onBack = {}, onSubmit = { _, _, _ -> })
    }

    @Test
    fun addressBook() = captureScreen("account-03-so-dia-chi") {
        val list: List<Address> = gson.fromJson(fixture("addresses"), object : TypeToken<List<Address>>() {}.type)
        AddressBookContent(AddressBookState(loading = false, addresses = list), onBack = {}, onAdd = {}, onSetDefault = {}, onDelete = {})
    }

    @Test
    fun support() = captureScreen("account-04-ho-tro") {
        SupportContent(
            SupportState(
                loading = false,
                tickets = listOf(
                    SupportTicket(12, 31, "Món giao bị nguội", "Cơm sườn đến nơi đã nguội.", "IN_PROGRESS", "2026-12-09T07:50:10"),
                    SupportTicket(9, null, "Không áp được mã giảm giá", null, "RESOLVED", "2026-12-05T19:02:00"),
                ),
                recentOrders = listOf(OrderSummary(31, "FD261209067639", "Cơm Nhà Demo - Chi nhánh Quận 1", "DELIVERED", 141000.0, 2)),
            ),
            onBack = {}, onSend = { _, _, _ -> },
        )
    }
}
