package vn.hutech.fooddelivery.restaurant.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** Tao/sua combo. Gia combo do chu quan dat (thuong re hon mua le), khong tu cong tu gia cac mon. */
public record ComboRequest(
        @NotBlank(message = "Vui lòng nhập tên combo")
        @Size(max = 150, message = "Tên combo tối đa 150 ký tự")
        String name,
        @Size(max = 2000, message = "Mô tả tối đa 2000 ký tự")
        String description,
        @NotNull(message = "Vui lòng nhập giá combo")
        @DecimalMin(value = "0", message = "Giá combo không được âm")
        BigDecimal price,
        @Size(max = 500, message = "Link ảnh tối đa 500 ký tự")
        String imageUrl,
        // Khong gui thi mac dinh dang ban
        Boolean isAvailable,
        @NotNull(message = "Combo phải có ít nhất 1 món")
        @Size(min = 1, max = 20, message = "Combo có từ 1 đến 20 món")
        List<@Valid @NotNull(message = "Món trong combo không hợp lệ") ComboItemRequest> items
) {
    public boolean enabled() {
        return isAvailable == null || isAvailable;
    }
}
