package vn.hutech.fooddelivery.cart.dto;

import vn.hutech.fooddelivery.cart.CartLine;
import vn.hutech.fooddelivery.cart.CartLineOption;

import java.math.BigDecimal;
import java.util.List;

/**
 * 1 dong trong gio tra ve client. unitPrice = gia mon + gia cac tuy chon da chon (dong combo: gia combo).
 * isAvailable dat ten giong menu cua Duong (MenuItemDTO): false khi mon hoac 1 tuy chon da het
 * (dong combo: combo bi tat hoac 1 mon trong combo da het).
 */
public record CartItemResponse(
        long id,
        // null voi dong combo
        Long menuItemId,
        String name,
        String imageUrl,
        BigDecimal unitPrice,
        int quantity,
        String note,
        BigDecimal lineTotal,
        boolean isAvailable,
        List<CartLineOption> options,
        // Combo (tuan 8): id combo (null voi mon le) va cac mon ben trong dang "2x Com suon"
        Long comboId,
        List<String> comboItems
) {

    public static CartItemResponse from(CartLine line) {
        return new CartItemResponse(line.cartItemId(), line.isCombo() ? null : line.menuItemId(), line.name(),
                line.imageUrl(), line.unitPrice(), line.quantity(), line.note(), line.lineTotal(), line.available(),
                line.options(), line.comboId(), line.comboItems());
    }
}
