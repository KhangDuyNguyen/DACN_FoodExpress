package vn.hutech.foodexpress.customer.restaurants.ui.list

import org.junit.Assert.*
import org.junit.Test
import vn.hutech.foodexpress.customer.restaurants.data.model.*

class CustomerDiscoveryTest {
    private fun menu(shop: Long, vararg dishes: Long) = MenuDto(
        restaurantId = shop,
        categories = listOf(MenuCategoryDto(items = dishes.map {
            MenuItemDto(id = it, name = "Đậu hũ $it", isAvailable = it > 0)
        })),
    )
    private val shops = (1L..4L).map { RestaurantSummaryDto(id = it, name = "Bếp $it", openStatus = "OPEN") }
    private val state = RestaurantListUiState(
        restaurants = shops,
        menus = mapOf(1L to menu(1, 1, 0, 2), 2L to menu(2, 3, 1), 3L to menu(3, 4), 4L to menu(4, 5)),
    )
    private fun ids(s: RestaurantListUiState) = discover(s).map { it.second.id }

    @Test fun pairsRemainStableWhenLoadingMoreAndExcludeDuplicatesAndSoldOut() {
        assertEquals(listOf(1L, 3L, 2L), ids(state))
        assertEquals(listOf(1L, 3L, 2L, 4L, 5L), ids(state.copy(menuLimit = 4)))
    }

    @Test fun searchMatchesAccentedRestaurantAndFoodWithoutLeavingCuisineScope() {
        assertEquals(listOf(3L), ids(state.copy(keyword = "dau hu 3")))
        assertEquals(listOf(1L, 2L), ids(state.copy(keyword = "BEP 1")))
        assertTrue(ids(state.copy(restaurants = shops.take(1), keyword = "dau hu 3")).isEmpty())
    }

    @Test fun staleMenuAndClosedShopAreSkipped() {
        assertTrue(ids(state.copy(
            restaurants = listOf(shops[0].copy(openStatus = "CLOSED"), shops[1]),
            menus = state.menus + (2L to menu(1, 99)),
        )).isEmpty())
    }

    @Test fun onlyCatalogLogoPathsCanSelectStorefront() {
        assertEquals("/catalog/goal3/bepviet-front.webp", storefront("/catalog/goal3/bepviet-logo.png?v=1"))
        assertEquals("/catalog/goal3/burger-front.webp", storefront("https://foodexpress.cloud/catalog/goal3/burger-logo.png"))
        assertNull(storefront("/uploads/bepviet-logo.png"))
        assertNull(storefront("/catalog/goal3/../images/shop-logo.png"))
    }
}
