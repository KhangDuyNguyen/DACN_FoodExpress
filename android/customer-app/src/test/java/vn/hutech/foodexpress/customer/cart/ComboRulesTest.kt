package vn.hutech.foodexpress.customer.cart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hutech.foodexpress.customer.restaurants.data.model.ComboDto
import vn.hutech.foodexpress.customer.restaurants.data.model.ComboItemDto
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuCategoryDto
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuDto
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuItemDto

class ComboRulesTest {
    private val menu = MenuDto(
        restaurantId = 13,
        categories = listOf(
            MenuCategoryDto(1, "Cơm", 0, listOf(MenuItemDto(105, "Cơm sườn nướng", price = 45_000))),
            MenuCategoryDto(2, "Món thêm", 1, listOf(MenuItemDto(111, "Canh chua cá lóc", price = 15_000))),
            MenuCategoryDto(3, "Đồ uống", 2, listOf(MenuItemDto(113, "Trà đá", price = 15_000))),
        ),
    )
    private val lunch = ComboDto(
        id = 3, name = "Combo Trưa No", price = 79_000,
        items = listOf(ComboItemDto(105, "Cơm sườn nướng", 1), ComboItemDto(111, "Canh chua cá lóc", 2), ComboItemDto(113, "Trà đá", 1)),
    )

    @Test
    fun itemsTextListsQuantityAndName() {
        assertEquals("1x Cơm sườn nướng, 2x Canh chua cá lóc, 1x Trà đá", comboItemsText(lunch))
    }

    @Test
    fun savingComparesWithBuyingEachItem() {
        // 45.000 + 2 x 15.000 + 15.000 = 90.000
        assertEquals(90_000L, comboOriginalPrice(lunch, menu))
        assertEquals(11_000L, comboSaving(lunch, menu))
    }

    @Test
    fun noSavingWhenComboIsNotCheaper() {
        assertEquals(0L, comboSaving(lunch.copy(price = 90_000), menu))
        assertEquals(0L, comboSaving(lunch.copy(price = 99_000), menu))
    }

    @Test
    fun unknownItemMeansNoOriginalPrice() {
        val withRemovedItem = lunch.copy(items = lunch.items + ComboItemDto(999, "Món đã xóa", 1))
        assertNull(comboOriginalPrice(withRemovedItem, menu))
        assertEquals(0L, comboSaving(withRemovedItem, menu))
        assertNull(comboOriginalPrice(lunch.copy(items = emptyList()), menu))
    }

    @Test
    fun comboLineShowsItsItemsInsteadOfOptions() {
        val combo = CartLine(id = 1, name = "Combo Trưa No", comboId = 3, comboItems = listOf("1x Cơm sườn nướng", "2x Trà đá"))
        assertTrue(combo.isCombo)
        assertEquals("Gồm: 1x Cơm sườn nướng, 2x Trà đá", lineSummary(combo))
        assertEquals("Combo đã hết, vui lòng xóa", unavailableLineText(combo))
        assertEquals("", lineSummary(combo.copy(comboItems = null)))
    }

    @Test
    fun itemLineStillShowsOptions() {
        val item = CartLine(id = 2, menuItemId = 105, name = "Cơm sườn nướng", options = listOf(CartLineOption(2, "Lớn", 10_000.0)))
        assertFalse(item.isCombo)
        assertEquals("Lớn (+10.000đ)", lineSummary(item))
        assertEquals("Món đã hết, vui lòng xóa", unavailableLineText(item))
    }
}
