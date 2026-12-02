package vn.hutech.fooddelivery.report.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Một ngày trong chuỗi dự báo doanh thu 7 ngày tới. */
public record ForecastDayItem(
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate date,
        BigDecimal predictedRevenue,
        long predictedOrders
) {
}
