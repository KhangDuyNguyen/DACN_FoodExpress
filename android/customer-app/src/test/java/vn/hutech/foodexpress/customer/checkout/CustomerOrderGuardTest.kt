package vn.hutech.foodexpress.customer.checkout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hutech.foodexpress.customer.cart.Cart
import vn.hutech.foodexpress.customer.cart.CartLine
import vn.hutech.foodexpress.customer.checkout.ui.CheckoutUiState
import vn.hutech.foodexpress.customer.restaurants.ui.detail.menuSearchKey

class CustomerOrderGuardTest {
    private val cart = Cart(
        restaurantId = 1, subtotal = 52_000.0, itemCount = 1,
        items = listOf(CartLine(id = 3, quantity = 1, lineTotal = 52_000.0)),
    )
    private val price = PriceBreakdown(subtotal = cart.subtotal, deliveryFee = 15_000.0, totalAmount = 67_000.0)
    private val ready = CheckoutUiState(
        loading = false, cart = cart, addresses = listOf(Address(id = 1)),
        selectedAddressId = 1, price = price,
    )

    @Test fun vietnameseSearchMatchesUnaccentedQuery() {
        assertEquals("do uong", menuSearchKey(" ĐỒ UỐNG "))
        assertTrue(menuSearchKey("Cơm thịt kho").contains(menuSearchKey("Com thit")))
    }

    @Test fun allowReadyAndDenyInFlightOrCompleted() {
        assertTrue(ready.canSubmit)
        assertFalse(ready.copy(placing = true).canSubmit)
        assertFalse(ready.copy(placed = CreatedOrder(id = 22)).canSubmit)
        assertFalse(ready.copy(confirmationUnknown = true).canSubmit)
    }

    @Test fun denyStaleQuoteAndUnpricedCart() {
        assertFalse(ready.copy(pricing = true).canSubmit)
        assertFalse(ready.copy(price = null).canSubmit)
        assertFalse(ready.copy(price = price.copy(subtotal = 40_000.0)).canSubmit)
        assertFalse(ready.copy(selectedAddressId = 2).canSubmit)
        assertFalse(ready.copy(cart = Cart()).canSubmit)
    }

    @Test fun denyLoadingOrExpiredSession() {
        assertFalse(ready.copy(loading = true).canSubmit)
        assertFalse(ready.copy(needLogin = true).canSubmit)
    }
}
