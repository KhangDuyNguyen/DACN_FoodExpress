package vn.hutech.fooddelivery.review_analysis;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.hutech.fooddelivery.common.ForbiddenException;
import vn.hutech.fooddelivery.security.AuthUser;

import java.time.LocalDate;

/**
 * API cho merchant xem insights về sentiment của reviews.
 *
 * @author Trần Xuân Dưỡng
 * @week Tuần 8
 */
@RestController
@RequestMapping("/api/merchant/restaurants")
@Tag(name = "Review Insights", description = "Thống kê cảm xúc đánh giá cho merchant")
@SecurityRequirement(name = "bearerAuth")
public class ReviewInsightsController {

    private final ReviewInsightsService insightsService;

    public ReviewInsightsController(ReviewInsightsService insightsService) {
        this.insightsService = insightsService;
    }

    @GetMapping("/{restaurantId}/review-insights")
    @Operation(
        summary = "Lấy insights về sentiment của reviews",
        description = "Trả về thống kê phân bố sentiment (positive/neutral/negative) và top keywords. Chỉ owner mới xem được."
    )
    public ResponseEntity<ReviewInsightsDTO> getInsights(
            @PathVariable Long restaurantId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal AuthUser user
    ) {
        // Check authorization - only owner can view insights
        if (!insightsService.isRestaurantOwner(user.id(), restaurantId)) {
            throw new ForbiddenException("Bạn không có quyền xem insights của quán này");
        }

        // Default date range: 30 days
        if (from == null) from = LocalDate.now().minusDays(30);
        if (to == null) to = LocalDate.now();

        ReviewInsightsDTO insights = insightsService.getInsights(restaurantId, from, to);
        return ResponseEntity.ok(insights);
    }
}
