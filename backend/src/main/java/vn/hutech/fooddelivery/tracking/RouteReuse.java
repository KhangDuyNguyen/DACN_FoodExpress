package vn.hutech.fooddelivery.tracking;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.function.Supplier;
import java.util.concurrent.atomic.LongAdder;
import vn.hutech.fooddelivery.tracking.VietmapRoutingClient.RouteData;
import vn.hutech.fooddelivery.tracking.TrackingRouteQuota.Scope;
import vn.hutech.fooddelivery.tracking.OrderTrackingRouteResponse.Origin;

/** Only invoked after ownership, state and GPS freshness checks. No tile storage. */
final class RouteReuse {
    private final LinkedHashMap<Scope, RouteData> recent = new LinkedHashMap<>();
    private final LongAdder calls = new LongAdder(), hits = new LongAdder(), misses = new LongAdder(),
            errors = new LongAdder(), nanos = new LongAdder();

    record Stats(long calls, long hits, long misses, long errors, long nanos) {}
    Stats stats() { return new Stats(calls.sum(), hits.sum(), misses.sum(), errors.sum(), nanos.sum()); }

    RouteData resolve(TrackingRouteQuota quota, Scope scope, Instant now, Origin fix, Supplier<RouteData> request) {
        synchronized (recent) {
            recent.entrySet().removeIf(e -> !now.isBefore(e.getValue().generatedAt().plusSeconds(30))
                    || (e.getKey().orderId() == scope.orderId() && !scope.equals(e.getKey())));
            var old = recent.get(scope);
            if (old != null && !now.isBefore(old.generatedAt()) && compatible(old, fix, now)) {
                hits.increment();
                return old;
            }
            recent.remove(scope);
        }
        misses.increment();
        var data = quota.execute(scope, now, () -> {
            calls.increment();
            long start = System.nanoTime();
            try {
                var result = request.get();
                synchronized (recent) {
                    if (result.geometry() != null && result.geometry().coordinates().size() <= 5000) {
                        recent.put(scope, result);
                        if (recent.size() > 64) recent.pollFirstEntry();
                    }
                }
                return result;
            } catch (RuntimeException failure) {
                errors.increment();
                throw failure;
            } finally {
                nanos.add(System.nanoTime() - start);
                if (calls.sum() % 10 == 0)
                    org.slf4j.LoggerFactory.getLogger(RouteReuse.class).info("Route totals {}", stats());
            }
        });
        // A concurrent waiter may have a different GPS sample from the leader.
        if (!compatible(data, fix, now))
            throw new TrackingRouteException(TrackingRouteException.Reason.ROUTE_CONTEXT_CHANGED);
        return data;
    }

    private boolean compatible(RouteData data, Origin fix, Instant now) {
        Origin start = data.origin();
        return !start.recordedAt().isBefore(now.minusSeconds(60))
                && new RoutePoint(start.lat(), start.lng()).distanceTo(new RoutePoint(fix.lat(), fix.lng())) <= 25;
    }
}
