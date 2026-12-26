package vn.hutech.fooddelivery.assignment;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import vn.hutech.fooddelivery.driver.performance.DriverPerformanceRepository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import static vn.hutech.fooddelivery.assignment.AssignmentOfferRepository.InvitationHistory.NEVER_INVITED;

/** Dieu phoi noi bo. Chi goi sau khi transaction tao Order da commit. */
@Service
public class AssignmentService {

    private final AssignmentRepository candidates;
    private final DecisionHistory decisions = new DecisionHistory();
    java.util.List<DecisionHistory.Round> recentDecisions() { return decisions.list(); }
    private final AssignmentOfferRepository offers;
    private final OfferCreationService creation;
    private final Clock clock;
    private final DriverPerformanceRepository performance;
    private final DriverAssignmentScoring scoring = new DriverAssignmentScoring();
    private final NearestDriverSelector selector = new NearestDriverSelector();

    @Autowired
    public AssignmentService(AssignmentRepository candidates, AssignmentOfferRepository offers,
                             OfferCreationService creation, DriverPerformanceRepository performance) {
        this(candidates, offers, creation, Clock.systemDefaultZone(), performance);
    }

    AssignmentService(AssignmentRepository candidates, AssignmentOfferRepository offers,
                      OfferCreationService creation, Clock clock, DriverPerformanceRepository performance) {
        this.candidates = candidates;
        this.offers = offers;
        this.creation = creation;
        this.clock = clock;
        this.performance = performance;
    }

    /**
     * Khong dung snapshot cua transaction ben goi; moi lan thu ghi co transaction rieng.
     * Optional rong chi bieu thi khong con ung vien hop le; loi JDBC/lock van truyen ra ngoai.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Optional<AssignmentOffer> createOffer(long orderId) {
        if (orderId <= 0) {
            throw new IllegalArgumentException("orderId phai duong");
        }
        var order = offers.findOrder(orderId);
        if (order.isEmpty() || !order.get().canAssign() || offers.hasOfferedForOrder(orderId)) {
            return Optional.empty();
        }
        var restaurant = offers.findRestaurant(order.get().restaurantId()).orElseThrow(
                () -> new IllegalStateException("Khong tim thay nha hang cua don hang"));
        LocalDateTime now = LocalDateTime.now(clock);
        var history = offers.findInvitationHistory(orderId);
        var pool = candidates.pool(now);
        var eligible = pool.eligible().stream()
                .filter(driver -> history.getOrDefault(driver.driverId(), NEVER_INVITED).canInvite(now)).toList();
        Map<Long, DriverCandidate> byId = eligible.stream()
                .collect(Collectors.toMap(DriverCandidate::driverId, Function.identity()));
        var distances = selector.rank(restaurant.lat().doubleValue(), restaurant.lng().doubleValue(), eligible, now);
        var entries = new ArrayList<DecisionHistory.Entry>();
        var excluded = new java.util.LinkedHashMap<>(pool.excluded());
        for (var candidate : pool.eligible()) {
            long id = candidate.driverId();
            var invitation = history.getOrDefault(id, NEVER_INVITED);
            if (!invitation.canInvite(now)) excluded.put(id, invitation.rejected() ? "REJECTED" : "COOLDOWN");
        }
        excluded.forEach((id,reason) -> entries.add(new DecisionHistory.Entry(id,reason,
                history.containsKey(id),null,null,null,null,false)));
        if (distances.isEmpty()) {
            decisions.add(new DecisionHistory.Round(orderId,now,null,null,java.util.List.copyOf(entries)));
            return Optional.empty();
        }
        var metrics = performance.load(distances.stream().map(RankedDriver::driverId).toList());
        var ranked = new ArrayList<>(scoring.rank(distances, metrics));
        // Stable sort: invitation history has priority; scoring/distance/id order survives inside each group.
        ranked.sort(Comparator.comparing(driver -> history
                .getOrDefault(driver.driverId(), NEVER_INVITED).previouslyInvited()));
        Optional<AssignmentOffer> result = Optional.empty();
        int rank = 0;
        for (RankedDriver driver : ranked) {
            long id = driver.driverId();
            String reason = "LOWER_PRIORITY";
            if (result.isEmpty()) {
                result = creation.tryCreateOffer(orderId, byId.get(id), restaurant);
                reason = result.isPresent() ? "SELECTED" : "RECHECK_FAILED";
            }
            var metric = metrics.get(id);
            var score = scoring.score(driver.distanceKm(),metric);
            entries.add(new DecisionHistory.Entry(id,reason,history.containsKey(id),++rank,
                    driver.distanceKm(),score,score.total(),metric.deliveredCount()<10));
        }
        decisions.add(new DecisionHistory.Round(orderId,now,result.map(AssignmentOffer::id).orElse(null),
                result.map(AssignmentOffer::driverId).orElse(null),java.util.List.copyOf(entries)));
        return result;
    }
}
