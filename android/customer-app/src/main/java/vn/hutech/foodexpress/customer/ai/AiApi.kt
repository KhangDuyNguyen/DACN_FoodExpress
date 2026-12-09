package vn.hutech.foodexpress.customer.ai

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

/** Mon goi y (GET /ai/recommendations): goi y ca nhan khi da dang nhap, mon ban chay khi chua du du lieu. */
data class RecommendedItem(
    val id: Long = 0,
    val name: String = "",
    val description: String? = null,
    val price: Double = 0.0,
    val imageUrl: String? = null,
    val isAvailable: Boolean = true,
    val restaurantId: Long = 0,
    val restaurantName: String? = null,
    val restaurantOpenStatus: String? = null,
    val restaurantAvgRating: Double? = null,
    val reason: String? = null,
)

data class RecommendationResponse(
    val strategy: String? = null,
    val fallbackUsed: Boolean = false,
    val message: String? = null,
    val items: List<RecommendedItem>? = null,
)

class ChatRequest(val message: String, val conversationId: String?, val restaurantId: Long?)

data class SuggestedItem(
    val itemId: Long = 0,
    val itemName: String = "",
    val price: Double = 0.0,
    val description: String? = null,
    val imageUrl: String? = null,
    val restaurantId: Long = 0,
    val restaurantName: String? = null,
    val restaurantOpenStatus: String? = null,
    val available: Boolean = true,
)

/** Tra loi cua tro ly (POST /ai/chat). mode: LLM hoac MOCK (chua cau hinh LLM_API_KEY). */
data class ChatResponse(
    val conversationId: String? = null,
    val reply: String = "",
    val mode: String? = null,
    val provider: String? = null,
    val suggestedItems: List<SuggestedItem>? = null,
)

interface AiApi {
    // Header null thi Retrofit bo qua: khach chua dang nhap van xem goi y va hoi tro ly duoc.
    @GET("ai/recommendations")
    suspend fun recommendations(
        @Header("Authorization") authorization: String?,
        @Query("limit") limit: Int,
    ): RecommendationResponse

    @POST("ai/chat")
    suspend fun chat(@Header("Authorization") authorization: String?, @Body body: ChatRequest): ChatResponse
}

@Module
@InstallIn(SingletonComponent::class)
object AiModule {
    @Provides
    @Singleton
    fun provideAiApi(retrofit: Retrofit): AiApi = retrofit.create(AiApi::class.java)
}
