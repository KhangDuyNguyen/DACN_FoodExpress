package vn.hutech.fooddelivery.tracking;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;

import static vn.hutech.fooddelivery.tracking.TrackingRouteException.Reason.ROUTE_UNAVAILABLE;

@Component
final class RoutingBudgetService implements TrackingRouteQuota.Budget {
    private static final Logger LOG = LoggerFactory.getLogger(RoutingBudgetService.class);
    private final TransactionTemplate transaction;
    private final RoutingBudgetRepository repository;
    private final LongAdder committed = new LongAdder();
    private final LongAdder unavailable = new LongAdder();

    @Autowired
    RoutingBudgetService(DataSource dataSource) {
        this(dataSource, new RoutingBudgetRepository(dataSource));
    }

    RoutingBudgetService(DataSource dataSource, RoutingBudgetRepository repository) {
        this.repository = repository;
        transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        transaction.setTimeout(3);
    }

    private record Lease(String id, LocalDate day, Instant time) {}

    @Override
    public Runnable reserve(TrackingRouteQuota.Scope scope, Instant ignoredRequestTime) {
        if (scope.customerId() <= 0 || scope.orderId() <= 0
                || TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new TrackingRouteException(ROUTE_UNAVAILABLE);
        }
        long start = System.nanoTime();
        try {
            Lease lease = transaction.execute(status -> debit(scope));
            committed.increment();
            repository.verify(lease.id, lease.day, lease.time);
            if (System.nanoTime() - start >= TimeUnit.SECONDS.toNanos(8)) {
                throw new TrackingRouteException(ROUTE_UNAVAILABLE);
            }
            return () -> release(lease.id);
        } catch (TrackingRouteException failure) {
            if (failure.reason == ROUTE_UNAVAILABLE) reportUnavailable();
            throw failure;
        } catch (RuntimeException failure) {
            // Never retry or refund an ambiguous commit. Do not log SQL or request contents.
            reportUnavailable();
            throw new TrackingRouteException(ROUTE_UNAVAILABLE);
        }
    }

    private Lease debit(TrackingRouteQuota.Scope scope) {
        var latest = repository.lockGuard();
        Instant now = repository.now();
        LocalDateTime utc = LocalDateTime.ofInstant(now, ZoneOffset.UTC);
        LocalDate day = LocalDate.ofInstant(now, RoutingBudgetRepository.ZONE);
        repository.advanceDay(latest, day);
        int global = repository.lockDay(day, 0);
        int customer = repository.lockDay(day, scope.customerId());
        repository.checkDailyTotal(day, global);
        var order = repository.lockOrder(scope.orderId());
        if (order.last() != null && now.isBefore(order.last())) throw new TrackingRouteException(ROUTE_UNAVAILABLE);
        TrackingRouteQuota.checkLimits(global, customer, order.count(), order.last(), now);
        int slot = repository.lockSlot(scope, utc);
        return new Lease(repository.debit(scope, day, slot, utc), day, now);
    }

    private void release(String id) {
        try {
            repository.release(id);
        } catch (RuntimeException failure) {
            LOG.warn("Routing slot release unavailable; retaining debit until normal rollover and slot until expiry");
        }
    }

    private void reportUnavailable() {
        unavailable.increment();
        if (unavailable.sum() % 20 == 1) {
            LOG.warn("Routing admission unavailable, local committed={} unavailable={}", committed.sum(), unavailable.sum());
        }
    }
}
