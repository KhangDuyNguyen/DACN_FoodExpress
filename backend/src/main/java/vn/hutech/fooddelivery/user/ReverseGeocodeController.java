package vn.hutech.fooddelivery.user;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.hutech.fooddelivery.security.AuthUser;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/users/me/addresses")
public class ReverseGeocodeController {
    public record Point(@NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal lat,
                        @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal lng) {}
    public record Suggestion(String addressLine) {}

    public record Query(@NotNull @jakarta.validation.constraints.Size(min=3, max=160) String text,
                        @Valid Point focus) {}
    public record Choice(@NotNull java.util.UUID refId) {}
    public record Place(java.util.UUID refId, String name, String addressLine) {}
    public record Pin(BigDecimal lat, BigDecimal lng, String addressLine) {}

    @PostMapping("/places")
    @PreAuthorize("hasRole('CUSTOMER')")
    public java.util.List<Place> search(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody Query query) {
        return service.places.search(user.id(), query);
    }

    @PostMapping("/place")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Pin select(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody Choice choice) {
        return service.places.select(user.id(), choice);
    }

    private final ReverseGeocodeService service;

    public ReverseGeocodeController(ReverseGeocodeService service) {
        this.service = service;
    }

    @Operation(summary = "Gợi ý địa chỉ từ tọa độ (thử nghiệm cục bộ, mặc định tắt)")
    @PostMapping("/reverse-geocode")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Suggestion lookup(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody Point point) {
        return service.lookup(user.id(), point);
    }
}
