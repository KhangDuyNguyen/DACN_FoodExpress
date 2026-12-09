package vn.hutech.foodexpress.customer.cart

import vn.hutech.foodexpress.customer.common.formatVnd
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuItemDto
import vn.hutech.foodexpress.customer.restaurants.data.model.OptionGroupDto

/** Nhom chon 1 (radio): maxSelect <= 1. */
fun OptionGroupDto.isSingleChoice(): Boolean = maxSelect <= 1

/** So luong toi thieu phai chon trong nhom (bat buoc ma minSelect = 0 thi hieu la 1). */
fun OptionGroupDto.requiredCount(): Int = if (isRequired) maxOf(minSelect, 1) else minSelect

/**
 * Bam vao 1 tuy chon: nhom chon 1 thi thay lua chon (bam lai de bo neu khong bat buoc);
 * nhom chon nhieu thi bat/tat, khong vuot maxSelect.
 */
fun toggleOption(group: OptionGroupDto, selected: Set<Long>, optionId: Long): Set<Long> {
    val option = group.options.firstOrNull { it.id == optionId } ?: return selected
    if (!option.isAvailable) return selected
    return if (group.isSingleChoice()) {
        when {
            optionId in selected && group.requiredCount() == 0 -> emptySet()
            else -> setOf(optionId)
        }
    } else {
        when {
            optionId in selected -> selected - optionId
            selected.size >= group.maxSelect -> selected
            else -> selected + optionId
        }
    }
}

/** Mac dinh: nhom bat buoc chon 1 thi chon san tuy chon con hang dau tien. */
fun defaultSelection(item: MenuItemDto): Map<Long, Set<Long>> = item.optionGroups.associate { group ->
    val first = group.options.firstOrNull { it.isAvailable }
    group.id to if (group.isSingleChoice() && group.requiredCount() >= 1 && first != null) setOf(first.id) else emptySet()
}

/** Loi theo nhom (thieu lua chon bat buoc / chon qua nhieu). Rong la hop le. */
fun selectionErrors(item: MenuItemDto, selection: Map<Long, Set<Long>>): Map<Long, String> = buildMap {
    for (group in item.optionGroups) {
        val count = selection[group.id].orEmpty().size
        val need = group.requiredCount()
        when {
            count < need -> put(group.id, if (need == 1) "Vui lòng chọn ${group.name.lowercase()}" else "Chọn ít nhất $need")
            count > group.maxSelect -> put(group.id, "Chọn tối đa ${group.maxSelect}")
        }
    }
}

/** Gia 1 phan = gia mon + gia cac tuy chon dang chon. */
fun unitPrice(item: MenuItemDto, selection: Map<Long, Set<Long>>): Long {
    val chosen = selection.values.flatten().toSet()
    val extra = item.optionGroups.flatMap { it.options }.filter { it.id in chosen }.sumOf { it.extraPrice }
    return item.price + extra
}

/** Gio dang chua mon cua quan khac thi phai hoi khach truoc khi xoa gio cu. */
fun needsReplaceConfirmation(cart: Cart?, restaurantId: Long): Boolean =
    cart != null && !cart.isEmpty && cart.restaurantId != restaurantId

/** "Lớn (+10.000đ), Ít đá": tuy chon da chon cua 1 dong trong gio. */
fun optionSummary(options: List<CartLineOption>?): String =
    options.orEmpty().joinToString(", ") { if (it.extraPrice > 0) "${it.name} (+${formatVnd(it.extraPrice)})" else it.name }

/** Ly do chua dat duoc (null la dat duoc): gio trong, con mon het hang, chua du don toi thieu. */
fun checkoutBlocker(cart: Cart?): String? = when {
    cart == null || cart.isEmpty -> "Giỏ hàng đang trống"
    cart.lines.any { !it.isAvailable } -> "Có món đã hết, vui lòng xóa khỏi giỏ để đặt hàng"
    cart.subtotal < cart.minOrderAmount ->
        "Đơn tối thiểu ${formatVnd(cart.minOrderAmount)}, còn thiếu ${formatVnd(cart.minOrderAmount - cart.subtotal)}"
    else -> null
}
