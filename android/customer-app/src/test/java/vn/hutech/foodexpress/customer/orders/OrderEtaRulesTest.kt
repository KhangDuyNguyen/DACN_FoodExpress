package vn.hutech.foodexpress.customer.orders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import vn.hutech.foodexpress.customer.orders.eta.EtaTone
import vn.hutech.foodexpress.customer.orders.eta.EtaView
import vn.hutech.foodexpress.customer.orders.eta.OrderEta
import vn.hutech.foodexpress.customer.orders.eta.describeOrderEta

class OrderEtaRulesTest {
    private val label = "Mô hình hồi quy Ridge học từ 1998 đơn đã giao, sai số trung bình khoảng 6 phút"

    // Giong JSON that cua GET /api/orders/4110/eta (backend chay tren may local)
    private val active = OrderEta(
        orderId = 4110, status = "PLACED", active = true, estimatedDeliveryAt = "2026-12-09T11:14:50",
        estimatedMinutes = 32, lowMinutes = 26, highMinutes = 38, remainingMinutes = 32, late = false,
        actualMinutes = null, method = "RIDGE", methodLabel = label,
    )
    private val delivered = active.copy(status = "DELIVERED", active = false, remainingMinutes = null)

    @Test
    fun activeOrderShowsClockTimeAndMinutesLeft() {
        assertEquals(
            EtaView(EtaTone.Normal, "Dự kiến giao lúc 11:14", "Còn khoảng 32 phút (dự đoán 26–38 phút từ lúc đặt)", label),
            describeOrderEta(active),
        )
    }

    @Test
    fun orderDueRightNowIsAboutToArrive() {
        assertEquals("Sắp giao tới (dự đoán 26–38 phút từ lúc đặt)", describeOrderEta(active.copy(remainingMinutes = 0))?.detail)
    }

    @Test
    fun orderPastThePredictedTimeIsLate() {
        assertEquals(
            EtaView(EtaTone.Late, "Đơn đang trễ hơn dự kiến (11:14)", "Quán và tài xế vẫn đang xử lý đơn của bạn.", label),
            describeOrderEta(active.copy(status = "DELIVERING", remainingMinutes = 0, late = true)),
        )
    }

    @Test
    fun deliveredOrderComparesRealTimeWithPredictedRange() {
        assertEquals(
            EtaView(EtaTone.Done, "Đã giao sau 30 phút", "Đúng dự kiến (26–38 phút)", label),
            describeOrderEta(delivered.copy(actualMinutes = 30)),
        )
        assertEquals("Nhanh hơn dự kiến (26–38 phút)", describeOrderEta(delivered.copy(actualMinutes = 20))?.detail)
        assertEquals("Chậm hơn dự kiến (26–38 phút)", describeOrderEta(delivered.copy(actualMinutes = 45))?.detail)
    }

    @Test
    fun bothEndsOfThePredictedRangeCountAsOnTime() {
        assertEquals("Đúng dự kiến (26–38 phút)", describeOrderEta(delivered.copy(actualMinutes = 26))?.detail)
        assertEquals("Đúng dự kiến (26–38 phút)", describeOrderEta(delivered.copy(actualMinutes = 38))?.detail)
    }

    @Test
    fun nothingIsShownWithoutPredictionOrForCancelledOrder() {
        val none = active.copy(estimatedDeliveryAt = null, estimatedMinutes = null, lowMinutes = null, highMinutes = null,
            remainingMinutes = null, method = null, methodLabel = null)
        assertNull(describeOrderEta(none))
        assertNull(describeOrderEta(active.copy(status = "CANCELLED", active = false, remainingMinutes = null)))
        assertNull(describeOrderEta(delivered.copy(actualMinutes = null)))
    }
}
