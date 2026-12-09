package vn.hutech.foodexpress.customer.orders.eta

/** GET /orders/{id}/eta: thoi gian giao du kien do AI du doan (tuan 8). Cac truong du doan null khi chua co. */
data class OrderEta(
    val orderId: Long = 0,
    val status: String = "",
    val active: Boolean = false,
    val estimatedDeliveryAt: String? = null,
    val estimatedMinutes: Int? = null,
    val lowMinutes: Int? = null,
    val highMinutes: Int? = null,
    val remainingMinutes: Int? = null,
    val late: Boolean = false,
    val actualMinutes: Int? = null,
    val method: String? = null,
    val methodLabel: String? = null,
)

enum class EtaTone { Normal, Late, Done }

/** Chu hien tren the "Thoi gian giao du kien" o man theo doi don. */
data class EtaView(val tone: EtaTone, val headline: String, val detail: String, val note: String?)

private val clockPattern = Regex("""T(\d{2}):(\d{2})""")

/** "2026-12-09T11:14:50" -> "11:14": doc thang gio trong chuoi (gio cua he thong), khong doi mui gio. */
private fun clockTime(value: String?): String? =
    value?.let { clockPattern.find(it) }?.let { "${it.groupValues[1]}:${it.groupValues[2]}" }

/** Giong pages/customer/orderEta.ts ben web. null = khong hien the (chua co du doan, don da huy...). */
fun describeOrderEta(eta: OrderEta): EtaView? {
    if (eta.estimatedMinutes == null) return null
    val low = eta.lowMinutes ?: return null
    val high = eta.highMinutes ?: return null
    val range = "$low–$high phút"

    if (eta.status == "DELIVERED") {
        val actual = eta.actualMinutes ?: return null
        val verdict = when {
            actual < low -> "Nhanh hơn dự kiến"
            actual > high -> "Chậm hơn dự kiến"
            else -> "Đúng dự kiến"
        }
        return EtaView(EtaTone.Done, "Đã giao sau $actual phút", "$verdict ($range)", eta.methodLabel)
    }

    val clock = clockTime(eta.estimatedDeliveryAt)
    if (!eta.active || clock == null) return null
    if (eta.late) {
        return EtaView(EtaTone.Late, "Đơn đang trễ hơn dự kiến ($clock)", "Quán và tài xế vẫn đang xử lý đơn của bạn.", eta.methodLabel)
    }
    val minutesLeft = eta.remainingMinutes
    val left = if (minutesLeft != null && minutesLeft > 0) "Còn khoảng $minutesLeft phút" else "Sắp giao tới"
    return EtaView(EtaTone.Normal, "Dự kiến giao lúc $clock", "$left (dự đoán $range từ lúc đặt)", eta.methodLabel)
}

/** Ket qua 1 lan tai ETA. retry = false: mat quyen xem don (401/403/404) nen dung han. */
sealed interface EtaFetch {
    data class Loaded(val eta: OrderEta) : EtaFetch
    data class Failed(val retry: Boolean) : EtaFetch
}

/**
 * Tai ETA lap lai cho man theo doi don: don con dang lam/giao thi cho [wait] roi tai lai,
 * don xong (da giao/da huy) hoac mat quyen thi dung. Loi mang thi giu ETA cu va thu lai.
 */
suspend fun pollOrderEta(fetch: suspend () -> EtaFetch, onView: (EtaView?) -> Unit, wait: suspend () -> Unit) {
    while (true) {
        when (val result = fetch()) {
            is EtaFetch.Loaded -> {
                onView(describeOrderEta(result.eta))
                if (!result.eta.active) return
            }
            is EtaFetch.Failed -> if (!result.retry) return
        }
        wait()
    }
}
