package vn.hutech.foodexpress.customer

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hutech.foodexpress.customer.auth.AuthOutcome
import vn.hutech.foodexpress.customer.auth.CustomerAuthResponse
import vn.hutech.foodexpress.customer.auth.CustomerUser
import vn.hutech.foodexpress.customer.auth.decideLogin
import vn.hutech.foodexpress.customer.auth.isActiveCustomer
import vn.hutech.foodexpress.customer.cart.Cart
import vn.hutech.foodexpress.customer.cart.checkoutBlocker
import vn.hutech.foodexpress.customer.cart.comboItemsText
import vn.hutech.foodexpress.customer.cart.comboSaving
import vn.hutech.foodexpress.customer.cart.defaultSelection
import vn.hutech.foodexpress.customer.cart.lineSummary
import vn.hutech.foodexpress.customer.cart.optionSummary
import vn.hutech.foodexpress.customer.cart.unitPrice
import vn.hutech.foodexpress.customer.checkout.Address
import vn.hutech.foodexpress.customer.checkout.CreatedOrder
import vn.hutech.foodexpress.customer.checkout.PriceBreakdown
import vn.hutech.foodexpress.customer.checkout.defaultAddress
import vn.hutech.foodexpress.customer.checkout.etaRangeText
import vn.hutech.foodexpress.customer.checkout.voucherResult
import vn.hutech.foodexpress.customer.orders.eta.OrderEta
import vn.hutech.foodexpress.customer.orders.eta.describeOrderEta
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuDto

/**
 * JSON trong src/test/resources/fixtures la phan hoi that cua backend (chay local, token da che).
 * Parse bang Gson mac dinh giong GsonConverterFactory cua Retrofit, de bat loi sai ten truong giua app va API.
 */
class ApiContractTest {
    private val gson = Gson()
    private fun fixture(name: String): String =
        requireNotNull(javaClass.getResource("/fixtures/$name.json")) { "thieu fixture $name" }.readText()

    @Test
    fun loginResponseCarriesTokenAndCustomerUser() {
        val body = gson.fromJson(fixture("auth-login"), CustomerAuthResponse::class.java)
        assertNotNull(body.token)
        assertEquals("CUSTOMER", body.user?.role)
        assertEquals(AuthOutcome.Success, decideLogin(200, body, null).outcome)

        val wrong = decideLogin(401, null, fixture("auth-login-401")).outcome as AuthOutcome.Failed
        assertEquals("Sai số điện thoại/email hoặc mật khẩu.", wrong.message)
    }

    @Test
    fun currentUserParses() {
        val me = gson.fromJson(fixture("users-me"), CustomerUser::class.java)
        assertTrue(me.isActiveCustomer())
        assertEquals("0911000001", me.phone)
    }

    @Test
    fun menuOptionGroupsParseWithRulesAndPrices() {
        val menu = gson.fromJson(fixture("menu-13"), MenuDto::class.java)
        val item = menu.categories.flatMap { it.items }.first { it.id == 105L }
        val size = item.optionGroups.first { it.name == "Size" }
        assertTrue(size.isRequired)
        assertEquals(1, size.maxSelect)
        assertEquals(listOf(0L, 10_000L), size.options.map { it.extraPrice })
        assertTrue(size.options.all { it.isAvailable })
        assertEquals(item.price, unitPrice(item, defaultSelection(item)))
    }

    @Test
    fun cartWithOptionsParses() {
        val cart = gson.fromJson(fixture("cart"), Cart::class.java)
        assertEquals(13L, cart.restaurantId)
        val line = cart.lines.single()
        assertEquals(2, line.quantity)
        assertEquals(63_000.0, line.unitPrice, 0.0)
        assertTrue(line.isAvailable)
        assertEquals("Lớn (+10.000đ), Trứng ốp la (+8.000đ)", optionSummary(line.options))
        assertEquals(2, cart.itemCount)
        assertNull(checkoutBlocker(cart))
    }

    @Test
    fun menuCombosParseWithItemsAndSaving() {
        val menu = gson.fromJson(fixture("menu-13"), MenuDto::class.java)
        val combo = menu.comboList.single()
        assertEquals("Combo Trưa No", combo.name)
        assertEquals(79_000L, combo.price)
        assertTrue(combo.isAvailable)
        assertEquals(listOf(105L, 111L, 113L), combo.items.map { it.menuItemId })
        assertEquals("1x Cơm sườn nướng, 2x Canh chua cá lóc, 1x Trà đá", comboItemsText(combo))
        assertEquals(11_000L, comboSaving(combo, menu))
    }

    @Test
    fun menuFromOlderBackendWithoutCombosStillParses() {
        val menu = gson.fromJson("""{"restaurantId":13,"categories":[]}""", MenuDto::class.java)
        assertTrue(menu.comboList.isEmpty())
    }

    @Test
    fun cartWithComboLineParses() {
        val cart = gson.fromJson(fixture("cart-combo"), Cart::class.java)
        val (combo, item) = cart.lines
        assertTrue(combo.isCombo)
        assertNull(combo.menuItemId)
        assertEquals("Gồm: 1x Cơm sườn nướng, 2x Canh chua cá lóc, 1x Trà đá", lineSummary(combo))
        assertEquals(79_000.0, combo.lineTotal, 0.0)
        assertFalse(item.isCombo)
        assertEquals(105L, item.menuItemId)
        assertEquals("Lớn (+10.000đ), Trứng ốp la (+8.000đ)", lineSummary(item))
        assertEquals(3, cart.itemCount)
        assertEquals(205_000.0, cart.subtotal, 0.0)
        assertNull(checkoutBlocker(cart))
    }

    @Test
    fun addressesParseWithDefaultFlag() {
        val type = object : TypeToken<List<Address>>() {}.type
        val addresses: List<Address> = gson.fromJson(fixture("addresses"), type)
        assertTrue(addresses.isNotEmpty())
        val chosen = defaultAddress(addresses)!!
        assertTrue(chosen.isDefault)
        assertTrue(chosen.lat > 10 && chosen.lng > 106)
    }

    @Test
    fun previewAndVoucherMessageParse() {
        val price = gson.fromJson(fixture("preview"), PriceBreakdown::class.java)
        assertTrue(price.deliveryFee > 0)
        assertEquals(price.subtotal + price.deliveryFee - price.discountAmount, price.totalAmount, 0.5)
        val bad = gson.fromJson(fixture("preview-bad-voucher"), PriceBreakdown::class.java)
        assertEquals("Mã voucher không tồn tại", voucherResult("KHONGCO", bad).error)
    }

    @Test
    fun createdOrderParses() {
        val order = gson.fromJson(fixture("order-created"), CreatedOrder::class.java)
        assertTrue(order.id > 0)
        assertTrue(order.code.startsWith("FD"))
        assertEquals("PLACED", order.status)
        assertNull(order.paymentUrl)
    }

    @Test
    fun previewCarriesTheDeliveryEstimate() {
        val price = gson.fromJson(fixture("preview-eta"), PriceBreakdown::class.java)
        assertEquals(32, price.estimatedMinutes)
        assertEquals("26–38 phút", etaRangeText(price))
        assertEquals("RIDGE", price.etaMethod)
        assertTrue(price.etaMethodLabel!!.startsWith("Mô hình hồi quy Ridge"))
    }

    @Test
    fun previewFromOlderBackendWithoutEstimateStillParses() {
        val price = gson.fromJson(fixture("preview-combo"), PriceBreakdown::class.java)
        assertNull(price.estimatedMinutes)
        assertNull(etaRangeText(price))
    }

    @Test
    fun orderEtaParsesForActiveAndDeliveredOrders() {
        val active = gson.fromJson(fixture("order-eta-active"), OrderEta::class.java)
        assertEquals("Dự kiến giao lúc 17:34", describeOrderEta(active)?.headline)
        assertEquals("Còn khoảng 32 phút (dự đoán 27–39 phút từ lúc đặt)", describeOrderEta(active)?.detail)
        val delivered = gson.fromJson(fixture("order-eta-delivered"), OrderEta::class.java)
        assertEquals("Đã giao sau 30 phút", describeOrderEta(delivered)?.headline)
        assertEquals("Đúng dự kiến (27–39 phút)", describeOrderEta(delivered)?.detail)
    }
}
