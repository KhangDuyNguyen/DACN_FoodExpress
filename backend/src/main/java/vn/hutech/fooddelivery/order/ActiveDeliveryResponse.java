package vn.hutech.fooddelivery.order;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response DTO for active delivery order endpoint.
 * Returns minimal information needed for tracking banner.
 */
@Schema(description = "Active delivery order information for tracking banner")
public record ActiveDeliveryResponse(
        @Schema(description = "Order ID", example = "12345")
        long orderId,
        
        @Schema(description = "Order code", example = "FE12345")
        String code,
        
        @Schema(description = "Order status", example = "DELIVERING")
        String status,
        
        @Schema(description = "Driver information (null if self-delivery)")
        DriverInfo driver,
        
        @Schema(description = "Delivery address", example = "123 Nguyễn Huệ, Quận 1, TP.HCM")
        String deliveryAddress,
        
        @Schema(description = "Restaurant name", example = "Bếp Việt")
        String restaurantName,
        
        @Schema(description = "Estimated time of arrival (null if not available)")
        EtaInfo eta
) {
    public record DriverInfo(
            @Schema(description = "Driver name", example = "Nguyễn Văn A")
            String name,
            
            @Schema(description = "Driver phone", example = "0912345678")
            String phone,
            
            @Schema(description = "Vehicle type", example = "MOTORBIKE", allowableValues = {"MOTORBIKE", "BICYCLE", "CAR"})
            String vehicleType,
            
            @Schema(description = "License plate (may be null)", example = "59A-12345")
            String licensePlate
    ) {}
    
    public record EtaInfo(
            @Schema(description = "Estimated minutes to arrival", example = "15")
            int minutes,
            
            @Schema(description = "Distance in kilometers", example = "3.2")
            double distanceKm
    ) {}
}
