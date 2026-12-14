package vn.hutech.fooddelivery.assignment;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Regression fixtures exist only in a disposable loopback Testcontainers MySQL. */
@JdbcTest(properties = {"spring.config.import=", "debug=false",
        "logging.level.org.springframework.jdbc=INFO"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({AssignmentRepository.class, AssignmentOfferRepository.class, DriverOfferRepository.class,
        AssignmentRecoveryRepository.class, AssignmentAccountEligibilityIntegrationTest.Services.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Testcontainers(disabledWithoutDocker = true)
class AssignmentAccountEligibilityIntegrationTest {
    static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 4, 12, 0);
    @Container @ServiceConnection
    static MySQLContainer<?> mysql = new vn.hutech.fooddelivery.deploy.DeployTestMySql();
    @Autowired NamedParameterJdbcTemplate jdbc;
    @Autowired AssignmentRepository candidates;
    @Autowired AssignmentOfferRepository parents;
    @Autowired DriverOfferRepository offers;
    @Autowired OfferCreationService creation;
    @Autowired AssignmentOfferLifecycleService lifecycle;

    @TestConfiguration(proxyBeanMethods = false)
    static class Services {
        @Bean Clock clock() {
            var zone = ZoneId.of("Asia/Ho_Chi_Minh");
            return Clock.fixed(NOW.atZone(zone).toInstant(), zone);
        }
        @Bean OfferCreationService creation(AssignmentOfferRepository parents, Clock clock,
                                            ApplicationEventPublisher events) {
            return new OfferCreationService(parents, clock, events);
        }
        @Bean AssignmentOfferLifecycleService lifecycle(AssignmentOfferRepository parents,
                DriverOfferRepository offers, AssignmentRecoveryRepository recovery, Clock clock) {
            return new AssignmentOfferLifecycleService(parents, offers, recovery, clock);
        }
    }

    @BeforeEach void disposableFixtures() {
        jdbc.update("DELETE FROM order_assignments", Map.of());
        jdbc.update("DELETE FROM reviews", Map.of());
        jdbc.update("DELETE FROM orders", Map.of());
        jdbc.update("DELETE FROM drivers", Map.of());
        jdbc.update("DELETE FROM restaurants WHERE id=900001", Map.of());
        jdbc.update("DELETE FROM merchants WHERE id=900001", Map.of());
        jdbc.update("DELETE FROM users WHERE id>=900000", Map.of());
        user(900001, "CUSTOMER"); user(900002, "MERCHANT"); user(900003, "DRIVER");
        jdbc.update("INSERT INTO merchants(id,owner_user_id,business_name) VALUES(900001,900002,'SYNTHETIC TEST')", Map.of());
        jdbc.update("INSERT INTO restaurants(id,merchant_id,name,address,lat,lng) VALUES(900001,900001,'SYNTHETIC TEST','SYNTHETIC',10,106)", Map.of());
        jdbc.update("""
            INSERT INTO drivers(id,user_id,status,is_online,current_lat,current_lng,last_location_at)
            VALUES(900001,900003,'APPROVED',TRUE,10,106,'2026-11-04 12:00:00')
            """, Map.of());
        jdbc.update("""
            INSERT INTO orders(id,code,customer_id,restaurant_id,status,receiver_name,receiver_phone,
              delivery_address,delivery_lat,delivery_lng,subtotal,total_amount)
            VALUES(900001,'ACCT-TEST-900001',900001,900001,'PLACED','SYNTHETIC','0000000000',
              'SYNTHETIC',10,106,50000,50000)
            """, Map.of());
    }
    private void user(long id, String role) {
        jdbc.update("""
            INSERT INTO users(id,full_name,phone,password_hash,role,status)
            VALUES(:id,'SYNTHETIC TEST',:phone,'unusable-test-only-hash',:role,'ACTIVE')
            """, Map.of("id", id, "phone", "0000" + id, "role", role));
    }
    private void status(String status) {
        jdbc.update("UPDATE users SET status=:status WHERE id=900003", Map.of("status",status));
    }
    @Test void activeAccountStillGetsOffer() {
        var candidate = candidates.findEligibleCandidates(NOW).getFirst();
        assertEquals(900001, candidate.driverId());
        assertTrue(creation.tryCreateOffer(900001, candidate, parents.findRestaurant(900001).orElseThrow()).isPresent());
        assertTrue(offers.lockDriverForUser(900001,900003).isPresent());
    }
    @ParameterizedTest @ValueSource(strings={"LOCKED","PENDING","DELETED"})
    void invalidAccountExcludedFromSnapshotAndAcceptLock(String status) {
        status(status);
        assertTrue(candidates.findEligibleCandidates(NOW).isEmpty());
        assertTrue(offers.lockDriverForUser(900001,900003).isEmpty());
        assertTrue(parents.lockDriver(900001).isPresent(), "Lifecycle must retain an unfiltered Driver lock");
    }
    @ParameterizedTest @ValueSource(strings={"LOCKED","PENDING","DELETED"})
    void accountChangedAfterSnapshotCannotCreateOffer(String status) {
        var candidate = candidates.findEligibleCandidates(NOW).getFirst();
        status(status);
        assertTrue(creation.tryCreateOffer(900001,candidate,parents.findRestaurant(900001).orElseThrow()).isEmpty());
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM order_assignments",Map.of(),Integer.class));
    }
    @Test void wrongRoleCannotReceiveOrAcceptOffer() {
        var candidate = candidates.findEligibleCandidates(NOW).getFirst();
        jdbc.update("UPDATE users SET role='CUSTOMER' WHERE id=900003",Map.of());
        assertTrue(candidates.findEligibleCandidates(NOW).isEmpty());
        assertTrue(offers.lockDriverForUser(900001,900003).isEmpty());
        assertTrue(creation.tryCreateOffer(900001,candidate,parents.findRestaurant(900001).orElseThrow()).isEmpty());
    }
    @Test void lockedAccountDoesNotPreventExpiredOfferCleanup() {
        status("LOCKED");
        jdbc.update("""
            INSERT INTO order_assignments(id,order_id,driver_id,status,offered_at,expires_at)
            VALUES(900001,900001,900001,'OFFERED','2026-11-04 11:59:29','2026-11-04 11:59:59')
            """,Map.of());
        assertEquals("EXPIRED",lifecycle.reconcileOffer(900001).orElseThrow().status());
        assertEquals("EXPIRED",jdbc.queryForObject("SELECT status FROM order_assignments WHERE id=900001",Map.of(),String.class));
        assertTrue(candidates.findEligibleCandidates(NOW).isEmpty());
    }
}
