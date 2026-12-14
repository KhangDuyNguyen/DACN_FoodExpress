package vn.hutech.fooddelivery.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import vn.hutech.fooddelivery.common.ServiceUnavailableException;
import vn.hutech.fooddelivery.common.TooManyRequestsException;
import vn.hutech.fooddelivery.user.ReverseGeocodeController.Point;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ReverseGeocodeServiceTest {
    private final ObjectMapper json = new ObjectMapper();
    private final Point point = new Point(BigDecimal.ONE, BigDecimal.TEN);

    @Test
    void onlyExplicitLocalTestStubAndNoRetry() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var calls = new AtomicInteger();
        server.createContext("/reverse", exchange -> {
            try (exchange) {
                assertEquals("POST", exchange.getRequestMethod());
                assertEquals(point, json.readValue(exchange.getRequestBody(), Point.class));
                int i = calls.incrementAndGet();
                if (i == 5) {
                    try { Thread.sleep(4700); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                }
                byte[] body = (i == 2 ? "{\"addressLine\":\" \"}" : "{\"addressLine\":\"Địa chỉ mẫu\"}")
                        .getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(i == 3 ? 429 : i == 4 ? 500 : 200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try {
            var env = new MockEnvironment().withProperty("REVERSE_GEOCODING_STUB_PORT", "" + server.getAddress().getPort());
            env.setActiveProfiles("local");
            assertThrows(ServiceUnavailableException.class, () -> new ReverseGeocodeService(env, json).lookup(1, point));
            env.setProperty("REVERSE_GEOCODING_ENABLED", "true");
            env.setActiveProfiles("prod", "test");
            assertThrows(ServiceUnavailableException.class, () -> new ReverseGeocodeService(env, json).lookup(1, point));
            assertEquals(0, calls.get());
            env.setActiveProfiles("test");
            var service = new ReverseGeocodeService(env, json);
            assertEquals("Địa chỉ mẫu", service.lookup(1, point).addressLine());
            assertThrows(ServiceUnavailableException.class, () -> service.lookup(1, point));
            assertThrows(TooManyRequestsException.class, () -> service.lookup(1, point));
            assertThrows(ServiceUnavailableException.class, () -> service.lookup(1, point));
            assertThrows(ServiceUnavailableException.class, () -> service.lookup(1, point));
            assertEquals(5, calls.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void reservesTenPerAccountFiftyGloballyThenResets() {
        var service = new ReverseGeocodeService(new MockEnvironment(), json);
        var day = LocalDate.of(2026, 12, 14);
        for (int user = 1; user <= 5; user++) {
            for (int i = 0; i < 10; i++) service.reserve(user, day);
            assertThrows(TooManyRequestsException.class, () -> service.reserve(1, day));
        }
        assertThrows(TooManyRequestsException.class, () -> service.reserve(6, day));
        service.reserve(1, day.plusDays(1));
    }
}
