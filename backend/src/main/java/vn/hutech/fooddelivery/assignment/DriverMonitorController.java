package vn.hutech.fooddelivery.assignment;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;

@RestController
@RequestMapping("/api/admin/driver-monitoring")
@PreAuthorize("hasRole('ADMIN')")
public class DriverMonitorController {
    private final DriverMonitorRepository drivers;
    private final AssignmentService assignment;
    public DriverMonitorController(DriverMonitorRepository drivers, AssignmentService assignment) {
        this.drivers=drivers;
        this.assignment=assignment;
    }
    record Driver(long id, boolean online, String state, boolean stale, Double lat, Double lng,
                  LocalDateTime updated, Long orderId, String code) {}
    record View(LocalDateTime now, List<Driver> drivers, List<DecisionHistory.Round> decisions,
                List<DriverMonitorRepository.Outcome> outcomes) {}

    static Driver project(DriverMonitorRepository.Row row, LocalDateTime now) {
        var d = row.driver();
        if (!d.isOnline() && !d.hasActiveOrder()) return null;
        boolean fresh = row.fresh(now);
        boolean visible = row.validPosition(now) && "ACTIVE".equals(row.account()) && "APPROVED".equals(d.status());
        String state = d.hasActiveOrder() ? "BUSY" : d.hasPendingOffer() ? "OFFER" : row.reason(now);
        return new Driver(d.driverId(),d.isOnline(),state,!fresh,visible ? d.lat():null,
                visible ? d.lng():null,d.lastLocationAt(),row.orderId(),row.code());
    }
    @GetMapping
    public ResponseEntity<View> read() {
        var rows=drivers.rows(true);
        var now=LocalDateTime.now();
        var list=rows.stream().map(row->project(row,now)).filter(java.util.Objects::nonNull).toList();
        var rounds = assignment.recentDecisions().stream().limit(20).toList();
        // Offer responses occur after scoring. Never overwrite a decision with current state.
        var outcomes = drivers.outcomes(rounds).stream().filter(o -> rounds.stream().anyMatch(d ->
                java.util.Objects.equals(d.offerId(),o.id()) && d.orderId()==o.orderId()
                && java.util.Objects.equals(d.winner(),o.driverId()))).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
                new View(now,list,rounds,outcomes));
    }
}
