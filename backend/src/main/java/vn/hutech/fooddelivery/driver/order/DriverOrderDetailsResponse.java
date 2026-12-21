package vn.hutech.fooddelivery.driver.order;

import vn.hutech.fooddelivery.order.dto.OrderItemOptionResponse;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Read projection only: never records collection or changes payment/delivery state. */
@Schema(requiredProperties = {"orderId", "orderStatus", "updatedAt", "serverTime", "payment", "items"})
public record DriverOrderDetailsResponse(long orderId, String orderStatus, LocalDateTime updatedAt,
                                         LocalDateTime serverTime, Payment payment, List<Item> items) {
    @Schema(name = "DriverOrderPaymentDetails", requiredProperties = {"currency", "method", "status", "refundStatus",
            "subtotal", "deliveryFee", "discountAmount", "totalAmount", "collectionStatus", "amountToCollect"})
    public record Payment(String currency, String method,
                          @Schema(types = {"string", "null"}, nullable = true) String status,
                          @Schema(types = {"string", "null"}, nullable = true) String refundStatus,
                          BigDecimal subtotal, BigDecimal deliveryFee, BigDecimal discountAmount,
                          BigDecimal totalAmount,
                          @Schema(allowableValues = {"COLLECT_CASH", "NO_COLLECTION", "UNCONFIRMED"}) String collectionStatus,
                          @Schema(types = {"number", "null"}, nullable = true) BigDecimal amountToCollect) {}

    /** unitPrice already includes every selected option; imageUrl is a current menu or combo illustration from the same restaurant, if available. */
    @Schema(name = "DriverOrderFoodItem", requiredProperties = {"orderItemId", "menuItemId", "name", "quantity", "unitPrice",
            "lineTotal", "imageUrl", "note", "options"})
    public record Item(long orderItemId, @Schema(types = {"integer", "null"}, nullable = true) Long menuItemId,
                       String name, int quantity, BigDecimal unitPrice, BigDecimal lineTotal,
                       @Schema(types = {"string", "null"}, nullable = true) String imageUrl,
                       @Schema(types = {"string", "null"}, nullable = true) String note, List<OrderItemOptionResponse> options) {}
}
