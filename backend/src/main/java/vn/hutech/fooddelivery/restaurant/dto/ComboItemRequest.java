package vn.hutech.fooddelivery.restaurant.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ComboItemRequest(
        @NotNull(message = "Vui lòng chọn món trong combo")
        Long menuItemId,
        @NotNull(message = "Vui lòng nhập số phần")
        @Min(value = 1, message = "Số phần từ 1 đến 20")
        @Max(value = 20, message = "Số phần từ 1 đến 20")
        Integer quantity
) {}
