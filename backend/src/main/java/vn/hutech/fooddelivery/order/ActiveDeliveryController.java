package vn.hutech.fooddelivery.order;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.hutech.fooddelivery.common.ApiError;
import vn.hutech.fooddelivery.security.AuthUser;

/**
 * API endpoint for tracking banner to fetch active delivery order.
 */
@RestController
@Tag(name = "Customer Orders", description = "Customer order tracking APIs")
public class ActiveDeliveryController {
    private final ActiveDeliveryService service;

    public ActiveDeliveryController(ActiveDeliveryService service) {
        this.service = service;
    }

    @GetMapping("/api/customer/active-delivery-order")
    @Operation(
            summary = "Get customer's active delivery order",
            description = "Returns the most recent order with status DELIVERING for the authenticated customer. " +
                          "Returns 404 if no active delivery order exists. Used by tracking banner."
    )
    @ApiResponse(responseCode = "200", description = "Active delivery order found")
    @ApiResponse(responseCode = "404", description = "No active delivery order", 
                 content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Not authenticated")
    public ResponseEntity<ActiveDeliveryResponse> getActiveDeliveryOrder(@AuthenticationPrincipal AuthUser user) {
        return service.findActiveDelivery(user.id())
                .map(order -> ResponseEntity.ok()
                        .cacheControl(CacheControl.noStore())
                        .body(order))
                .orElse(ResponseEntity.notFound().build());
    }
}
