package vn.hutech.foodexpress.customer.cart

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

// Khop CartResponse o backend (module cart). Tien la so (BigDecimal) nen dung Double.
data class CartLineOption(
    val id: Long = 0,
    val name: String = "",
    val extraPrice: Double = 0.0,
    val isAvailable: Boolean = true,
)

data class CartLine(
    val id: Long = 0,
    // null voi dong combo
    val menuItemId: Long? = null,
    val name: String = "",
    val imageUrl: String? = null,
    // Gia mon + gia cac tuy chon da chon
    val unitPrice: Double = 0.0,
    val quantity: Int = 0,
    val note: String? = null,
    val lineTotal: Double = 0.0,
    // false: mon/tuy chon da het, phai xoa khoi gio moi dat duoc
    val isAvailable: Boolean = true,
    val options: List<CartLineOption>? = null,
    // Dong combo: id combo va cac mon trong combo, vd "2x Canh chua cá lóc"
    val comboId: Long? = null,
    val comboItems: List<String>? = null,
) {
    val isCombo: Boolean get() = comboId != null
}

data class Cart(
    // null khi gio trong
    val restaurantId: Long? = null,
    val restaurantName: String? = null,
    val minOrderAmount: Double = 0.0,
    val items: List<CartLine>? = null,
    // Tong so phan, hien tren bieu tuong gio hang
    val itemCount: Int = 0,
    val subtotal: Double = 0.0,
) {
    val lines: List<CartLine> get() = items.orEmpty()
    val isEmpty: Boolean get() = restaurantId == null || lines.isEmpty()
}

class AddCartItemRequest(
    val menuItemId: Long,
    val quantity: Int,
    val note: String?,
    val replaceCart: Boolean,
    val optionIds: List<Long>,
)

// Cung endpoint POST /cart/items, gui comboId thay cho menuItemId (combo khong co tuy chon)
class AddComboRequest(
    val comboId: Long,
    val quantity: Int,
    val note: String?,
    val replaceCart: Boolean,
)

class UpdateCartItemRequest(val quantity: Int, val note: String?)

interface CartApi {
    @GET("cart")
    suspend fun getCart(@Header("Authorization") authorization: String): Cart

    @POST("cart/items")
    suspend fun addItem(@Header("Authorization") authorization: String, @Body body: AddCartItemRequest): Cart

    @POST("cart/items")
    suspend fun addCombo(@Header("Authorization") authorization: String, @Body body: AddComboRequest): Cart

    @PATCH("cart/items/{id}")
    suspend fun updateItem(
        @Header("Authorization") authorization: String,
        @Path("id") lineId: Long,
        @Body body: UpdateCartItemRequest,
    ): Cart

    @DELETE("cart/items/{id}")
    suspend fun removeItem(@Header("Authorization") authorization: String, @Path("id") lineId: Long): Cart

    @DELETE("cart")
    suspend fun clear(@Header("Authorization") authorization: String): Response<Unit>
}

@Module
@InstallIn(SingletonComponent::class)
object CartModule {
    @Provides
    @Singleton
    fun provideCartApi(retrofit: Retrofit): CartApi = retrofit.create(CartApi::class.java)
}
