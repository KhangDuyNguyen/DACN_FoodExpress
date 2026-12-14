package vn.hutech.fooddelivery.assignment;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DriverMonitorRepository {
    private final NamedParameterJdbcTemplate jdbc;
    public DriverMonitorRepository(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    record Row(DriverCandidate driver, String account, Long orderId, String code) {
        boolean fresh(LocalDateTime now) {
            return validPosition(now) && !driver.lastLocationAt().isBefore(now.minusSeconds(60));
        }
        boolean validPosition(LocalDateTime now) {
            var t = driver.lastLocationAt();
            return t != null && !t.isAfter(now)
                && driver.lat()!=null && Math.abs(driver.lat())<=90
                && driver.lng()!=null && Math.abs(driver.lng())<=180;
        }
        String reason(LocalDateTime now) {
            if (!"ACTIVE".equals(account)) return "ACCOUNT";
            if (!"APPROVED".equals(driver.status())) return "APPROVAL";
            if (!driver.isOnline()) return "OFFLINE";
            if (driver.hasActiveOrder()) return "BUSY";
            if (driver.hasPendingOffer()) return "OFFER";
            return fresh(now) ? "READY" : "GPS";
        }
    }

    record Outcome(long id, long orderId, long driverId, String status,
                   LocalDateTime respondedAt, LocalDateTime expiresAt) {}

    List<Outcome> outcomes(List<DecisionHistory.Round> rounds) {
        var ids = rounds.stream().map(DecisionHistory.Round::offerId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return List.of();
        return jdbc.query("""
                SELECT id, order_id, driver_id, status, responded_at, expires_at
                FROM order_assignments WHERE id IN (:ids)
                """, Map.of("ids", ids), (rs,i) -> new Outcome(rs.getLong("id"),
                rs.getLong("order_id"), rs.getLong("driver_id"), rs.getString("status"),
                rs.getObject("responded_at",LocalDateTime.class),
                rs.getObject("expires_at",LocalDateTime.class)));
    }

    List<Row> rows(boolean monitor) {
        return jdbc.query("""
            SELECT d.id,d.status,d.is_online,d.current_lat,d.current_lng,d.last_location_at,
                   CASE WHEN u.role='DRIVER' THEN u.status ELSE 'INVALID' END account_state,
                   o.id active_id, a.order_id pending_id, COALESCE(o.code,p.code) order_code
              FROM drivers d JOIN users u ON d.user_id=u.id
              LEFT JOIN orders o ON o.id=(SELECT MAX(x.id) FROM orders x WHERE x.driver_id=d.id
                AND x.status NOT IN ('DELIVERED','CANCELLED','REJECTED'))
              LEFT JOIN order_assignments a ON a.id=(SELECT MAX(y.id) FROM order_assignments y
                WHERE y.driver_id=d.id AND y.status='OFFERED')
              LEFT JOIN orders p ON p.id=a.order_id
             WHERE :monitor=FALSE OR d.is_online=TRUE OR o.id IS NOT NULL
             ORDER BY d.id
            """, Map.of("monitor",monitor), (rs,i)->{
                var active=rs.getObject("active_id",Long.class);
                var pending=rs.getObject("pending_id",Long.class);
                var driver=new DriverCandidate(rs.getLong("id"),rs.getString("status"),rs.getBoolean("is_online"),
                    rs.getObject("current_lat",Double.class),rs.getObject("current_lng",Double.class),
                    rs.getObject("last_location_at",LocalDateTime.class),active!=null,pending!=null);
                return new Row(driver,rs.getString("account_state"),active!=null?active:pending,rs.getString("order_code"));
            });
    }
}
