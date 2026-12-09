package vn.hutech.fooddelivery.restaurant.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Combo cua quan (bang combos + combo_items).
 *
 * @param enabled     chu quan dang bat ban combo (combos.is_available)
 * @param isAvailable dat duoc ngay: dang bat VA moi mon trong combo con ban, nhom mon dang bat
 */
public record ComboDTO(
        long id,
        String name,
        String description,
        BigDecimal price,
        String imageUrl,
        boolean enabled,
        boolean isAvailable,
        List<ComboItemDTO> items
) {}
