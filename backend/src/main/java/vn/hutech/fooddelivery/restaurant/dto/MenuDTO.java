package vn.hutech.fooddelivery.restaurant.dto;

import java.util.List;

/**
 * Toàn bộ menu của một nhà hàng.
 * Trả về danh sách nhóm món, mỗi nhóm chứa các món, mỗi món chứa tùy chọn.
 */
public record MenuDTO(
        long restaurantId,
        List<MenuCategoryDTO> categories,
        // Combo dang ban cua quan (tuan 8); app/web cu khong doc truong nay van chay binh thuong
        List<ComboDTO> combos
) {}
