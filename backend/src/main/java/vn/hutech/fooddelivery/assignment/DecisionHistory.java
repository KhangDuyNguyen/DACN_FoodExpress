package vn.hutech.fooddelivery.assignment;

import java.time.LocalDateTime;
import java.util.*;

final class DecisionHistory {
    record Entry(long driverId, String reason, boolean invited, Integer rank, Double km,
                 DriverAssignmentScoring.Score points, Double total, boolean neutral) {}
    record Round(long orderId, LocalDateTime at, Long offerId, Long winner, List<Entry> entries) {}
    private final Deque<Round> recent = new ArrayDeque<>();

    synchronized void add(Round round) {
        if (round.offerId() == null) {
            var previous = recent.stream().filter(d -> d.orderId()==round.orderId()).findFirst();
            previous.filter(d -> d.offerId()==null && d.entries().equals(round.entries()))
                    .ifPresent(recent::remove);
        }
        recent.addFirst(round);
        while (recent.size()>100) recent.removeLast();
    }
    synchronized List<Round> list() { return List.copyOf(recent); }
}
