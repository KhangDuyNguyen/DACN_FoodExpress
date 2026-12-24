package vn.hutech.fooddelivery.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import vn.hutech.fooddelivery.common.ServiceUnavailableException;
import vn.hutech.fooddelivery.common.TooManyRequestsException;
import vn.hutech.fooddelivery.user.ReverseGeocodeController.Point;
import vn.hutech.fooddelivery.user.ReverseGeocodeController.Query;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class ReverseBudgetTest {
    @TempDir Path dir;
    private final Clock clock = Clock.fixed(Instant.ofEpochSecond(2_000_000_000), ZoneOffset.UTC);
    private Path file() { return dir.resolve("reverse.ledger"); }
    private ReverseBudget budget() { return new ReverseBudget(file(), clock); }

    @Test void rejectAbsentExpiredMalformedFutureAndTruncatedHistory() throws Exception {
        assertFalse(budget().acquire());
        assertFalse(Files.exists(file()));
        for (String bad : new String[]{"", "FE-REVERSE-1 0 101 2000000100\n",
                "FE-REVERSE-1 -1 100 2000000100\n", "FE-REVERSE-1 1 100 2000000000\n",
                "FE-REVERSE-1 1 100 2000000100\n2000000000001\n",
                "FE-REVERSE-1 1 100 2000000100\n2000000000"}) {
            Files.writeString(file(), bad);
            assertFalse(budget().acquire());
            assertEquals(bad, Files.readString(file()));
        }
    }

    @Test void oneFinalSlotAcrossRecreatedInstances() throws Exception {
        Files.writeString(file(), "FE-REVERSE-1 99 100 2000000100\n");
        try (var exec = Executors.newFixedThreadPool(8)) {
            var jobs = IntStream.range(0, 32).mapToObj(i -> exec.submit(() -> budget().acquire())).toList();
            int successes = 0;
            for (var job : jobs) if (job.get()) successes++;
            assertEquals(1, successes);
        }
        assertFalse(budget().acquire());
        assertEquals(2, Files.readAllLines(file()).size());
    }

    @Test void abortsWhenAnotherProcessHoldsTheFileOrTimeMovesBack() throws Exception {
        Files.writeString(file(), "FE-REVERSE-1 1 100 2000000100\n");
        try (var channel = java.nio.channels.FileChannel.open(file(), java.nio.file.StandardOpenOption.WRITE);
             var lock = channel.lock()) {
            assertFalse(budget().acquire());
        }
        assertTrue(budget().acquire());
        assertFalse(new ReverseBudget(file(), Clock.offset(clock, Duration.ofSeconds(-1))).acquire());
        assertEquals(2, Files.readAllLines(file()).size());
    }

    @Test void rollingMinuteSurvivesRestart() throws Exception {
        Files.writeString(file(), "FE-REVERSE-1 1 100 2000000100\n");
        for (int i=0; i<10; i++) assertTrue(budget().acquire());
        assertFalse(budget().acquire());
        assertTrue(new ReverseBudget(file(), Clock.offset(clock, Duration.ofSeconds(61))).acquire());
    }

    @Test void productionRequiresExplicitActivationAndNeverEnablesPlaces() {
        var env = new MockEnvironment().withProperty("VIETMAP_SERVICES_KEY", "fixture")
                .withProperty("LOCAL_VIETMAP_ADDRESS_ENABLED", "true");
        env.setActiveProfiles("prod");
        var json = new ObjectMapper();
        Point point = new Point(BigDecimal.TEN, BigDecimal.ONE);
        assertThrows(ServiceUnavailableException.class, () -> new ReverseGeocodeService(env, json).lookup(1, point));
        env.setProperty("REVERSE_GEOCODING_ENABLED", "true");
        var api = new ReverseGeocodeService(env, json);
        assertThrows(ServiceUnavailableException.class, () -> api.places.search(1, new Query("ABC", null)));
        env.setActiveProfiles("prod", "local");
        assertThrows(ServiceUnavailableException.class, () -> new ReverseGeocodeService(env, json).lookup(1, point));
        env.setActiveProfiles("prod");
        env.setProperty("REVERSE_GEOCODING_STUB_PORT", "8080");
        assertThrows(ServiceUnavailableException.class, () -> new ReverseGeocodeService(env, json).lookup(1, point));
        env.setActiveProfiles("prod", "local");
        assertThrows(ServiceUnavailableException.class, () -> new ReverseGeocodeService(env, json).lookup(1, point));
    }

    @Test void sharedLookupReservesBeforeSendingAndNeverRefundsFailure() throws Exception {
        Files.writeString(file(), "FE-REVERSE-1 98 100 2000000100\n");
        var count = new AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/reverse/v4", exchange -> {
            try (exchange) {
                int n = count.incrementAndGet();
                if (Files.readAllLines(file()).size() != n + 1) throw new AssertionError();
                byte[] body = "[{\"display\":\"Test\"}]".getBytes(java.nio.charset.StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(n == 1 ? 200 : 429, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try (var exec = Executors.newFixedThreadPool(6)) {
            var api = new VietmapPlaces(new ObjectMapper(), null, server.getAddress().getPort(), budget());
            Point point = new Point(BigDecimal.TEN, BigDecimal.ONE);
            var jobs = IntStream.range(0, 12).mapToObj(i -> exec.submit(() -> api.reverse(1, point))).toList();
            for (var job : jobs) assertEquals("Test", job.get().addressLine());
            assertEquals("Test", api.reverse(1, new Point(new BigDecimal("10.00"), BigDecimal.ONE)).addressLine());
            assertEquals(1, count.get());
            assertThrows(TooManyRequestsException.class, () -> api.reverse(2, point));
            assertThrows(TooManyRequestsException.class, () -> api.reverse(2, point));
            assertThrows(ServiceUnavailableException.class, () -> api.search(1, new Query("AAA", null)));
            assertEquals(2, count.get());
        } finally {
            server.stop(0);
        }
    }
}
