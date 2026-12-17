package vn.hutech.fooddelivery.order.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/**
 * Xem truoc don = bang tien (giu nguyen cac truong cu nho {@code @JsonUnwrapped}) + thoi gian giao du kien
 * (tuan 8, AI du doan tu luc don vao bep). Gio trong hoac khong du doan duoc thi cac truong ETA la null.
 */
public record OrderPreviewResponse(
        @JsonUnwrapped PriceBreakdown price,
        Integer estimatedMinutes,
        Integer estimatedMinutesLow,
        Integer estimatedMinutesHigh,
        String etaMethod,
        String etaMethodLabel,
        String checkoutKey
) {
    public static OrderPreviewResponse withoutEta(PriceBreakdown price, String checkoutKey) {
        return new OrderPreviewResponse(price, null, null, null, null, null, checkoutKey);
    }
}
