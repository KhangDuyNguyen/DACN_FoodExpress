package vn.hutech.fooddelivery.cart.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Them mon vao gio. Client chi gui id mon, so luong va id tuy chon, KHONG gui gia (gia doc tu database).
 * replaceCart = true: dong y xoa gio cua quan khac de them mon cua quan nay.
 * Tu tuan 8 them duoc combo: gui comboId thay cho menuItemId (dung 1 trong 2).
 */
public record AddCartItemRequest(
        // Mon le; bo trong khi them combo
        Long menuItemId,

        @NotNull(message = "Vui lòng nhập số lượng")
        @Min(value = 1, message = "Số lượng từ 1 đến 99")
        @Max(value = 99, message = "Số lượng từ 1 đến 99")
        Integer quantity,

        @Size(max = 255, message = "Ghi chú tối đa 255 ký tự")
        String note,

        // Khong gui thi mac dinh false
        boolean replaceCart,

        // id cac tuy chon (size, topping...) khach chon. Mon khong co tuy chon thi bo trong.
        @Size(max = 20, message = "Chọn tối đa 20 tùy chọn")
        List<@NotNull(message = "Tùy chọn không hợp lệ") Long> optionIds,

        // Combo cua quan (tuan 8). Combo khong co tuy chon.
        Long comboId
) {

    /** Khong gui optionIds thi coi nhu khong chon tuy chon nao. */
    public AddCartItemRequest {
        optionIds = optionIds == null ? List.of() : optionIds;
    }

    /** Them mon le (cach goi truoc tuan 8). */
    public AddCartItemRequest(Long menuItemId, Integer quantity, String note, boolean replaceCart, List<Long> optionIds) {
        this(menuItemId, quantity, note, replaceCart, optionIds, null);
    }

    /** Phai chon dung 1 trong 2: mon le hoac combo. */
    @AssertTrue(message = "Vui lòng chọn món")
    @JsonIgnore
    @Schema(hidden = true)
    public boolean isItemOrComboChosen() {
        return (menuItemId == null) != (comboId == null);
    }

    @JsonIgnore
    @Schema(hidden = true)
    public boolean isCombo() {
        return comboId != null;
    }
}
