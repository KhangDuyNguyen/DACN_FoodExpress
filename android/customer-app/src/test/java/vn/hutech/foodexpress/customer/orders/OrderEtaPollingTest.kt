package vn.hutech.foodexpress.customer.orders

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import vn.hutech.foodexpress.customer.orders.eta.EtaFetch
import vn.hutech.foodexpress.customer.orders.eta.OrderEta
import vn.hutech.foodexpress.customer.orders.eta.pollOrderEta

class OrderEtaPollingTest {
    private val active = OrderEta(
        orderId = 7, status = "DELIVERING", active = true, estimatedDeliveryAt = "2026-12-09T11:14:50",
        estimatedMinutes = 32, lowMinutes = 26, highMinutes = 38, remainingMinutes = 12,
    )
    private val delivered = active.copy(status = "DELIVERED", active = false, remainingMinutes = null, actualMinutes = 30)

    private fun poll(vararg results: EtaFetch): Triple<List<String?>, Int, Int> {
        val queue = ArrayDeque(results.toList())
        val headlines = mutableListOf<String?>()
        var fetches = 0
        var waits = 0
        runBlocking {
            pollOrderEta(
                fetch = { fetches++; queue.removeFirst() },
                onView = { headlines += it?.headline },
                wait = { waits++ },
            )
        }
        return Triple(headlines, fetches, waits)
    }

    @Test
    fun activeOrderIsRefreshedUntilItIsDelivered() {
        val (headlines, fetches, waits) = poll(EtaFetch.Loaded(active), EtaFetch.Loaded(active), EtaFetch.Loaded(delivered))
        assertEquals(listOf("Dự kiến giao lúc 11:14", "Dự kiến giao lúc 11:14", "Đã giao sau 30 phút"), headlines)
        assertEquals(3, fetches)
        assertEquals(2, waits)
    }

    @Test
    fun networkErrorKeepsTheLastEstimateAndTriesAgain() {
        val (headlines, fetches, _) = poll(EtaFetch.Loaded(active), EtaFetch.Failed(retry = true), EtaFetch.Loaded(delivered))
        assertEquals(listOf("Dự kiến giao lúc 11:14", "Đã giao sau 30 phút"), headlines)
        assertEquals(3, fetches)
    }

    @Test
    fun lostAccessStopsPolling() {
        val (headlines, fetches, waits) = poll(EtaFetch.Failed(retry = false), EtaFetch.Loaded(active))
        assertEquals(emptyList<String?>(), headlines)
        assertEquals(1, fetches)
        assertEquals(0, waits)
    }
}
