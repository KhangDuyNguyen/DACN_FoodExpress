package vn.hutech.fooddelivery.tracking;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static vn.hutech.fooddelivery.tracking.TrackingRouteException.Reason.*;

@Testcontainers
class RoutingBudgetIntegrationTest {
    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");
    private static HikariDataSource pool;
    private static JdbcTemplate jdbc;
    private static final Instant START = Instant.parse("2026-12-15T16:55:00Z");
    private volatile Instant now = START;
    private final AtomicInteger sent = new AtomicInteger();
    private final TrackingRouteQuota.Scope first = scope(1, 1);

    @BeforeAll
    static void setup() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(MYSQL.getJdbcUrl());
        config.setUsername(MYSQL.getUsername());
        config.setPassword(MYSQL.getPassword());
        pool = new HikariDataSource(config);
        jdbc = new JdbcTemplate(pool);
        new ResourceDatabasePopulator(new ClassPathResource(
                "db/migration/V20261215_01__routing_quota.sql")).execute(pool);
        jdbc.update("INSERT INTO routing_daily_quota VALUES ('2026-12-15',0,15),('2026-12-15',1,15)");
        new ResourceDatabasePopulator(new ClassPathResource(
                "db/migration/V20261225_01__routing_account_daily_limit.sql")).execute(pool);
        assertThat(jdbc.queryForList("SELECT used_count FROM routing_daily_quota ORDER BY subject_id", Integer.class))
                .containsExactly(15, 15);
        jdbc.update("UPDATE routing_daily_quota SET used_count=30 WHERE subject_id=1");
        assertThatThrownBy(() -> jdbc.update("UPDATE routing_daily_quota SET used_count=31 WHERE subject_id=1"))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE routing_daily_quota SET used_count=51 WHERE subject_id=0"))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThat(jdbc.queryForObject("SELECT reconciled FROM routing_quota_guard", Boolean.class)).isFalse();
    }

    @AfterAll
    static void close() {
        if (pool != null) pool.close();
    }

    @BeforeEach
    void reconcileEmptyContainerFixture() {
        jdbc.update("DELETE FROM routing_daily_quota");
        jdbc.update("DELETE FROM routing_order_quota");
        jdbc.update("UPDATE routing_quota_slot SET reservation_id=NULL, customer_id=NULL, order_id=NULL, expires_at=NULL");
        jdbc.update("UPDATE routing_quota_guard SET reconciled=1, latest_day='2026-12-15' WHERE id=1");
    }

    private static TrackingRouteQuota.Scope scope(long order, long customer) {
        return new TrackingRouteQuota.Scope(order, customer, 12, "motorcycle", new RoutePoint(43.252, -126.453));
    }

    private RoutingBudgetService instance() {
        return new RoutingBudgetService(pool, new RoutingBudgetRepository(pool) {
            @Override Instant now() { return now; }
        });
    }

    private void send(TrackingRouteQuota.Scope scope) {
        new TrackingRouteQuota(instance()).execute(scope, Instant.EPOCH, () -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            sent.incrementAndGet();
            return new VietmapRoutingClient.RouteData(null, 1, 1, null, now);
        });
    }

    private void rejected(TrackingRouteQuota.Scope scope, TrackingRouteException.Reason reason) {
        int before = sent.get();
        assertThatThrownBy(() -> send(scope)).isInstanceOfSatisfying(TrackingRouteException.class,
                e -> assertThat(e.reason).isEqualTo(reason));
        assertThat(sent.get()).isEqualTo(before);
    }

    private void assertDebits(int expected) {
        for (String sql : new String[]{
                "SELECT COALESCE(SUM(used_count),0) FROM routing_daily_quota WHERE subject_id=0",
                "SELECT COALESCE(SUM(used_count),0) FROM routing_daily_quota WHERE subject_id<>0",
                "SELECT COALESCE(SUM(used_count),0) FROM routing_order_quota"}) {
            assertThat(jdbc.queryForObject(sql, Integer.class)).isEqualTo(expected);
        }
    }

    @Test
    void restartAndMidnightDoNotReopenOrderOrCooldown() {
        for (int i = 0; i < 9; i++) {
            send(first);
            now = now.plusSeconds(15);
        }
        assertDebits(9);
        now = Instant.parse("2026-12-15T16:59:59Z");
        send(first);
        assertDebits(10);
        now = now.plusSeconds(15);
        rejected(first, ROUTE_RATE_LIMITED);
        send(scope(2, 1));
        now = now.plusMillis(14999);
        rejected(scope(2, 1), ROUTE_RATE_LIMITED);
        now = now.plusMillis(1);
        send(scope(2, 1));
        now = START;
        rejected(scope(3, 3), ROUTE_UNAVAILABLE);
        assertDebits(12);
    }

    @Test
    void twoInstancesCompeteForFinalDailyDebitThenRollAtVietnamMidnight() throws Exception {
        for (int i = 1; i <= 14; i++) send(scope(i, 1));
        assertDebits(14);
        send(scope(15, 1));
        assertDebits(15);
        for (int i = 16; i <= 29; i++) send(scope(i, 1));
        assertThat(race(scope(30, 1), scope(31, 1))).hasSize(1);
        assertDebits(30);
        rejected(scope(32, 1), ROUTE_RATE_LIMITED);
        for (int i = 31; i <= 49; i++) send(scope(i + 100, i));
        assertDebits(49);
        assertThat(race(scope(50, 50), scope(51, 51))).hasSize(1);
        rejected(scope(52, 52), ROUTE_RATE_LIMITED);
        assertDebits(50);
        now = Instant.parse("2026-12-15T17:00:00Z");
        send(scope(53, 1));
        assertDebits(51);
    }

    private ArrayList<Runnable> race(TrackingRouteQuota.Scope... scopes) throws Exception {
        var go = new CountDownLatch(1);
        var winners = new ArrayList<Runnable>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var work = new ArrayList<Future<Runnable>>();
            for (var scope : scopes) {
                work.add(executor.submit(() -> {
                    go.await();
                    try {
                        return instance().reserve(scope, Instant.EPOCH);
                    } catch (TrackingRouteException rejected) {
                        assertThat(rejected.reason).isEqualTo(ROUTE_RATE_LIMITED);
                        return null;
                    }
                }));
            }
            go.countDown();
            for (var future : work) {
                var release = future.get(5, TimeUnit.SECONDS);
                if (release != null) winners.add(release);
            }
        }
        return winners;
    }

    @Test
    void crashLeaseAndLateReleaseCannotStealSuccessorSlot() throws Exception {
        var crashed = race(first, first, scope(2, 1));
        assertThat(crashed).hasSize(1);
        assertThat(race(scope(3, 3), scope(4, 4), scope(5, 5), scope(6, 6))).hasSize(3);
        assertDebits(4);
        now = now.plusMillis(14999);
        rejected(scope(7, 7), ROUTE_RATE_LIMITED);
        now = now.plusMillis(1);
        var successor = instance().reserve(first, now);
        crashed.getFirst().run();
        rejected(scope(8, 1), ROUTE_RATE_LIMITED);
        successor.run();
        send(scope(8, 1));
        assertDebits(6);
    }

    @Test
    void unreconciledMissingSchemaOrInconsistentCountersNeverInvokeProvider() {
        jdbc.update("UPDATE routing_quota_guard SET reconciled=0 WHERE id=1");
        rejected(first, ROUTE_UNAVAILABLE);
        jdbc.update("UPDATE routing_quota_guard SET reconciled=1 WHERE id=1");
        jdbc.execute("RENAME TABLE routing_daily_quota TO fixture_outage");
        try {
            rejected(first, ROUTE_UNAVAILABLE);
        } finally {
            jdbc.execute("RENAME TABLE fixture_outage TO routing_daily_quota");
        }
        assertDebits(0);
        send(first);
        jdbc.update("UPDATE routing_daily_quota SET used_count=0 WHERE subject_id=0");
        rejected(scope(2, 2), ROUTE_UNAVAILABLE);
    }

    @Test
    void rollbackAtFinalSlotWriteAndLostAckAfterCommitHaveDifferentOutcomes() {
        var failure = new RoutingBudgetRepository(pool) {
            @Override Instant now() { return START; }
            @Override String debit(TrackingRouteQuota.Scope scope, java.time.LocalDate day, int slot,
                                   java.time.LocalDateTime utc) {
                super.debit(scope, day, slot, utc);
                throw new IllegalStateException("fixture before commit");
            }
        };
        assertThatThrownBy(() -> new RoutingBudgetService(pool, failure).reserve(first, now))
                .isInstanceOf(TrackingRouteException.class);
        assertDebits(0);
        var lostAck = new RoutingBudgetRepository(pool) {
            @Override Instant now() { return START; }
            @Override void verify(String id, java.time.LocalDate day, Instant reservedAt) {
                throw new IllegalStateException("fixture after commit");
            }
        };
        assertThatThrownBy(() -> new RoutingBudgetService(pool, lostAck).reserve(first, now))
                .isInstanceOf(TrackingRouteException.class);
        rejected(first, ROUTE_RATE_LIMITED);
        assertDebits(1);
    }

    @Test
    void httpStubCacheAndTimeoutAreChargedExactlyOnceEach() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/api/route/v4");
        var unblock = new CountDownLatch(1);
        server.createContext("/", exchange -> {
            try (exchange) {
                int request = sent.incrementAndGet();
                byte[] body = """
                        {"code":"OK","paths":[{"points_encoded":true,"points":"_p~iF~ps|U_ulLnnqC_mqNvxq\u0060@",
                        "distance":888234.5,"time":43210000}]}
                        """.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                if (request == 2) {
                    try { unblock.await(5, TimeUnit.SECONDS); }
                    catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
                }
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        var client = new VietmapRoutingClient(new ObjectMapper(), true, "fixture", endpoint, 1500);
        try {
            var fix = new OrderTrackingRouteResponse.Origin(42, 38.5, -120.2, Instant.now());
            var quota = new TrackingRouteQuota(instance());
            var reuse = new RouteReuse();
            java.util.function.Supplier<VietmapRoutingClient.RouteData> request = () ->
                    client.getRoute(first.profile(), new RoutePoint(fix.lat(), fix.lng()), first.destination(), fix);
            var data = reuse.resolve(quota, first, fix.recordedAt(), fix, request);
            assertThat(reuse.resolve(quota, first, data.generatedAt().plusSeconds(1), fix, request)).isSameAs(data);
            assertThat(reuse.stats().hits()).isEqualTo(1);
            assertDebits(1);
            now = now.plusSeconds(31);
            assertThatThrownBy(() -> reuse.resolve(quota, first, data.generatedAt().plusSeconds(31), fix, request))
                    .isInstanceOfSatisfying(TrackingRouteException.class,
                            e -> assertThat(e.reason).isEqualTo(ROUTE_UPSTREAM_TIMEOUT));
            rejected(first, ROUTE_RATE_LIMITED);
            assertThat(sent.get()).isEqualTo(2);
            assertDebits(2);
        } finally {
            unblock.countDown();
            client.close();
            server.stop(0);
        }
    }
}
