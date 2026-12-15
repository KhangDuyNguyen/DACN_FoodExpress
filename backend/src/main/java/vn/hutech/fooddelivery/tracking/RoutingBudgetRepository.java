package vn.hutech.fooddelivery.tracking;

import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import static vn.hutech.fooddelivery.tracking.TrackingRouteException.Reason.ROUTE_RATE_LIMITED;
import static vn.hutech.fooddelivery.tracking.TrackingRouteException.Reason.ROUTE_UNAVAILABLE;

/** Serialized by the reconciliation row. All DATETIME columns are UTC, never JVM local time. */
class RoutingBudgetRepository {
    static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String CLEAR_SLOT = """
            UPDATE routing_quota_slot SET reservation_id=NULL, customer_id=NULL, order_id=NULL, expires_at=NULL
            """;
    private final JdbcTemplate jdbc;

    RoutingBudgetRepository(DataSource dataSource) {
        jdbc = new JdbcTemplate(dataSource);
        jdbc.setQueryTimeout(3);
    }

    Instant now() {
        return jdbc.queryForObject("SELECT UTC_TIMESTAMP(6)", LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    LocalDate lockGuard() {
        LocalDate latest = jdbc.queryForObject("""
                SELECT latest_day FROM routing_quota_guard WHERE id=1 AND reconciled=1 FOR UPDATE
                """, LocalDate.class);
        if (latest == null) throw new TrackingRouteException(ROUTE_UNAVAILABLE);
        return latest;
    }

    void advanceDay(LocalDate latest, LocalDate day) {
        if (day.isBefore(latest)) throw new TrackingRouteException(ROUTE_UNAVAILABLE);
        if (day.isAfter(latest)) {
            requireOne(jdbc.update("UPDATE routing_quota_guard SET latest_day=? WHERE id=1 AND latest_day=?",
                    day, latest));
        }
    }

    int lockDay(LocalDate day, long subject) {
        var counts = jdbc.query("""
                SELECT used_count FROM routing_daily_quota WHERE quota_day=? AND subject_id=? FOR UPDATE
                """, (rs, index) -> rs.getInt(1), day, subject);
        if (!counts.isEmpty()) return counts.getFirst();
        requireOne(jdbc.update("INSERT INTO routing_daily_quota(quota_day,subject_id) VALUES (?,?)", day, subject));
        return 0;
    }

    void checkDailyTotal(LocalDate day, int global) {
        int sum = jdbc.queryForObject("""
                SELECT COALESCE(SUM(used_count),0) FROM routing_daily_quota WHERE quota_day=? AND subject_id<>0
                """, Integer.class, day);
        if (sum != global) throw new TrackingRouteException(ROUTE_UNAVAILABLE);
    }

    record OrderUsage(int count, Instant last) {}

    OrderUsage lockOrder(long orderId) {
        var rows = jdbc.query("""
                SELECT used_count, last_reserved_at FROM routing_order_quota WHERE order_id=? FOR UPDATE
                """, (rs, index) -> {
            var last = rs.getObject(2, LocalDateTime.class);
            return new OrderUsage(rs.getInt(1), last == null ? null : last.toInstant(ZoneOffset.UTC));
        }, orderId);
        if (!rows.isEmpty()) return rows.getFirst();
        if (jdbc.queryForObject("SELECT COUNT(*) FROM routing_order_quota", Integer.class)
                >= TrackingRouteQuota.MAX_TRACKED_ORDERS) {
            throw new TrackingRouteException(ROUTE_RATE_LIMITED);
        }
        requireOne(jdbc.update("INSERT INTO routing_order_quota(order_id) VALUES (?)", orderId));
        return new OrderUsage(0, null);
    }

    private record Slot(int id, Long customer, Long order) {}

    int lockSlot(TrackingRouteQuota.Scope scope, LocalDateTime utc) {
        jdbc.update(CLEAR_SLOT + "WHERE expires_at<=?", utc);
        var slots = jdbc.query("""
                SELECT slot_id, customer_id, order_id FROM routing_quota_slot ORDER BY slot_id FOR UPDATE
                """, (rs, index) -> new Slot(rs.getInt(1), rs.getObject(2, Long.class), rs.getObject(3, Long.class)));
        if (slots.size() != TrackingRouteQuota.MAX_CONCURRENT) throw new TrackingRouteException(ROUTE_UNAVAILABLE);
        int free = 0;
        for (var slot : slots) {
            if (slot.customer == null) {
                if (free == 0) free = slot.id;
            } else if (slot.customer == scope.customerId() || slot.order == scope.orderId()) {
                throw new TrackingRouteException(ROUTE_RATE_LIMITED, false, 15);
            }
        }
        if (free == 0) throw new TrackingRouteException(ROUTE_RATE_LIMITED, false, 15);
        return free;
    }

    String debit(TrackingRouteQuota.Scope scope, LocalDate day, int slot, LocalDateTime utc) {
        for (long subject : new long[]{0, scope.customerId()}) {
            requireOne(jdbc.update("""
                    UPDATE routing_daily_quota SET used_count=used_count+1 WHERE quota_day=? AND subject_id=?
                    """, day, subject));
        }
        requireOne(jdbc.update("""
                UPDATE routing_order_quota SET used_count=used_count+1, last_reserved_at=? WHERE order_id=?
                """, utc, scope.orderId()));
        String id = UUID.randomUUID().toString();
        requireOne(jdbc.update("""
                UPDATE routing_quota_slot SET reservation_id=?, customer_id=?, order_id=?, expires_at=?
                WHERE slot_id=? AND reservation_id IS NULL
                """, id, scope.customerId(), scope.orderId(), utc.plusSeconds(15), slot));
        return id;
    }

    void verify(String id, LocalDate day, Instant reservedAt) {
        // Check guard and lease again after commit. Keep >6s for the 4s HTTP deadline.
        var expires = jdbc.queryForObject("""
                SELECT s.expires_at FROM routing_quota_slot s
                JOIN routing_quota_guard g ON g.id=1 AND g.reconciled=1 AND g.latest_day=?
                WHERE s.reservation_id=?
                """, LocalDateTime.class, day, id);
        Instant fresh = now();
        if (fresh.isBefore(reservedAt) || !LocalDate.ofInstant(fresh, ZONE).equals(day)
                || !expires.toInstant(ZoneOffset.UTC).isAfter(fresh.plusSeconds(6))) {
            throw new TrackingRouteException(ROUTE_UNAVAILABLE);
        }
    }

    void release(String id) {
        jdbc.update(CLEAR_SLOT + "WHERE reservation_id=?", id);
    }

    private static void requireOne(int affected) {
        if (affected != 1) throw new TrackingRouteException(ROUTE_UNAVAILABLE);
    }
}
