package vn.hutech.fooddelivery.driver.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import vn.hutech.fooddelivery.order.dto.OrderItemOptionResponse;

/** Completed order snapshot. Excludes customer, address, note and location. */
public record DeliveredReceipt(long orderId, String orderCode, String restaurantName, String logoUrl,
                               LocalDateTime deliveredAt, BigDecimal subtotal, BigDecimal deliveryFee,
                               BigDecimal discountAmount, BigDecimal totalAmount, String paymentMethod,
                               BigDecimal amount, BigDecimal bonus, LocalDateTime earnedAt, List<Line> items) {
    public record Line(String name, int quantity, BigDecimal lineTotal, List<OrderItemOptionResponse> options) {}

    DeliveredReceipt withItems(List<DriverOrderDetailsResponse.Item> rows) {
        return new DeliveredReceipt(orderId, orderCode, restaurantName, logoUrl, deliveredAt, subtotal,
                deliveryFee, discountAmount, totalAmount, paymentMethod, amount, bonus, earnedAt,
                rows.stream().map(i -> new Line(i.name(), i.quantity(), i.lineTotal(), i.options())).toList());
    }
}
