package vn.hutech.fooddelivery.driver.order;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record DriverOrderHistoryItem(long orderId, String orderCode, long restaurantId, String restaurantName,
                                      String status, LocalDateTime deliveredAt, String logoUrl,
                                      java.math.BigDecimal income) {
    public DriverOrderHistoryItem(long orderId, String orderCode, long restaurantId, String restaurantName,
                                  String status, LocalDateTime deliveredAt) {
        this(orderId, orderCode, restaurantId, restaurantName, status, deliveredAt, null, null);
    }
}
