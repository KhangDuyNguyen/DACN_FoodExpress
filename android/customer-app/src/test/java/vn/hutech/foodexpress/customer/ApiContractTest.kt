package vn.hutech.foodexpress.customer

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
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
import vn.hutech.foodexpress.customer.cart.defaultSelection
import vn.hutech.foodexpress.customer.cart.optionSummary
import vn.hutech.foodexpress.customer.cart.unitPrice
import vn.hutech.foodexpress.customer.checkout.Address
import vn.hutech.foodexpress.customer.checkout.CreatedOrder
import vn.hutech.foodexpress.customer.checkout.PriceBreakdown
import vn.hutech.foodexpress.customer.checkout.defaultAddress
import vn.hutech.foodexpress.customer.checkout.voucherResult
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
}
