package vn.hutech.fooddelivery.report;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.hutech.fooddelivery.ai.AiServiceClient;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiForecastDayOut;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiForecastEngineRequest;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiForecastEngineResponse;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiForecastHistoryPoint;
import vn.hutech.fooddelivery.common.ForbiddenException;
import vn.hutech.fooddelivery.common.NotFoundException;
import vn.hutech.fooddelivery.common.ServiceUnavailableException;
import vn.hutech.fooddelivery.report.MerchantForecastRepository.HistoricalDailyRevenueRow;
import vn.hutech.fooddelivery.report.MerchantForecastRepository.RestaurantBasic;
import vn.hutech.fooddelivery.report.MerchantForecastRepository.SavedForecastRow;
import vn.hutech.fooddelivery.report.dto.ForecastDayItem;
import vn.hutech.fooddelivery.report.dto.RevenueForecastResponse;
import vn.hutech.fooddelivery.security.AuthUser;
import vn.hutech.fooddelivery.security.CurrentUser;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Nghiệp vụ dự báo doanh thu 7 ngày tới bằng Holt-Winters:
 * - Xác thực quyền MERCHANT (chỉ xem được quán của mình) hoặc ADMIN.
 * - Tổng hợp chuỗi doanh thu theo ngày liên tục từ đơn DELIVERED (không dùng dữ liệu tương lai).
 * - Tái sử dụng kết quả trong demand_forecasts nếu còn hạn và dữ liệu lịch sử chưa thay đổi.
 * - Gọi AI Service (statsmodels Holt-Winters) và lưu kết quả vào demand_forecasts.
 */
@Service
public class MerchantForecastService {

    static final String MODEL_VERSION = "hw-v1";
    static final int FORECAST_HORIZON_DAYS = 7;
    private static final int MAX_HISTORY_LOOKBACK_DAYS = 120;
    private static final int MIN_HISTORY_DAYS = 7;
    private static final int MIN_NON_ZERO_DAYS = 3;
    private static final Duration CACHE_TTL = Duration.ofHours(6);
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final MerchantForecastRepository forecastRepository;
    private final AiServiceClient aiServiceClient;
    private final Clock clock;

    // Co 2 constructor nen phai chi ro constructor cho Spring, neu khong Spring tim constructor
    // khong tham so va backend khong khoi dong duoc. Constructor co Clock danh cho test.
    @Autowired
    public MerchantForecastService(
            MerchantForecastRepository forecastRepository,
            AiServiceClient aiServiceClient
    ) {
        this(forecastRepository, aiServiceClient, Clock.system(VN_ZONE));
    }

    MerchantForecastService(
            MerchantForecastRepository forecastRepository,
            AiServiceClient aiServiceClient,
            Clock clock
    ) {
        this.forecastRepository = forecastRepository;
        this.aiServiceClient = aiServiceClient;
        this.clock = clock;
    }

    @Transactional
    public RevenueForecastResponse getSevenDayForecast(long restaurantId, boolean refresh, AuthUser user) {
        if (user == null) {
            user = CurrentUser.get();
        }
        RestaurantBasic restaurant = forecastRepository.findRestaurantBasic(restaurantId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhà hàng #" + restaurantId));

        validateAccess(restaurant, user);

        LocalDate today = LocalDate.now(clock);
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate forecastStart = today.plusDays(1);
        LocalDate forecastEnd = today.plusDays(FORECAST_HORIZON_DAYS);

        // 1. Lấy lịch sử đơn DELIVERED trong tối đa 90 ngày gần nhất (tuyệt đối không lấy dữ liệu tương lai > today)
        LocalDate lookbackStart = today.minusDays(MAX_HISTORY_LOOKBACK_DAYS - 1L);
        List<HistoricalDailyRevenueRow> rawStats =
                forecastRepository.findHistoricalDailyStats(restaurantId, lookbackStart, today);

        DataSourceSummary sourceSummary = summarizeDataSource(rawStats);

        // 2. Kiểm tra cache hợp lệ trong bảng demand_forecasts (khi không ép refresh)
        if (!refresh && !"NONE".equals(sourceSummary.dataSource())) {
            List<SavedForecastRow> saved = forecastRepository.findSavedForecasts(
                    restaurantId, forecastStart, forecastEnd, MODEL_VERSION
            );
            if (isSavedForecastFresh(saved, forecastStart, sourceSummary, now)) {
                List<ForecastDayItem> items = saved.stream()
                        .map(s -> new ForecastDayItem(
                                s.forecastDate(),
                                s.predictedRevenue(),
                                s.predictedOrders()
                        ))
                        .toList();
                SavedForecastRow first = saved.get(0);
                String method = first.forecastMethod() != null ? first.forecastMethod() : "HOLT_WINTERS_SEASONAL";
                return new RevenueForecastResponse(
                        restaurant.id(),
                        restaurant.name(),
                        forecastStart,
                        forecastEnd,
                        method,
                        methodLabelFor(method),
                        "SUCCESS",
                        first.dataSource() != null ? first.dataSource() : sourceSummary.dataSource(),
                        first.historyDays(),
                        true,
                        first.updatedAt() != null ? first.updatedAt() : first.createdAt(),
                        first.reason(),
                        items
                );
            }
        }

        // 3. Xây dựng chuỗi ngày liên tục để đưa vào Holt-Winters
        if (rawStats.isEmpty()) {
            return insufficientDataResponse(
                    restaurant, forecastStart, forecastEnd, "NONE", 0, now,
                    "Chưa có dữ liệu đơn hàng hoàn thành (DELIVERED) để tạo dự báo doanh thu."
            );
        }

        ContinuousSeries series = buildContinuousSeries(rawStats, today, forecastStart, sourceSummary.dataSource());
        if (series.points().size() < MIN_HISTORY_DAYS || series.nonZeroDays() < MIN_NON_ZERO_DAYS) {
            return insufficientDataResponse(
                    restaurant, forecastStart, forecastEnd, sourceSummary.dataSource(), series.points().size(), now,
                    String.format(
                            "Cần tối thiểu %d ngày lịch sử và ít nhất %d ngày phát sinh doanh thu để chạy Holt-Winters (hiện có %d ngày lịch sử, %d ngày có đơn).",
                            MIN_HISTORY_DAYS, MIN_NON_ZERO_DAYS, series.points().size(), series.nonZeroDays()
                    )
            );
        }

        // 4. Gọi AI Service (statsmodels Holt-Winters)
        AiForecastEngineResponse aiResp = aiServiceClient.requestForecast(
                new AiForecastEngineRequest(
                        restaurantId,
                        series.points(),
                        forecastStart,
                        FORECAST_HORIZON_DAYS,
                        series.gapDaysAfterHistory()
                )
        );

        if (!"SUCCESS".equalsIgnoreCase(aiResp.status()) || aiResp.forecast() == null || aiResp.forecast().size() != FORECAST_HORIZON_DAYS) {
            String reason = aiResp.reason() != null && !aiResp.reason().isBlank()
                    ? aiResp.reason()
                    : "Chưa đủ dữ liệu lịch sử phù hợp để chạy mô hình Holt-Winters.";
            return insufficientDataResponse(
                    restaurant, forecastStart, forecastEnd, sourceSummary.dataSource(),
                    aiResp.historyDays() > 0 ? aiResp.historyDays() : series.points().size(),
                    now, reason
            );
        }

        List<ForecastDayItem> forecastItems = mapAndVerifyForecastDays(aiResp.forecast(), forecastStart);
        String method = aiResp.method() != null ? aiResp.method() : "HOLT_WINTERS_SEASONAL";
        String methodLabel = aiResp.methodLabel() != null && !aiResp.methodLabel().isBlank()
                ? aiResp.methodLabel()
                : methodLabelFor(method);

        // 5. Lưu kết quả vào bảng demand_forecasts (upsert không trùng)
        forecastRepository.upsertForecasts(
                restaurantId,
                MODEL_VERSION,
                method,
                sourceSummary.dataSource(),
                series.points().size(),
                null,
                forecastItems
        );

        return new RevenueForecastResponse(
                restaurant.id(),
                restaurant.name(),
                forecastStart,
                forecastEnd,
                method,
                methodLabel,
                "SUCCESS",
                sourceSummary.dataSource(),
                series.points().size(),
                false,
                now,
                null,
                forecastItems
        );
    }

    private static void validateAccess(RestaurantBasic restaurant, AuthUser user) {
        if (user == null) {
            throw new ForbiddenException("Bạn không có quyền truy cập dự báo doanh thu");
        }
        if ("ADMIN".equalsIgnoreCase(user.role())) {
            return;
        }
        if ("MERCHANT".equalsIgnoreCase(user.role())) {
            if (restaurant.ownerUserId() != user.id()) {
                throw new ForbiddenException("Bạn không có quyền xem dự báo doanh thu của nhà hàng khác");
            }
            return;
        }
        throw new ForbiddenException("Chỉ chủ quán (MERCHANT) hoặc quản trị viên mới có quyền xem dự báo");
    }

    private static DataSourceSummary summarizeDataSource(List<HistoricalDailyRevenueRow> rows) {
        long mockCount = 0;
        long realCount = 0;
        LocalDateTime latestUpdated = null;
        for (HistoricalDailyRevenueRow r : rows) {
            mockCount += r.mockOrderCount();
            realCount += r.realOrderCount();
            if (r.latestUpdatedAt() != null && (latestUpdated == null || r.latestUpdatedAt().isAfter(latestUpdated))) {
                latestUpdated = r.latestUpdatedAt();
            }
        }
        String source;
        if (realCount > 0 && mockCount > 0) {
            source = "MIXED";
        } else if (realCount > 0) {
            source = "REAL";
        } else if (mockCount > 0) {
            source = "MOCK";
        } else {
            source = "NONE";
        }
        return new DataSourceSummary(source, latestUpdated);
    }

    private static boolean isSavedForecastFresh(
            List<SavedForecastRow> saved,
            LocalDate forecastStart,
            DataSourceSummary sourceSummary,
            LocalDateTime now
    ) {
        if (saved == null || saved.size() != FORECAST_HORIZON_DAYS) {
            return false;
        }
        for (int i = 0; i < FORECAST_HORIZON_DAYS; i++) {
            SavedForecastRow row = saved.get(i);
            if (!Objects.equals(row.forecastDate(), forecastStart.plusDays(i))) {
                return false;
            }
            if (row.predictedRevenue() == null || row.predictedRevenue().compareTo(BigDecimal.ZERO) < 0) {
                return false;
            }
        }
        LocalDateTime cachedAt = saved.stream()
                .map(r -> r.updatedAt() != null ? r.updatedAt() : r.createdAt())
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null);
        if (cachedAt == null || Duration.between(cachedAt, now).compareTo(CACHE_TTL) > 0) {
            return false;
        }
        if (sourceSummary.latestOrderUpdatedAt() != null && sourceSummary.latestOrderUpdatedAt().isAfter(cachedAt)) {
            return false;
        }
        return Objects.equals(saved.get(0).dataSource(), sourceSummary.dataSource());
    }

    private static ContinuousSeries buildContinuousSeries(
            List<HistoricalDailyRevenueRow> rows,
            LocalDate today,
            LocalDate forecastStart,
            String dataSource
    ) {
        Map<LocalDate, HistoricalDailyRevenueRow> byDate = new HashMap<>();
        LocalDate minDate = null;
        LocalDate maxDate = null;
        for (HistoricalDailyRevenueRow row : rows) {
            if (row.date() == null) {
                continue;
            }
            byDate.put(row.date(), row);
            if (minDate == null || row.date().isBefore(minDate)) {
                minDate = row.date();
            }
            if (maxDate == null || row.date().isAfter(maxDate)) {
                maxDate = row.date();
            }
        }

        if (minDate == null || maxDate == null) {
            return new ContinuousSeries(List.of(), 0, 0);
        }

        // Neu chi co du lieu mo phong tuan 6 (ket thuc o qua khu), giu dung khoang [minMockDate..maxMockDate]
        // va tinh gapDaysAfterHistory de Holt-Winters van can chinh dung thu trong tuan khi chieu sang 7 ngay toi.
        LocalDate seriesEnd;
        if ("MOCK".equals(dataSource) && maxDate.isBefore(today.minusDays(1))) {
            seriesEnd = maxDate;
        } else {
            boolean hasTodayOrders = byDate.containsKey(today);
            seriesEnd = hasTodayOrders ? today : today.minusDays(1);
            if (seriesEnd.isBefore(minDate)) {
                seriesEnd = minDate;
            }
        }

        List<AiForecastHistoryPoint> points = new ArrayList<>();
        int nonZeroDays = 0;
        LocalDate cursor = minDate;
        while (!cursor.isAfter(seriesEnd)) {
            HistoricalDailyRevenueRow stat = byDate.get(cursor);
            double rev = stat != null && stat.revenue() != null ? Math.max(0.0, stat.revenue().doubleValue()) : 0.0;
            long ord = stat != null ? Math.max(0L, stat.orderCount()) : 0L;
            if (rev > 0.0) {
                nonZeroDays++;
            }
            points.add(new AiForecastHistoryPoint(cursor, rev, ord));
            cursor = cursor.plusDays(1);
        }

        int gapDays = (int) Math.max(0L, ChronoUnit.DAYS.between(seriesEnd, forecastStart) - 1L);
        return new ContinuousSeries(points, nonZeroDays, gapDays);
    }

    private static List<ForecastDayItem> mapAndVerifyForecastDays(
            List<AiForecastDayOut> rawDays,
            LocalDate forecastStart
    ) {
        List<ForecastDayItem> out = new ArrayList<>(FORECAST_HORIZON_DAYS);
        for (int i = 0; i < FORECAST_HORIZON_DAYS; i++) {
            AiForecastDayOut day = rawDays.get(i);
            LocalDate expectedDate = forecastStart.plusDays(i);
            if (!Objects.equals(day.date(), expectedDate)) {
                throw new ServiceUnavailableException("Dữ liệu ngày dự báo từ AI Service không liên tục.");
            }
            out.add(new ForecastDayItem(
                    expectedDate,
                    BigDecimal.valueOf(Math.max(0L, day.predictedRevenue())),
                    Math.max(0L, day.predictedOrders())
            ));
        }
        return out;
    }

    private static RevenueForecastResponse insufficientDataResponse(
            RestaurantBasic restaurant,
            LocalDate forecastStart,
            LocalDate forecastEnd,
            String dataSource,
            int historyDays,
            LocalDateTime now,
            String reason
    ) {
        return new RevenueForecastResponse(
                restaurant.id(),
                restaurant.name(),
                forecastStart,
                forecastEnd,
                "INSUFFICIENT_DATA",
                methodLabelFor("INSUFFICIENT_DATA"),
                "INSUFFICIENT_DATA",
                dataSource,
                historyDays,
                false,
                now,
                reason,
                List.of()
        );
    }

    private static String methodLabelFor(String method) {
        return switch (method) {
            case "HOLT_WINTERS_SEASONAL" -> "Holt-Winters Exponential Smoothing (chu kỳ mùa vụ 7 ngày)";
            case "HOLT_TREND_DAMPED" -> "Holt Double Exponential Smoothing (xu hướng giảm dần, không ép mùa vụ)";
            case "SIMPLE_EXP_SMOOTHING" -> "Simple Exponential Smoothing (chuỗi doanh thu ổn định)";
            case "INSUFFICIENT_DATA" -> "Không đủ dữ liệu lịch sử để dự báo Holt-Winters";
            default -> method;
        };
    }

    private record DataSourceSummary(String dataSource, LocalDateTime latestOrderUpdatedAt) {
    }

    private record ContinuousSeries(
            List<AiForecastHistoryPoint> points,
            int nonZeroDays,
            int gapDaysAfterHistory
    ) {
    }
}
