package vn.hutech.foodexpress.customer

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import vn.hutech.foodexpress.customer.account.AccountApi
import vn.hutech.foodexpress.customer.account.CreateTicketRequest
import vn.hutech.foodexpress.customer.ai.AiApi
import vn.hutech.foodexpress.customer.checkout.AddressRequest
import vn.hutech.foodexpress.customer.ai.ChatRequest
import vn.hutech.foodexpress.customer.auth.AuthOutcome
import vn.hutech.foodexpress.customer.auth.CustomerAuthApi
import vn.hutech.foodexpress.customer.auth.CustomerLoginRequest
import vn.hutech.foodexpress.customer.auth.decideLogin
import vn.hutech.foodexpress.customer.auth.isActiveCustomer
import vn.hutech.foodexpress.customer.cart.AddCartItemRequest
import vn.hutech.foodexpress.customer.cart.AddComboRequest
import vn.hutech.foodexpress.customer.cart.CartApi
import vn.hutech.foodexpress.customer.cart.UpdateCartItemRequest
import vn.hutech.foodexpress.customer.checkout.CheckoutApi
import vn.hutech.foodexpress.customer.checkout.PaymentMethod
import vn.hutech.foodexpress.customer.checkout.PreviewRequest
import vn.hutech.foodexpress.customer.checkout.buildOrderRequest
import vn.hutech.foodexpress.customer.checkout.defaultAddress
import vn.hutech.foodexpress.customer.checkout.etaRangeText
import vn.hutech.foodexpress.customer.orders.data.api.OrderApiService
import vn.hutech.foodexpress.customer.orders.eta.EtaTone
import vn.hutech.foodexpress.customer.orders.eta.OrderEtaApi
import vn.hutech.foodexpress.customer.orders.eta.describeOrderEta
import vn.hutech.foodexpress.customer.restaurants.data.api.RestaurantApiService

/**
 * Chay that cac interface Retrofit cua app voi backend dang chay (bat loi sai duong dan, method, ten truong gui di).
 * Mac dinh bo qua. Chay: ./gradlew :customer-app:testDebugUnitTest --tests '*LiveApiFlowTest' -PliveApi=http://localhost:8080/api/
 * Can backend co du lieu demo (tai khoan 0911000001, quan 13). Test dat 1 don COD that.
 */
class LiveApiFlowTest {
    private val base: String? = System.getProperty("live.api")
    private val retrofit by lazy {
        Retrofit.Builder().baseUrl(base!!).addConverterFactory(GsonConverterFactory.create()).build()
    }

    @Before
    fun onlyWithBackend() = assumeTrue("chi chay khi truyen -PliveApi=<url>", !base.isNullOrBlank())

    @Test
    fun customerCanLoginOrderAndSeeTheOrder() = runBlocking {
        val auth = retrofit.create(CustomerAuthApi::class.java)
        val login = auth.login(CustomerLoginRequest("0911000001", "Demo@12345"))
        val decision = decideLogin(login.code(), login.body(), login.errorBody()?.string())
        assertEquals(AuthOutcome.Success, decision.outcome)
        val bearer = "Bearer ${decision.token}"
        assertTrue(auth.me(bearer).body()!!.isActiveCustomer())

        val menu = retrofit.create(RestaurantApiService::class.java).getRestaurantMenu(13)
        val item = menu.categories.flatMap { it.items }.first { it.isAvailable && it.optionGroups.isEmpty() }
        val cartApi = retrofit.create(CartApi::class.java)
        var cart = cartApi.addItem(bearer, AddCartItemRequest(item.id, 2, null, true, emptyList()))
        assertEquals(13L, cart.restaurantId)
        cart = cartApi.updateItem(bearer, cart.lines.first().id, UpdateCartItemRequest(3, null))
        assertEquals(3, cart.lines.first().quantity)

        val checkout = retrofit.create(CheckoutApi::class.java)
        val address = defaultAddress(checkout.addresses(bearer))!!
        val price = checkout.preview(bearer, PreviewRequest(address.lat, address.lng, null))
        assertEquals(cart.subtotal, price.subtotal, 0.5)
        val order = checkout.createOrder(bearer, buildOrderRequest(address, "Đặt từ LiveApiFlowTest", null, PaymentMethod.COD))
        assertEquals("PLACED", order.status)

        val orders = retrofit.create(OrderApiService::class.java).getMyOrders(bearer, 0, 10, null)
        assertTrue(orders.items.any { it.id == order.id })
        assertTrue(cartApi.getCart(bearer).isEmpty)
    }

    @Test
    fun customerCanOrderACombo() = runBlocking {
        val auth = retrofit.create(CustomerAuthApi::class.java)
        val login = auth.login(CustomerLoginRequest("0911000001", "Demo@12345"))
        val bearer = "Bearer ${decideLogin(login.code(), login.body(), login.errorBody()?.string()).token}"

        val menu = retrofit.create(RestaurantApiService::class.java).getRestaurantMenu(13)
        val combo = menu.comboList.first { it.isAvailable }
        val cartApi = retrofit.create(CartApi::class.java)
        val cart = cartApi.addCombo(bearer, AddComboRequest(combo.id, 1, null, true))
        val line = cart.lines.single()
        assertTrue(line.isCombo)
        assertEquals(combo.id, line.comboId)
        assertEquals(combo.items.map { "${it.quantity}x ${it.name}" }, line.comboItems)
        assertEquals(combo.price.toDouble(), line.lineTotal, 0.5)

        val checkout = retrofit.create(CheckoutApi::class.java)
        val address = defaultAddress(checkout.addresses(bearer))!!
        assertEquals(combo.price.toDouble(), checkout.preview(bearer, PreviewRequest(address.lat, address.lng, null)).subtotal, 0.5)
        val order = checkout.createOrder(bearer, buildOrderRequest(address, "Combo từ LiveApiFlowTest", null, PaymentMethod.COD))
        assertEquals("PLACED", order.status)
        assertTrue(cartApi.getCart(bearer).isEmpty)
    }

    @Test
    fun deliveryEstimateFollowsTheOrderFromCheckoutToTracking() = runBlocking {
        val auth = retrofit.create(CustomerAuthApi::class.java)
        val login = auth.login(CustomerLoginRequest("0911000001", "Demo@12345"))
        val bearer = "Bearer ${decideLogin(login.code(), login.body(), login.errorBody()?.string()).token}"

        val menu = retrofit.create(RestaurantApiService::class.java).getRestaurantMenu(13)
        val item = menu.categories.flatMap { it.items }.first { it.isAvailable && it.optionGroups.isEmpty() }
        retrofit.create(CartApi::class.java).addItem(bearer, AddCartItemRequest(item.id, 1, null, true, emptyList()))

        val checkout = retrofit.create(CheckoutApi::class.java)
        val address = defaultAddress(checkout.addresses(bearer))!!
        val price = checkout.preview(bearer, PreviewRequest(address.lat, address.lng, null))
        assertNotNull("man thanh toan phai co khoang thoi gian giao", etaRangeText(price))
        val order = checkout.createOrder(bearer, buildOrderRequest(address, "ETA từ LiveApiFlowTest", null, PaymentMethod.COD))

        val eta = retrofit.create(OrderEtaApi::class.java).eta(bearer, order.id)
        assertEquals(order.id, eta.orderId)
        assertTrue(eta.active)
        val view = describeOrderEta(eta)!!
        assertEquals(EtaTone.Normal, view.tone)
        assertTrue(view.headline, view.headline.startsWith("Dự kiến giao lúc "))
    }

    @Test
    fun aiEndpointsWorkWithoutLogin() = runBlocking {
        val ai = retrofit.create(AiApi::class.java)
        assertTrue(ai.recommendations(null, 4).items.orEmpty().isNotEmpty())
        val reply = ai.chat(null, ChatRequest("Gợi ý món cơm", null, null))
        assertTrue(reply.reply.isNotBlank())
        assertTrue(reply.conversationId != null)
    }

    @Test
    fun addressBookAndSupportTickets() = runBlocking {
        val login = retrofit.create(CustomerAuthApi::class.java).login(CustomerLoginRequest("0911000001", "Demo@12345"))
        val bearer = "Bearer ${login.body()!!.token}"
        val account = retrofit.create(AccountApi::class.java)
        val checkout = retrofit.create(CheckoutApi::class.java)

        val before = account.addresses(bearer)
        val originalDefault = before.first { it.isDefault }.id
        val added = checkout.addAddress(bearer, AddressRequest("Khác", "Người nhận test", "0911000001", "1 Đường Test, Q1", 10.776, 106.701, false))
        assertTrue(account.setDefaultAddress(bearer, added.id).isDefault)
        assertTrue(account.deleteAddress(bearer, added.id).isSuccessful)
        account.setDefaultAddress(bearer, originalDefault)
        assertEquals(before.map { it.id }.toSet(), account.addresses(bearer).map { it.id }.toSet())

        val ticket = account.createTicket(bearer, CreateTicketRequest("Kiểm tra từ LiveApiFlowTest", "Nội dung thử", null))
        assertEquals("OPEN", ticket.status)
        assertTrue(account.tickets(bearer, 0, 20).items.orEmpty().any { it.id == ticket.id })
    }
}
