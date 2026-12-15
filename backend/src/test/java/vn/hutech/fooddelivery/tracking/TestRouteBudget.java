package vn.hutech.fooddelivery.tracking;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

/** Unit-test ledger with caller-controlled time. Production admits only through MySQL. */
final class TestRouteBudget implements TrackingRouteQuota.Budget {
    private final Map<Long, Integer> daily = new HashMap<>();
    private final Map<Long, Integer> orders = new HashMap<>();
    private final Map<Long, Instant> last = new HashMap<>();
    private LocalDate day;

    @Override
    public synchronized Runnable reserve(TrackingRouteQuota.Scope scope, Instant now) {
        var today = now.atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate();
        if (!today.equals(day)) {
            day = today;
            daily.clear();
        }
        TrackingRouteQuota.checkLimits(daily.getOrDefault(0L, 0), daily.getOrDefault(scope.customerId(), 0),
                orders.getOrDefault(scope.orderId(), 0), last.get(scope.orderId()), now);
        daily.merge(0L, 1, Integer::sum);
        daily.merge(scope.customerId(), 1, Integer::sum);
        orders.merge(scope.orderId(), 1, Integer::sum);
        last.put(scope.orderId(), now);
        return () -> {};
    }
}
