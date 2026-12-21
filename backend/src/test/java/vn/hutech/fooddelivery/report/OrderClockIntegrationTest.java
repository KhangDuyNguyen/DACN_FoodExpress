package vn.hutech.fooddelivery.report;

import java.sql.DriverManager;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import vn.hutech.fooddelivery.common.OrderTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Testcontainers
class OrderClockIntegrationTest {
    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    @ParameterizedTest
    @ValueSource(strings = {"+00:00", "+07:00"})
    void ordersAndReportsUseTheSameBusinessDay(String zone) throws Exception {
        try (var connection = DriverManager.getConnection(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())) {
            var jdbc = new NamedParameterJdbcTemplate(new SingleConnectionDataSource(connection, true));
            var sql = jdbc.getJdbcTemplate();
            sql.update("SET SESSION time_zone = ?", zone);
            sql.execute("""
                    CREATE TEMPORARY TABLE orders (
                        restaurant_id BIGINT, code VARCHAR(20), status VARCHAR(20), total_amount INT,
                        created_at DATETIME, updated_at DATETIME)
                    """);
            long midnight = Instant.parse("2026-12-14T17:00:00Z").getEpochSecond();
            for (int delta : new int[]{-1, 0, 86399, 86400}) {
                sql.update("INSERT INTO orders VALUES (1, 'DEMO', 'DELIVERED', ?, FROM_UNIXTIME(?), NOW())",
                        delta == 0 ? 100 : 10, midnight + delta);
            }
            var times = jdbc.query("SELECT UNIX_TIMESTAMP(created_at) AS epoch FROM orders ORDER BY created_at",
                    Map.of(), (rs, i) -> OrderTime.read(rs, "epoch"));
            assertEquals(LocalDateTime.parse("2026-12-14T23:59:59"), times.get(0));
            var day = LocalDate.parse("2026-12-15");
            assertEquals(day.atStartOfDay(), times.get(1));
            var report = new MerchantReportRepository(jdbc).getDailyRevenueStats(1, day, day);
            assertEquals(1, report.size());
            assertEquals(2L, report.get(day).orderCount());
            assertEquals(110, report.get(day).revenue().intValueExact());
            var rows = new MerchantForecastRepository(jdbc).findHistoricalDailyStats(1, day.minusDays(1), day);
            assertEquals(2, rows.size());
            assertEquals(day.minusDays(1), rows.getFirst().date());
            assertEquals(1L, rows.getFirst().orderCount());
            assertEquals(day, rows.getLast().date());
            assertEquals(110, rows.getLast().revenue().intValueExact());
        }
    }
}
