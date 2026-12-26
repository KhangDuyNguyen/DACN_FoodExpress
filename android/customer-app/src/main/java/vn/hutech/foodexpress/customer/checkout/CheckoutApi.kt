package vn.hutech.foodexpress.customer.checkout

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

/** Dia chi giao hang da luu cua khach (GET /users/me/addresses). */
data class Address(
    val id: Long = 0,
    val label: String? = null,
    val receiverName: String = "",
    val receiverPhone: String = "",
    val addressLine: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val isDefault: Boolean = false,
)

class AddressRequest(
    val label: String?,
    val receiverName: String,
    val receiverPhone: String,
    val addressLine: String,
    val lat: Double,
    val lng: Double,
    val isDefault: Boolean,
)

class PreviewRequest(val deliveryLat: Double, val deliveryLng: Double, val voucherCode: String?)

/** Bang gia server tinh (POST /orders/preview). Voucher sai: voucherCode null, voucherMessage la ly do. */
data class PriceBreakdown(
    val subtotal: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val discountAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val distanceKm: Double? = null,
    val voucherCode: String? = null,
    val voucherTitle: String? = null,
    val voucherMessage: String? = null,
    // Tuan 8: thoi gian giao du kien (phut) do AI uoc tinh cho gio hien tai; backend cu khong gui
    val estimatedMinutes: Int? = null,
    val estimatedMinutesLow: Int? = null,
    val estimatedMinutesHigh: Int? = null,
    val etaMethod: String? = null,
    val etaMethodLabel: String? = null,
    val checkoutKey: String? = null,
)

class CreateOrderRequest(
    val receiverName: String,
    val receiverPhone: String,
    val deliveryAddress: String,
    val deliveryLat: Double,
    val deliveryLng: Double,
    val note: String?,
    val voucherCode: String?,
    val paymentMethod: String,
)

/** Don vua dat (chi doc cac truong can dung). paymentUrl: link thanh toan VNPay/MoMo, null voi COD. */
data class CreatedOrder(
    val id: Long = 0,
    val code: String = "",
    val status: String = "",
    val totalAmount: Double = 0.0,
    val paymentUrl: String? = null,
)

data class LookupPoint(val lat: Double, val lng: Double)
data class AddressSuggestion(val addressLine: String?)

data class PlaceQuery(val text: String, val focus: LookupPoint?)
data class PlaceChoice(val refId: String)
data class PlaceHit(val refId: String, val name: String, val addressLine: String)
data class PlacePin(val lat: Double?, val lng: Double?, val addressLine: String?)

interface AddressLookupApi {
    @POST("users/me/addresses/places")
    suspend fun search(@Header("Authorization") bearer: String, @Body query: PlaceQuery): List<PlaceHit>

    @POST("users/me/addresses/place")
    suspend fun select(@Header("Authorization") bearer: String, @Body choice: PlaceChoice): PlacePin

    @retrofit2.http.PUT("users/me/addresses/{id}")
    suspend fun edit(@Header("Authorization") bearer: String, @retrofit2.http.Path("id") id: Long,
                     @Body body: AddressRequest): Address
}

interface CheckoutApi {
    @POST("users/me/addresses/reverse-geocode")
    suspend fun suggestAddress(
        @Header("Authorization") authorization: String,
        @Body point: LookupPoint,
    ): AddressSuggestion

    @GET("users/me/addresses")
    suspend fun addresses(@Header("Authorization") authorization: String): List<Address>

    @POST("users/me/addresses")
    suspend fun addAddress(@Header("Authorization") authorization: String, @Body body: AddressRequest): Address

    @POST("orders/preview")
    suspend fun preview(@Header("Authorization") authorization: String, @Body body: PreviewRequest): PriceBreakdown

    @POST("orders")
    suspend fun createOrder(
        @Header("Authorization") authorization: String,
        @Body body: CreateOrderRequest,
        @Header("Idempotency-Key") checkoutKey: String? = null,
    ): CreatedOrder
}

@Module
@InstallIn(SingletonComponent::class)
object CheckoutModule {
    @Provides
    @Singleton
    fun provideLookupApi(retrofit: Retrofit): AddressLookupApi = retrofit.create(AddressLookupApi::class.java)

    @Provides
    @Singleton
    fun provideCheckoutApi(retrofit: Retrofit): CheckoutApi = retrofit.create(CheckoutApi::class.java)
}
