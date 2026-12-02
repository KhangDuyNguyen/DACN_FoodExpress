package vn.hutech.fooddelivery.report;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.hutech.fooddelivery.ai.AiServiceClient;
import vn.hutech.fooddelivery.common.ForbiddenException;
import vn.hutech.fooddelivery.common.NotFoundException;
import vn.hutech.fooddelivery.report.MerchantForecastRepository.HistoricalDailyRevenueRow;
import vn.hutech.fooddelivery.report.MerchantForecastRepository.RestaurantBasic;
import vn.hutech.fooddelivery.report.MerchantForecastRepository.SavedForecastRow;
import vn.hutech.fooddelivery.report.dto.ForecastDayItem;
import vn.hutech.fooddelivery.report.dto.RevenueForecastResponse;
import vn.hutech.fooddelivery.security.AuthUser;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class MerchantForecastServiceTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-02T03:00:00Z"), VN_ZONE);

    private FakeForecastRepository repository;
    private HttpServer mockAiServer;

    private final AuthUser ownerMerchant = new AuthUser(10L, "MERCHANT");
    private final AuthUser otherMerchant = new AuthUser(20L, "MERCHANT");
    private final AuthUser adminUser = new AuthUser(1L, "ADMIN");
    private final AuthUser customerUser = new AuthUser(30L, "CUSTOMER");

    private static class FakeForecastRepository extends MerchantForecastRepository {
        final Map<Long, RestaurantBasic> restaurants = new HashMap<>();
        final Map<Long, List<HistoricalDailyRevenueRow>> historyByRestaurant = new HashMap<>();
        final Map<Long, List<SavedForecastRow>> savedByRestaurant = new HashMap<>();
        final AtomicInteger upsertCalls = new AtomicInteger();

        FakeForecastRepository() {
            super(null);
        }

        @Override
        public Optional<RestaurantBasic> findRestaurantBasic(long restaurantId) {
            return Optional.ofNullable(restaurants.get(restaurantId));
        }

        @Override
        public List<HistoricalDailyRevenueRow> findHistoricalDailyStats(long restaurantId, LocalDate fromDate, LocalDate toDateInclusive) {
            return historyByRestaurant.getOrDefault(restaurantId, List.of());
        }

        @Override
        public List<SavedForecastRow> findSavedForecasts(long restaurantId, LocalDate startDate, LocalDate endDate, String modelVersion) {
            return savedByRestaurant.getOrDefault(restaurantId, List.of());
        }

        @Override
        public void upsertForecasts(long restaurantId, String modelVersion, String method, String dataSource,
                                    int historyDays, String reason, List<ForecastDayItem> items) {
            upsertCalls.incrementAndGet();
            LocalDateTime now = LocalDateTime.of(2026, 12, 2, 10, 0);
            List<SavedForecastRow> rows = items.stream()
                    .map(it -> new SavedForecastRow(
                            it.date(), it.predictedOrders(), it.predictedRevenue(),
                            method, dataSource, historyDays, reason, now, now
                    ))
                    .toList();
            savedByRestaurant.put(restaurantId, rows);
        }
    }

    @BeforeEach
    void setUp() {
        repository = new FakeForecastRepository();
        repository.restaurants.put(1L, new RestaurantBasic(1L, "Phở 24 Nguyễn Trãi", 10L));
        repository.restaurants.put(2L, new RestaurantBasic(2L, "Quán khác", 99L));
    }

    @AfterEach
    void tearDown() {
        if (mockAiServer != null) {
            mockAiServer.stop(0);
        }
    }

    private List<HistoricalDailyRevenueRow> sample42MockDays() {
        List<HistoricalDailyRevenueRow> rows = new ArrayList<>();
        LocalDate start = LocalDate.of(2026, 10, 11);
        for (int i = 0; i < 42; i++) {
            LocalDate d = start.plusDays(i);
            rows.add(new HistoricalDailyRevenueRow(
                    d,
                    BigDecimal.valueOf(1_200_000L + (i % 7) * 100_000L),
                    15,
                    15,
                    0,
                    d.atTime(21, 0)
            ));
        }
        return rows;
    }

    @Test
    @DisplayName("Chạy Holt-Winters cho quán sở hữu, lưu 7 ngày vào demand_forecasts và tái sử dụng cache")
    void forecast_runsHoltWintersSavesAndReusesCache() throws IOException {
        repository.historyByRestaurant.put(1L, sample42MockDays());

        AtomicInteger aiCalls = new AtomicInteger();
        AtomicReference<String> requestJson = new AtomicReference<>("");
        mockAiServer = HttpServer.create(new InetSocketAddress(0), 0);
        mockAiServer.createContext("/forecast", exchange -> {
            aiCalls.incrementAndGet();
            requestJson.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            StringBuilder days = new StringBuilder();
            LocalDate start = LocalDate.of(2026, 12, 3);
            for (int i = 0; i < 7; i++) {
                if (i > 0) days.append(",");
                days.append(String.format("{\"date\":\"%s\",\"predictedRevenue\":%d,\"predictedOrders\":%d}",
                        start.plusDays(i), 1_300_000 + i * 50_000, 16 + i));
            }
            String respJson = """
                    {
                      "restaurantId": 1,
                      "status": "SUCCESS",
                      "method": "HOLT_WINTERS_SEASONAL",
                      "methodLabel": "Holt-Winters Exponential Smoothing (mùa vụ chu kỳ 7 ngày)",
                      "modelVersion": "hw-v1",
                      "forecastStartDate": "2026-12-03",
                      "forecastEndDate": "2026-12-09",
                      "historyDays": 42,
                      "nonZeroDays": 42,
                      "missingDaysFilled": 0,
                      "anomaliesDetected": 0,
                      "seasonalPeriod": 7,
                      "reason": null,
                      "forecast": [%s]
                    }
                    """.formatted(days.toString());
            byte[] bytes = respJson.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        mockAiServer.start();

        AiServiceClient client = new AiServiceClient("http://127.0.0.1:" + mockAiServer.getAddress().getPort());
        MerchantForecastService service = new MerchantForecastService(repository, client, FIXED_CLOCK);

        // Lần 1: Tính mới + lưu vào demand_forecasts
        RevenueForecastResponse first = service.getSevenDayForecast(1L, false, ownerMerchant);
        assertEquals("SUCCESS", first.status());
        assertEquals("HOLT_WINTERS_SEASONAL", first.method());
        assertEquals("MOCK", first.dataSource());
        assertFalse(first.cached());
        assertEquals(7, first.forecast().size());
        assertEquals(LocalDate.of(2026, 12, 3), first.forecast().get(0).date());
        assertEquals(LocalDate.of(2026, 12, 9), first.forecast().get(6).date());
        assertEquals(1, aiCalls.get());
        assertEquals(1, repository.upsertCalls.get());
        assertTrue(requestJson.get().contains("\"gapDaysAfterHistory\":11"));

        // Lần 2: Tái sử dụng cache từ demand_forecasts, không gọi lại AI Service
        RevenueForecastResponse second = service.getSevenDayForecast(1L, false, ownerMerchant);
        assertTrue(second.cached());
        assertEquals(7, second.forecast().size());
        assertEquals(1, aiCalls.get());

        // Lần 3: Admin yêu cầu refresh=true -> tính lại mô hình
        RevenueForecastResponse refreshed = service.getSevenDayForecast(1L, true, adminUser);
        assertFalse(refreshed.cached());
        assertEquals(2, aiCalls.get());
        assertEquals(2, repository.upsertCalls.get());
    }

    @Test
    @DisplayName("Dữ liệu lịch sử ít (< 7 ngày) -> trả về INSUFFICIENT_DATA và không lưu dữ liệu giả")
    void forecast_insufficientData() {
        repository.historyByRestaurant.put(1L, List.of(
                new HistoricalDailyRevenueRow(LocalDate.of(2026, 11, 29), BigDecimal.valueOf(500000), 5, 0, 5, LocalDateTime.of(2026, 11, 29, 20, 0)),
                new HistoricalDailyRevenueRow(LocalDate.of(2026, 12, 1), BigDecimal.valueOf(600000), 6, 0, 6, LocalDateTime.of(2026, 12, 1, 20, 0))
        ));

        MerchantForecastService service = new MerchantForecastService(repository, new AiServiceClient("http://localhost:59996"), FIXED_CLOCK);
        RevenueForecastResponse resp = service.getSevenDayForecast(1L, false, ownerMerchant);

        assertEquals("INSUFFICIENT_DATA", resp.status());
        assertEquals("INSUFFICIENT_DATA", resp.method());
        assertTrue(resp.forecast().isEmpty());
        assertNotNull(resp.reason());
        assertEquals(0, repository.upsertCalls.get());
    }

    @Test
    @DisplayName("Kiểm tra phân quyền chặt chẽ: Merchant không được xem quán khác (403), quán không tồn tại (404), Customer (403)")
    void forecast_accessControl() {
        MerchantForecastService service = new MerchantForecastService(repository, new AiServiceClient("http://localhost:59996"), FIXED_CLOCK);

        assertThrows(ForbiddenException.class, () -> service.getSevenDayForecast(2L, false, ownerMerchant));
        assertThrows(ForbiddenException.class, () -> service.getSevenDayForecast(1L, false, otherMerchant));
        assertThrows(ForbiddenException.class, () -> service.getSevenDayForecast(1L, false, customerUser));
        assertThrows(NotFoundException.class, () -> service.getSevenDayForecast(999L, false, ownerMerchant));
    }
}
