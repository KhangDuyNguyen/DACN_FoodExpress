package vn.hutech.foodexpress.customer.cart

import vn.hutech.foodexpress.customer.restaurants.data.model.ComboDto
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuDto

/** "1x Cơm sườn nướng, 2x Canh chua cá lóc": cac mon trong combo. */
fun comboItemsText(combo: ComboDto): String =
    combo.items.joinToString(", ") { "${it.quantity}x ${it.name}" }

/** Tong tien neu mua le cac mon trong combo; null khi co mon khong con trong thuc don. */
fun comboOriginalPrice(combo: ComboDto, menu: MenuDto): Long? {
    if (combo.items.isEmpty()) return null
    val prices = menu.categories.flatMap { it.items }.associate { it.id to it.price }
    return combo.items.sumOf { part -> (prices[part.menuItemId] ?: return null) * part.quantity }
}

/** So tien khach tiet kiem khi mua combo thay vi mua le (0 neu khong re hon). */
fun comboSaving(combo: ComboDto, menu: MenuDto): Long =
    comboOriginalPrice(combo, menu)?.let { it - combo.price }?.takeIf { it > 0 } ?: 0

/** Dong phu duoi ten trong gio/dat don: combo thi liet ke mon trong combo, mon le thi tuy chon da chon. */
fun lineSummary(line: CartLine): String =
    if (line.isCombo) {
        line.comboItems.orEmpty().joinToString(", ").let { if (it.isBlank()) "" else "Gồm: $it" }
    } else {
        optionSummary(line.options)
    }

/** Thong bao khi dong trong gio da het hang. */
fun unavailableLineText(line: CartLine): String =
    if (line.isCombo) "Combo đã hết, vui lòng xóa" else "Món đã hết, vui lòng xóa"
