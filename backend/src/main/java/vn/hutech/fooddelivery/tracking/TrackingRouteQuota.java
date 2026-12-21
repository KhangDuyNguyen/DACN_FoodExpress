package vn.hutech.fooddelivery.tracking;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;
import java.util.concurrent.atomic.LongAdder;

import static vn.hutech.fooddelivery.tracking.TrackingRouteException.Reason.ROUTE_RATE_LIMITED;
import static vn.hutech.fooddelivery.tracking.TrackingRouteException.Reason.ROUTE_UNAVAILABLE;

@Component
final class TrackingRouteQuota {
    static final int MAX_CONCURRENT = 4;
    private static final int MAX_WAITERS_PER_ORDER = 4;
    private static final int MAX_PER_DAY = 50;
    private static final int MAX_PER_ACCOUNT_DAY = 15;
    private static final int MAX_PER_ORDER = 10;
    static final int MAX_TRACKED_ORDERS = 4096;
    private static final Duration COOLDOWN = Duration.ofSeconds(15);

    interface Budget {
        /** Commit before returning. A successful call releases only its slot, never the debit. */
        Runnable reserve(Scope scope, Instant requestTime);
    }

    private final Budget budget;
    private final Map<Long, InFlight> activeOrders = new HashMap<>();
    private final LongAdder joined = new LongAdder();

    TrackingRouteQuota(Budget budget) {
        this.budget = budget;
    }

    long joinedCount() {
        return joined.sum();
    }

    record Scope(long orderId, long customerId, long driverId, String profile, RoutePoint destination) {
    }

    VietmapRoutingClient.RouteData execute(Scope scope, Instant now,
                                          Supplier<VietmapRoutingClient.RouteData> call) {
        Admission admission = admit(scope);
        InFlight flight = admission.flight();
        if (!admission.leader()) {
            try {
                return flight.result.join();
            } catch (CompletionException failure) {
                if (failure.getCause() instanceof TrackingRouteException routeFailure) {
                    throw routeFailure;
                }
                throw new TrackingRouteException(ROUTE_UNAVAILABLE);
            } finally {
                releaseWaiter(flight);
            }
        }

        try {
            Runnable releaseSlot = budget.reserve(scope, now);
            // Unknown outcome on timeout/crash: retain the slot until lease expiry.
            var route = call.get();
            releaseSlot.run();
            flight.result.complete(route);
            return route;
        } catch (RuntimeException | Error failure) {
            flight.result.completeExceptionally(failure);
            throw failure;
        } finally {
            release(scope);
        }
    }

    private synchronized Admission admit(Scope scope) {
        var active = activeOrders.get(scope.orderId());
        if (active != null) {
            if (!active.scope.equals(scope) || active.waiters >= MAX_WAITERS_PER_ORDER) {
                throw new TrackingRouteException(ROUTE_RATE_LIMITED, false, 15);
            }
            active.waiters++;
            joined.increment();
            return new Admission(active, false);
        }

        if (activeOrders.size() >= MAX_CONCURRENT
                || activeOrders.values().stream().anyMatch(flight -> flight.scope.customerId() == scope.customerId())) {
            throw new TrackingRouteException(ROUTE_RATE_LIMITED, false, 15);
        }
        var flight = new InFlight(scope);
        activeOrders.put(scope.orderId(), flight);
        return new Admission(flight, true);
    }

    static void checkLimits(int daily, int account, int order, Instant last, Instant now) {
        if (daily >= MAX_PER_DAY || account >= MAX_PER_ACCOUNT_DAY || order >= MAX_PER_ORDER) {
            throw new TrackingRouteException(ROUTE_RATE_LIMITED);
        }
        if (last != null && now.isBefore(last.plus(COOLDOWN))) {
            long retry = Duration.between(now, last.plus(COOLDOWN)).minusNanos(1).toSeconds() + 1;
            throw new TrackingRouteException(ROUTE_RATE_LIMITED, false, retry);
        }
    }

    private synchronized void release(Scope scope) {
        activeOrders.remove(scope.orderId());
    }

    private synchronized void releaseWaiter(InFlight flight) {
        flight.waiters--;
    }

    private record Admission(InFlight flight, boolean leader) {
    }

    private static final class InFlight {
        final Scope scope;
        final CompletableFuture<VietmapRoutingClient.RouteData> result = new CompletableFuture<>();
        int waiters;

        InFlight(Scope scope) {
            this.scope = scope;
        }
    }
}
