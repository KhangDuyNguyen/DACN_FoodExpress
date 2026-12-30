package vn.hutech.foodexpress.driver.data.order

import java.math.BigDecimal
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import vn.hutech.foodexpress.driver.data.auth.DriverAuthRepository

data class DriverOrderDetails(val orderId: Long, val status: String, val updatedAt: LocalDateTime,
    val payment: DriverOrderPaymentDto?, val items: List<DriverOrderItemDto>?)

sealed interface OrderDetailsResult {
    data class Loaded(val details: DriverOrderDetails) : OrderDetailsResult
    data class Blocked(val code: Int) : OrderDetailsResult
    data object Unavailable : OrderDetailsResult
}
fun interface DriverOrderDetailsSource { suspend fun load(orderId: Long): OrderDetailsResult }

class DriverOrderDetailsRepository @Inject constructor(private val api: DriverOrderApi,
    private val auth: DriverAuthRepository) : DriverOrderDetailsSource {
    override suspend fun load(orderId: Long): OrderDetailsResult {
        val token = auth.currentAccessToken() ?: return OrderDetailsResult.Blocked(401)
        return withTimeoutOrNull(12_000) {
            try {
                val response = api.details("Bearer $token", orderId)
                if (token != auth.currentAccessToken()) return@withTimeoutOrNull OrderDetailsResult.Blocked(401)
                if (response.code() != 200) {
                    response.errorBody()?.close()
                    return@withTimeoutOrNull if (response.code() in setOf(400,401,403,404,409))
                        OrderDetailsResult.Blocked(response.code()) else OrderDetailsResult.Unavailable
                }
                parseOrderDetails(requireNotNull(response.body()), orderId)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { OrderDetailsResult.Unavailable }
        } ?: OrderDetailsResult.Unavailable
    }
}

internal fun validOrderMoney(value: BigDecimal?) = value != null && value.signum() >= 0 && value.stripTrailingZeros().scale() <= 0

internal fun parseOrderDetails(dto: DriverOrderDetailsDto, expectedId: Long): OrderDetailsResult {
    if (dto.orderId != expectedId || dto.orderStatus !in setOf("PLACED","ACCEPTED","PREPARING","READY_FOR_PICKUP","DELIVERING"))
        return OrderDetailsResult.Blocked(409)
    val updated = runCatching { LocalDateTime.parse(dto.updatedAt) }.getOrNull() ?: return OrderDetailsResult.Unavailable
    if (runCatching { LocalDateTime.parse(dto.serverTime) }.isFailure) return OrderDetailsResult.Unavailable
    val payment = dto.payment?.let { p ->
        val moneyValid = p.currency == "VND" && listOf(p.subtotal,p.deliveryFee,p.discountAmount,p.totalAmount).all(::validOrderMoney)
        val confirmed = moneyValid && when (p.collectionStatus) {
            "COLLECT_CASH" -> p.method == "COD" && p.status == null && p.refundStatus == null &&
                p.amountToCollect != null && p.amountToCollect.compareTo(p.totalAmount) == 0
            "NO_COLLECTION" -> p.method in setOf("MOMO","VNPAY","VIETQR") && p.status == "SUCCESS" && p.refundStatus == null &&
                p.amountToCollect?.compareTo(BigDecimal.ZERO) == 0
            else -> false
        }
        if (confirmed) p else p.copy(collectionStatus = "UNCONFIRMED", amountToCollect = null)
    }
    val items = dto.items?.takeIf { list ->
        runCatching { list.map { it.orderItemId }.distinct().size == list.size && list.all { i ->
            (i.orderItemId ?: 0) > 0 && !i.name.isNullOrBlank() && (i.quantity ?: 0) > 0 &&
                validOrderMoney(i.unitPrice) && validOrderMoney(i.lineTotal) && i.options != null &&
                i.options.all { !it.name.isNullOrBlank() && validOrderMoney(it.extraPrice) }
        } }.getOrDefault(false)
    }
    return OrderDetailsResult.Loaded(DriverOrderDetails(expectedId, dto.orderStatus!!, updated, payment, items))
}

@dagger.Module
@dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
object DriverOrderDetailsModule {
    @dagger.Provides fun source(repository: DriverOrderDetailsRepository): DriverOrderDetailsSource = repository
}
