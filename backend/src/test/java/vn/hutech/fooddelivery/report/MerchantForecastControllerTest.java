package vn.hutech.fooddelivery.report;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import vn.hutech.fooddelivery.ai.AiServiceClient;
import vn.hutech.fooddelivery.common.ForbiddenException;
import vn.hutech.fooddelivery.common.GlobalExceptionHandler;
import vn.hutech.fooddelivery.common.ServiceUnavailableException;
import vn.hutech.fooddelivery.config.SecurityConfig;
import vn.hutech.fooddelivery.report.dto.ForecastDayItem;
import vn.hutech.fooddelivery.report.dto.RevenueForecastResponse;
import vn.hutech.fooddelivery.security.AuthUser;
import vn.hutech.fooddelivery.security.JwtProperties;
import vn.hutech.fooddelivery.security.JwtService;
import vn.hutech.fooddelivery.security.RestAccessDeniedHandler;
import vn.hutech.fooddelivery.security.RestAuthenticationEntryPoint;
import vn.hutech.fooddelivery.user.UserRepository;
import vn.hutech.fooddelivery.user.UserRow;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = MerchantForecastController.class, properties = {
        "app.jwt.secret=merchant_forecast_test_secret_at_least_32_chars",
        "spring.config.import="
})
@EnableConfigurationProperties(JwtProperties.class)
@Import({
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class,
        JwtService.class,
        MerchantForecastControllerTest.StubConfig.class
})
class MerchantForecastControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @TestConfiguration
    static class StubConfig {
        private static final Map<Long, UserRow> USERS = Map.of(
                10L, new UserRow(10L, "Merchant A", "ma@test.com", "0922000001", "hash", "MERCHANT", "ACTIVE", null, null, LocalDateTime.now()),
                20L, new UserRow(20L, "Customer", "cust@test.com", "0911000001", "hash", "CUSTOMER", "ACTIVE", null, null, LocalDateTime.now()),
                30L, new UserRow(30L, "Admin", "admin@test.com", "0900000001", "hash", "ADMIN", "ACTIVE", null, null, LocalDateTime.now())
        );

        @Bean
        UserRepository userRepository() {
            return new UserRepository(null) {
                @Override
                public Optional<UserRow> findById(long id) {
                    return Optional.ofNullable(USERS.get(id));
                }
            };
        }

        @Bean
        MerchantForecastService merchantForecastService() {
            return new MerchantForecastService(null, new AiServiceClient("http://localhost:59995")) {
                @Override
                public RevenueForecastResponse getSevenDayForecast(long restaurantId, boolean refresh, AuthUser user) {
                    if (restaurantId == 2L && "MERCHANT".equals(user.role())) {
                        throw new ForbiddenException("Bạn không có quyền xem dự báo doanh thu của nhà hàng khác");
                    }
                    if (restaurantId == 503L) {
                        throw new ServiceUnavailableException("Dịch vụ dự báo AI tạm thời không phản hồi");
                    }
                    LocalDate start = LocalDate.of(2026, 12, 3);
                    List<ForecastDayItem> days = IntStream.range(0, 7)
                            .mapToObj(i -> new ForecastDayItem(
                                    start.plusDays(i),
                                    BigDecimal.valueOf(1_500_000L + i * 100_000L),
                                    15 + i
                            ))
                            .toList();
                    return new RevenueForecastResponse(
                            restaurantId,
                            "Phở 24 Nguyễn Trãi",
                            start,
                            start.plusDays(6),
                            "HOLT_WINTERS_SEASONAL",
                            "Holt-Winters Exponential Smoothing (mùa vụ chu kỳ 7 ngày)",
                            "SUCCESS",
                            "MOCK",
                            42,
                            false,
                            LocalDateTime.of(2026, 12, 2, 22, 0),
                            null,
                            days
                    );
                }
            };
        }
    }

    @Test
    void unauthenticatedReturns401() throws Exception {
        mockMvc.perform(get("/api/merchant/restaurants/1/forecast"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerReturns403() throws Exception {
        String token = jwtService.generateToken(20L, "CUSTOMER");
        mockMvc.perform(get("/api/merchant/restaurants/1/forecast")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void merchantGetsOwnSevenDayForecast() throws Exception {
        String token = jwtService.generateToken(10L, "MERCHANT");
        mockMvc.perform(get("/api/merchant/restaurants/1/forecast")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restaurantId").value(1))
                .andExpect(jsonPath("$.method").value("HOLT_WINTERS_SEASONAL"))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.forecast.length()").value(7))
                .andExpect(jsonPath("$.forecast[0].date").value("2026-12-03"))
                .andExpect(jsonPath("$.forecast[0].predictedRevenue").value(1500000))
                .andExpect(jsonPath("$.forecast[6].date").value("2026-12-09"));
    }

    @Test
    void merchantCannotAccessAnotherRestaurantForecast() throws Exception {
        String token = jwtService.generateToken(10L, "MERCHANT");
        mockMvc.perform(get("/api/merchant/restaurants/2/forecast")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanViewForecastAndAiUnavailableReturns503() throws Exception {
        String token = jwtService.generateToken(30L, "ADMIN");
        mockMvc.perform(get("/api/merchant/restaurants/1/forecast")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.forecast.length()").value(7));

        mockMvc.perform(get("/api/merchant/restaurants/503/forecast")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }
}
