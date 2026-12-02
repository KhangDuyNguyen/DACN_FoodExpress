package vn.hutech.fooddelivery.report.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Response cho API GET /api/merchant/restaurants/{id}/forecast.
 */
public record RevenueForecastResponse(
        long restaurantId,
        String restaurantName,
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate forecastStartDate,
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate forecastEndDate,
        String method,
        String methodLabel,
        String status,
        String dataSource,
        int historyDays,
        boolean cached,
        LocalDateTime generatedAt,
        String reason,
        List<ForecastDayItem> forecast
) {
}
