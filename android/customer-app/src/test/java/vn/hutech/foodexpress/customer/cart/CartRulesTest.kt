package vn.hutech.foodexpress.customer.cart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuItemDto
import vn.hutech.foodexpress.customer.restaurants.data.model.OptionDto
import vn.hutech.foodexpress.customer.restaurants.data.model.OptionGroupDto

class CartRulesTest {
    private val size = OptionGroupDto(
        id = 1, name = "Size", isRequired = true, minSelect = 1, maxSelect = 1,
        options = listOf(OptionDto(11, "Vừa", 0), OptionDto(12, "Lớn", 10_000), OptionDto(13, "Siêu lớn", 15_000, isAvailable = false)),
    )
    private val topping = OptionGroupDto(
        id = 2, name = "Topping", isRequired = false, minSelect = 0, maxSelect = 2,
        options = listOf(OptionDto(21, "Trân châu", 5_000), OptionDto(22, "Pudding", 7_000), OptionDto(23, "Thạch", 3_000)),
    )
    private val tea = MenuItemDto(id = 5, name = "Trà sữa", price = 30_000, optionGroups = listOf(size, topping))

    @Test
    fun requiredSingleChoiceIsPreselectedAndCannotBeCleared() {
        val selection = defaultSelection(tea)
        assertEquals(setOf(11L), selection[1])
        assertEquals(emptySet<Long>(), selection[2])
        assertEquals(setOf(11L), toggleOption(size, setOf(11L), 11))
        assertEquals(setOf(12L), toggleOption(size, setOf(11L), 12))
    }

    @Test
    fun unavailableOptionCannotBeSelected() {
        assertEquals(setOf(11L), toggleOption(size, setOf(11L), 13))
    }

    @Test
    fun multiChoiceRespectsMaxSelect() {
        var picked = toggleOption(topping, emptySet(), 21)
        picked = toggleOption(topping, picked, 22)
        assertEquals(setOf(21L, 22L), toggleOption(topping, picked, 23))
        assertEquals(setOf(22L), toggleOption(topping, picked, 21))
    }

    @Test
    fun missingRequiredGroupIsReported() {
        val errors = selectionErrors(tea, mapOf(1L to emptySet(), 2L to emptySet()))
        assertEquals(setOf(1L), errors.keys)
        assertTrue(selectionErrors(tea, defaultSelection(tea)).isEmpty())
    }

    @Test
    fun unitPriceAddsSelectedOptions() {
        assertEquals(30_000L, unitPrice(tea, defaultSelection(tea)))
        assertEquals(52_000L, unitPrice(tea, mapOf(1L to setOf(12L), 2L to setOf(21L, 22L))))
    }

    @Test
    fun replacingCartIsAskedOnlyForAnotherRestaurant() {
        val cart = Cart(restaurantId = 13, restaurantName = "Cơm Nhà", items = listOf(CartLine(id = 1, quantity = 1)), itemCount = 1)
        assertFalse(needsReplaceConfirmation(null, 13))
        assertFalse(needsReplaceConfirmation(Cart(), 14))
        assertFalse(needsReplaceConfirmation(cart, 13))
        assertTrue(needsReplaceConfirmation(cart, 14))
    }

    @Test
    fun checkoutIsBlockedByEmptyCartUnavailableItemOrMinimumOrder() {
        assertEquals("Giỏ hàng đang trống", checkoutBlocker(Cart()))
        val unavailable = Cart(restaurantId = 1, items = listOf(CartLine(id = 1, isAvailable = false)), subtotal = 100_000.0)
        assertTrue(checkoutBlocker(unavailable)!!.startsWith("Có món đã hết"))
        val small = Cart(restaurantId = 1, items = listOf(CartLine(id = 1)), subtotal = 30_000.0, minOrderAmount = 50_000.0)
        assertEquals("Đơn tối thiểu 50.000đ, còn thiếu 20.000đ", checkoutBlocker(small))
        assertNull(checkoutBlocker(small.copy(subtotal = 50_000.0)))
    }

    @Test
    fun optionSummaryShowsOnlyPaidExtras() {
        val summary = optionSummary(listOf(CartLineOption(1, "Lớn", 10_000.0), CartLineOption(2, "Ít đá", 0.0)))
        assertEquals("Lớn (+10.000đ), Ít đá", summary)
        assertEquals("", optionSummary(null))
    }
}
