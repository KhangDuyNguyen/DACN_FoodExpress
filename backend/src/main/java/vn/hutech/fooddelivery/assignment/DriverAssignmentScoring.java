package vn.hutech.fooddelivery.assignment;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import vn.hutech.fooddelivery.driver.performance.DriverPerformanceRepository.Performance;

/** Multi-Criteria Scoring policy; scores never change eligibility or invitation-history priority. */
public final class DriverAssignmentScoring {
    public record Score(double distance, double completion, double acceptance, double rating) {
        public double total() { return distance + completion + acceptance + rating; }
    }
    public record ScoredDriver(RankedDriver driver, Score score) {}
    public static final Comparator<ScoredDriver> ORDER = Comparator
            .comparingDouble((ScoredDriver d) -> d.score().total()).reversed()
            .thenComparingDouble(d -> d.driver().distanceKm())
            .thenComparingLong(d -> d.driver().driverId());

    public Score score(double distanceKm, Performance performance) {
        if (!Double.isFinite(distanceKm) || distanceKm < 0) throw new IllegalArgumentException("Invalid distance");
        Objects.requireNonNull(performance, "performance");
        double distance = 50.0 / (1.0 + distanceKm / 5.0);
        if (performance.deliveredCount() < 10) return new Score(distance, 16, 16, 8);
        // Counts distinguish true zero acceptance from a missing sample; repository excludes invalid responses.
        double samples = (double) performance.acceptedCount() + performance.rejectedCount();
        double acceptance = samples == 0 ? 16 : 20.0 * performance.acceptedCount() / samples;
        double rating = performance.averageRating() == null ? 8 : 10.0 * performance.averageRating() / 5.0;
        return new Score(distance, 20, acceptance, rating);
    }

    public List<RankedDriver> rank(List<RankedDriver> eligible, Map<Long, Performance> performance) {
        return eligible.stream().map(d -> new ScoredDriver(d, score(d.distanceKm(), performance.get(d.driverId()))))
                .sorted(ORDER).map(ScoredDriver::driver).toList();
    }
}
