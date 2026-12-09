package vn.hutech.foodexpress.customer.orders.eta

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import javax.inject.Singleton

/** Thoi gian giao du kien cua 1 don (chi khach dat don moi xem duoc). */
interface OrderEtaApi {
    @GET("orders/{orderId}/eta")
    suspend fun eta(@Header("Authorization") authorization: String, @Path("orderId") orderId: Long): OrderEta
}

@Module
@InstallIn(SingletonComponent::class)
object OrderEtaModule {
    @Provides
    @Singleton
    fun provideOrderEtaApi(retrofit: Retrofit): OrderEtaApi = retrofit.create(OrderEtaApi::class.java)
}
