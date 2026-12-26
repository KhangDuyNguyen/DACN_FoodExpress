package vn.hutech.fooddelivery.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import vn.hutech.fooddelivery.common.*;
import vn.hutech.fooddelivery.user.ReverseGeocodeController.*;

import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class VietmapPlacesTest {
    @TempDir Path dir;
    private LocalVietmapBudget budget() {
        return new LocalVietmapBudget(new MockEnvironment().withProperty("LOCAL_VIETMAP_BUDGET_DIR", dir.toString()));
    }

    @Test void independentLimitsPersistAndMissingDirectoryFailsClosed() {
        for (var kind : LocalVietmapBudget.Kind.values()) {
            int max = switch (kind) { case ROUTE -> 5; case PLACE -> 20; case REVERSE -> 10; };
            assertFalse(new LocalVietmapBudget(new MockEnvironment()).acquire(kind));
            for (int i=0; i<max; i++) assertTrue(budget().acquire(kind));
            assertFalse(budget().acquire(kind));
        }
    }

    @Test void localDisabledInProductionAndShortSearchCannotSpendSlots() {
        var env = new MockEnvironment().withProperty("LOCAL_VIETMAP_ADDRESS_ENABLED", "true")
                .withProperty("LOCAL_VIETMAP_BUDGET_DIR", dir.toString());
        env.setActiveProfiles("local", "prod");
        var api = new VietmapPlaces(env, new ObjectMapper(), true);
        assertThrows(ServiceUnavailableException.class, () -> api.search(2, new Query("Example", null)));
        assertTrue(api.search(2, new Query("  x  ", null)).isEmpty());
        assertFalse(java.nio.file.Files.exists(dir.resolve("PLACE.1")));
    }

    @Test void upstreamTimeoutDoesNotCauseRetry() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var count = new AtomicInteger();
        server.createContext("/api/", exchange -> {
            count.incrementAndGet();
            try { Thread.sleep(3500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            exchange.close();
        });
        server.start();
        try {
            var api = new VietmapPlaces(new ObjectMapper(), budget(), server.getAddress().getPort());
            assertThrows(ServiceUnavailableException.class, () -> api.search(1, new Query("ABC", null)));
            assertEquals(1, count.get());
            assertFalse(java.nio.file.Files.exists(dir.resolve("PLACE.2")));
        } finally {
            server.stop(0);
        }
    }

    @Test void customerBoundAndNoRetries() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var count = new AtomicInteger();
        var status = new AtomicInteger(200);
        server.createContext("/api/", exchange -> {
            count.incrementAndGet();
            String body = exchange.getRequestURI().getPath().contains("/place/")
                    ? "{\"display\":\"Site\",\"lat\":10.1,\"lng\":106.1}"
                    : "[{\"name\":\"A\",\"display\":\"Site 1\",\"ref_id\":\"a\"},{\"name\":\"A\",\"display\":\"Site 2\",\"ref_id\":\"b\"}]";
            exchange.sendResponseHeaders(status.get(), body.length());
            exchange.getResponseBody().write(body.getBytes());
            exchange.close();
        });
        server.start();
        try {
            var api = new VietmapPlaces(new ObjectMapper(), budget(), server.getAddress().getPort());
            assertTrue(api.search(1, new Query(" a ", null)).isEmpty());
            Query q = new Query("ABC & Đ", null);
            var hits = api.search(1, q);
            assertEquals(2, hits.size());
            var choice = new Choice(hits.get(1).refId());
            assertThrows(ServiceUnavailableException.class, () -> api.select(2, choice));
            assertEquals("Site", api.select(1, choice).addressLine());
            assertThrows(ServiceUnavailableException.class, () -> api.select(1, choice));
            for (int code : new int[]{403, 500, 302}) {
                status.set(code);
                assertThrows(ServiceUnavailableException.class, () -> api.search(1, q));
            }
            status.set(429);
            assertThrows(TooManyRequestsException.class, () -> api.search(1, q));
            assertEquals(6, count.get());
        } finally {
            server.stop(0);
        }
    }
}
