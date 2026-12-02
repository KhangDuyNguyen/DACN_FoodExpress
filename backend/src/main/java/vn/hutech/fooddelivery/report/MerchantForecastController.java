package vn.hutech.fooddelivery.report;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.hutech.fooddelivery.report.dto.RevenueForecastResponse;
import vn.hutech.fooddelivery.security.AuthUser;

/**
 * Controller API dự báo doanh thu 7 ngày tới bằng Holt-Winters cho nhà hàng.
 */
@RestController
@RequestMapping("/api/merchant/restaurants")
@PreAuthorize("hasAnyRole('MERCHANT', 'ADMIN')")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Merchant Reports", description = "Báo cáo doanh thu, top món bán chạy và dự báo doanh thu 7 ngày")
public class MerchantForecastController {

    private final MerchantForecastService forecastService;

    public MerchantForecastController(MerchantForecastService forecastService) {
        this.forecastService = forecastService;
    }

    @GetMapping("/{id}/forecast")
    @Operation(
            summary = "Dự báo doanh thu 7 ngày tiếp theo bằng Holt-Winters",
            description = "Merchant chỉ được xem dự báo cho nhà hàng mình sở hữu; Admin được xem theo quyền quản trị."
    )
    public ResponseEntity<RevenueForecastResponse> getRevenueForecast(
            @PathVariable long id,
            @Parameter(description = "true để tính lại mô hình thay vì dùng kết quả lưu trong demand_forecasts")
            @RequestParam(defaultValue = "false") boolean refresh,
            @AuthenticationPrincipal AuthUser user
    ) {
        return ResponseEntity.ok(forecastService.getSevenDayForecast(id, refresh, user));
    }
}
