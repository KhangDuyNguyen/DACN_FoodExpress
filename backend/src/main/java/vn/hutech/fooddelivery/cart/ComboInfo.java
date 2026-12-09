package vn.hutech.fooddelivery.cart;

/**
 * Thong tin mot combo kem trang thai quan, dung de kiem tra truoc khi them combo vao gio.
 * Doc (SELECT) tu bang combos cua module restaurant, khong ghi vao bang do.
 *
 * @param enabled        quan dang bat combo (combos.is_available)
 * @param itemsAvailable moi mon trong combo con ban va nam trong nhom mon dang bat
 */
public record ComboInfo(
        long id,
        String name,
        boolean enabled,
        boolean itemsAvailable,
        long restaurantId,
        String restaurantStatus,
        String restaurantOpenStatus
) {
    public boolean available() {
        return enabled && itemsAvailable;
    }

    public boolean restaurantCanOrder() {
        return MenuItemInfo.restaurantCanOrder(restaurantStatus, restaurantOpenStatus);
    }
}
