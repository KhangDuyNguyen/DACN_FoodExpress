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

    @Test void productionReverseOptInDoesNotEnablePlaces() {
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

    @Test void placesMustUseOwnProvisionedLedgerAndCannotExceedSix() throws Exception {
        Path places = dir.resolve("places.ledger");
        var live = ReverseBudget.places(places, clock);
        assertFalse(live.acquire());
        assertFalse(Files.exists(places));
        Files.writeString(file(), "FE-REVERSE-1 0 6 2000000100\n");
        assertFalse(ReverseBudget.places(file(), clock).acquire());
        for (String header : new String[]{"0 7 2000000100", "0 0 2000000100", "0 6 1999999999", "6 6 2000000100"}) {
            Files.writeString(places, "FE-PLACES-1 " + header + "\n");
            assertFalse(live.acquire());
        }
        Files.writeString(places, "FE-PLACES-1 0 6 2000000100\n");
        assertFalse(new ReverseBudget(places, clock).acquire());
        for (int i = 0; i < 6; i++) assertTrue(live.acquire());
        assertFalse(ReverseBudget.places(places, clock).acquire());
        assertEquals(1, Files.readAllLines(file()).size());
    }

    @Test void autocompleteAndSelectionShareCapAcrossUsersAndFailures() throws Exception {
        Path places = dir.resolve("places.ledger");
        Files.writeString(places, "FE-PLACES-1 3 6 2000000100\n");
        Files.writeString(file(), "FE-REVERSE-1 0 1 2000000100\n");
        var count = new AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/", exchange -> {
            try (exchange) {
                int n = count.incrementAndGet();
                String path = exchange.getRequestURI().getPath();
                String text = switch (path) {
                    case "/api/place/v4" -> "{\"display\":\"Site\",\"lat\":10.1,\"lng\":106.1}";
                    case "/api/autocomplete/v4" -> "[{\"display\":\"Site\",\"ref_id\":\"x\"}]";
                    case "/api/reverse/v4" -> "[{\"display\":\"Reverse\"}]";
                    default -> throw new AssertionError();
                };
                byte[] body = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(n == 3 ? 429 : 200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            var api = new VietmapPlaces(new ObjectMapper(), null, port, null, ReverseBudget.places(places, clock));
            Point point = new Point(BigDecimal.TEN, BigDecimal.ONE);
            assertThrows(ServiceUnavailableException.class, () -> api.reverse(1, point));
            Query q = new Query("ABC", null);
            var hit = api.search(1, q).getFirst();
            var choice = new ReverseGeocodeController.Choice(hit.refId());
            assertThrows(ServiceUnavailableException.class, () -> api.select(2, choice));
            assertEquals("Site", api.select(1, choice).addressLine());
            assertThrows(TooManyRequestsException.class, () -> api.search(2, q));
            assertEquals(3, count.get());
            var both = new VietmapPlaces(new ObjectMapper(), null, port, budget(), ReverseBudget.places(places, clock));
            assertThrows(TooManyRequestsException.class, () -> both.search(3, q));
            assertEquals("Reverse", both.reverse(1, point).addressLine());
            assertEquals(4, count.get());
            assertEquals(4, Files.readAllLines(places).size());
            assertEquals(2, Files.readAllLines(file()).size());
        } finally {
            server.stop(0);
        }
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
