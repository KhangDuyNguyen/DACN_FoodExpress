package vn.hutech.foodexpress.customer.account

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
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import vn.hutech.foodexpress.customer.checkout.Address

// Class thuong (khong phai data class) de toString() khong in ra mat khau.
class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

class CreateTicketRequest(val subject: String, val description: String?, val orderId: Long?)

/** Phieu ho tro (module support): OPEN, IN_PROGRESS, RESOLVED, CLOSED. */
data class SupportTicket(
    val id: Long = 0,
    val orderId: Long? = null,
    val subject: String = "",
    val description: String? = null,
    val status: String = "OPEN",
    val createdAt: String? = null,
    val resolvedAt: String? = null,
)

data class TicketPage(
    val items: List<SupportTicket>? = null,
    val page: Int = 0,
    val totalPages: Int = 0,
)

interface AccountApi {
    @PUT("users/me/password")
    suspend fun changePassword(
        @Header("Authorization") authorization: String,
        @Body body: ChangePasswordRequest,
    ): Response<Unit>

    @GET("users/me/addresses")
    suspend fun addresses(@Header("Authorization") authorization: String): List<Address>

    @PATCH("users/me/addresses/{id}/default")
    suspend fun setDefaultAddress(@Header("Authorization") authorization: String, @Path("id") id: Long): Address

    @DELETE("users/me/addresses/{id}")
    suspend fun deleteAddress(@Header("Authorization") authorization: String, @Path("id") id: Long): Response<Unit>

    @GET("support/tickets")
    suspend fun tickets(
        @Header("Authorization") authorization: String,
        @Query("page") page: Int,
        @Query("size") size: Int,
    ): TicketPage

    @POST("support/tickets")
    suspend fun createTicket(@Header("Authorization") authorization: String, @Body body: CreateTicketRequest): SupportTicket
}

@Module
@InstallIn(SingletonComponent::class)
object AccountModule {
    @Provides
    @Singleton
    fun provideAccountApi(retrofit: Retrofit): AccountApi = retrofit.create(AccountApi::class.java)
}
