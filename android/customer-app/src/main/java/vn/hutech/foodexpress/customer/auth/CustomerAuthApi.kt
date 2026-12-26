package vn.hutech.foodexpress.customer.auth

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT

// Request/response la class thuong (khong phai data class) de toString() khong in ra mat khau hay JWT.
class CustomerLoginRequest(val identifier: String, val password: String)

class CustomerRegisterRequest(
    val fullName: String,
    val phone: String,
    val email: String?,
    val password: String,
) {
    val role: String = "CUSTOMER"
}

class CustomerAuthResponse(val token: String?, val user: CustomerUser?)

data class CustomerUser(
    val id: Long = 0,
    val fullName: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val role: String? = null,
    // users.status: ACTIVE / LOCKED / DELETED
    val status: String? = null,
    val avatarUrl: String? = null,
)

class UpdateProfileRequest(val fullName: String, val email: String?)

interface CustomerAuthApi {
    @POST("auth/login")
    suspend fun login(@Body request: CustomerLoginRequest): Response<CustomerAuthResponse>

    @POST("auth/register")
    suspend fun register(@Body request: CustomerRegisterRequest): Response<CustomerAuthResponse>

    @GET("users/me")
    suspend fun me(@Header("Authorization") authorization: String): Response<CustomerUser>

    @PUT("users/me")
    suspend fun updateProfile(
        @Header("Authorization") authorization: String,
        @Body request: UpdateProfileRequest,
    ): Response<CustomerUser>
}

@Module
@InstallIn(SingletonComponent::class)
object CustomerAuthModule {
    @Provides
    fun provideTokenStore(store: CustomerSessionStore): CustomerTokenStore = store

    @Provides
    @Singleton
    fun provideCustomerAuthApi(retrofit: Retrofit): CustomerAuthApi = retrofit.create(CustomerAuthApi::class.java)
}
