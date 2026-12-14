package vn.hutech.fooddelivery.assignment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import vn.hutech.fooddelivery.assignment.AssignmentOfferRepository.InvitationHistory;
import vn.hutech.fooddelivery.assignment.AssignmentOfferRepository.OrderSnapshot;
import vn.hutech.fooddelivery.assignment.AssignmentOfferRepository.RestaurantLocation;
import vn.hutech.fooddelivery.driver.performance.DriverPerformanceRepository;
import vn.hutech.fooddelivery.driver.performance.DriverPerformanceRepository.Performance;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Shared reference vectors checked separately by dispatchSimulation.spec.ts and by the real assignment service. */
class DispatchParityTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-14T05:00:00Z"), ZoneOffset.UTC);

    static JsonNode[] cases() throws IOException {
        try (var input = DispatchParityTest.class.getResourceAsStream("/dispatch-parity.json")) {
            return new ObjectMapper().readValue(input, JsonNode[].class);
        }
    }

    @ParameterizedTest(name = "Lab scenario {index}")
    @MethodSource("cases")
    void verifySimulationAgainstJava(JsonNode example) {
        var scene = example.required("scene");
        var expected = example.required("expected");
        var repo = mock(AssignmentRepository.class);
        var offers = mock(AssignmentOfferRepository.class);
        var creation = mock(OfferCreationService.class);
        var performance = mock(DriverPerformanceRepository.class);
        var service = new AssignmentService(repo, offers, creation, CLOCK, performance);
        var now = LocalDateTime.now(CLOCK);
        var place = scene.required("restaurant");
        var restaurant = new RestaurantLocation(1, place.required("lat").decimalValue(), place.required("lng").decimalValue());
        when(offers.findOrder(1)).thenReturn(Optional.of(new OrderSnapshot(1, 1, null, scene.required("status").asText())));
        when(offers.findRestaurant(1)).thenReturn(Optional.of(restaurant));

        var eligible = new ArrayList<DriverCandidate>();
        var excluded = new LinkedHashMap<Long,String>();
        var metrics = new HashMap<Long, Performance>();
        var history = new HashMap<Long, InvitationHistory>();
        for (var d : scene.required("drivers")) {
            long id = d.required("id").asLong();
            var age = d.required("gpsAge");
            var driver = new DriverCandidate(id, d.get("approved").asBoolean() ? "APPROVED" : "PENDING",
                    d.get("online").asBoolean(), d.get("lat").asDouble(), d.get("lng").asDouble(),
                    age.isNull() ? null : now.minusSeconds(age.asLong()), d.get("busy").asBoolean(), d.get("pending").asBoolean());
            String account = !d.get("driverRole").asBoolean() ? "INVALID" : d.get("active").asBoolean() ? "ACTIVE" : "LOCKED";
            String reason = new DriverMonitorRepository.Row(driver, account, null, null).reason(now);
            if ("READY".equals(reason)) eligible.add(driver);
            else excluded.put(id, reason);
            var rating = d.required("rating");
            metrics.put(id, new Performance(d.get("delivered").asLong(), d.get("accepted").asLong(), d.get("rejected").asLong(),
                    rating.isNull() ? 0 : 1, rating.isNull() ? null : rating.asDouble(), null));
            String invitation = d.required("invitation").asText();
            if (!invitation.equals("never")) {
                history.put(id, new InvitationHistory(true, invitation.equals("rejected"), invitation.equals("unknownExpiry"),
                        invitation.equals("expired") ? now.minusSeconds(d.get("expiredAgo").asLong()) : null));
            }
            // Only the locked write is stubbed. A lost recheck must advance to the next candidate.
            when(creation.tryCreateOffer(1, driver, restaurant)).thenReturn(d.get("recheckFails").asBoolean()
                    ? Optional.empty() : Optional.of(new AssignmentOffer(2, 1, id, BigDecimal.ZERO, now, now.plusSeconds(30))));
        }
        when(repo.pool(now)).thenReturn(new AssignmentRepository.Pool(eligible, excluded));
        when(offers.findInvitationHistory(1)).thenReturn(history);
        when(performance.load(anyCollection())).thenReturn(metrics);
        var result = service.createOffer(1);
        assertEquals(!expected.get("winner").isNull(), result.isPresent());
        assertEquals(expected.get("assignable").asBoolean(), !service.recentDecisions().isEmpty());
        if (service.recentDecisions().isEmpty()) {
            verifyNoInteractions(creation);
            return;
        }
        var round = service.recentDecisions().getFirst();
        assertEquals(expected.get("winner").isNull() ? null : Long.valueOf(expected.get("winner").asLong()), round.winner());
        assertEquals(expected.get("entries").size(), round.entries().size());
        for (int index = 0; index < round.entries().size(); index++) {
            var entry = round.entries().get(index);
            var e = expected.get("entries").get(index);
            assertEquals(e.get("driverId").asLong(), entry.driverId());
            assertEquals(e.get("reason").asText(), entry.reason());
            assertEquals(e.get("invited").asBoolean(), entry.invited());
            assertEquals(e.get("neutral").asBoolean(), entry.neutral());
            if (e.get("rank").isNull()) {
                assertNull(entry.rank());
                assertNull(entry.km());
                assertNull(entry.total());
                assertNull(entry.points());
            } else {
                assertEquals(e.get("rank").asInt(), entry.rank());
                assertEquals(e.get("km").asDouble(), entry.km(), 1e-6);
                assertEquals(e.get("total").asDouble(), entry.total(), 1e-6);
                var p = e.get("points");
                assertEquals(p.get("distance").asDouble(), entry.points().distance(), 1e-6);
                assertEquals(p.get("completion").asDouble(), entry.points().completion(), 1e-6);
                assertEquals(p.get("acceptance").asDouble(), entry.points().acceptance(), 1e-6);
                assertEquals(p.get("rating").asDouble(), entry.points().rating(), 1e-6);
            }
        }
    }
}
