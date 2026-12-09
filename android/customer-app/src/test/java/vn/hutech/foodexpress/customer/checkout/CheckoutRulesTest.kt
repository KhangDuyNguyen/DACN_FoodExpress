package vn.hutech.foodexpress.customer.checkout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckoutRulesTest {
    private val home = Address(id = 1, label = "Nhà riêng", receiverName = "Khách", receiverPhone = "0911000001",
        addressLine = "10 Lê Lợi, Q1", lat = 10.7756, lng = 106.7004)
    private val office = home.copy(id = 2, label = "Công ty", isDefault = true)

    @Test
    fun defaultAddressPrefersMarkedDefault() {
        assertEquals(2L, defaultAddress(listOf(home, office))?.id)
        assertEquals(1L, defaultAddress(listOf(home))?.id)
        assertNull(defaultAddress(emptyList()))
    }

    @Test
    fun voucherResultFollowsServerPreview() {
        assertEquals(VoucherResult(null, null), voucherResult(null, PriceBreakdown()))
        val applied = voucherResult("GIAM10", PriceBreakdown(voucherCode = "GIAM10", discountAmount = 10_000.0))
        assertEquals("GIAM10", applied.appliedCode)
        val rejected = voucherResult("KHONGCO", PriceBreakdown(voucherMessage = "Mã voucher không tồn tại"))
        assertEquals(VoucherResult(null, "Mã voucher không tồn tại"), rejected)
    }

    @Test
    fun voucherInputIsTrimmedAndUppercased() {
        assertEquals("GIAM10", normalizeVoucher("  giam10 "))
        assertNull(normalizeVoucher("   "))
    }

    @Test
    fun orderRequestUsesSelectedAddressAndPayment() {
        val request = buildOrderRequest(home, "  Ít cay  ", "GIAM10", PaymentMethod.VNPAY)
        assertEquals("Khách", request.receiverName)
        assertEquals("10 Lê Lợi, Q1", request.deliveryAddress)
        assertEquals(10.7756, request.deliveryLat, 0.0)
        assertEquals("Ít cay", request.note)
        assertEquals("VNPAY", request.paymentMethod)
        assertNull(buildOrderRequest(home, "   ", null, PaymentMethod.COD).note)
    }

    @Test
    fun addressFormNeedsNamePhoneLineAndLocation() {
        assertEquals(setOf("receiverName", "receiverPhone", "addressLine", "location"), validateAddress("", "123", " ", false).keys)
        assertTrue(validateAddress("Khách", "0911000001", "10 Lê Lợi", true).isEmpty())
    }

    @Test
    fun deliveryEstimateShowsTheServerRange() {
        assertEquals("26–38 phút", etaRangeText(PriceBreakdown(estimatedMinutes = 32, estimatedMinutesLow = 26, estimatedMinutesHigh = 38)))
    }

    @Test
    fun noDeliveryEstimateWhenTheServerSentNone() {
        assertNull(etaRangeText(PriceBreakdown()))
    }
}
