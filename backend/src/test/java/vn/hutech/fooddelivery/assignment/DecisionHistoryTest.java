package vn.hutech.fooddelivery.assignment;

import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

class DecisionHistoryTest {
    private final LocalDateTime now=LocalDateTime.now();
    DriverMonitorController.Driver row(boolean online,boolean active,boolean offer,long age,String account) {
        var d=new DriverCandidate(1,"APPROVED",online,10d,106d,now.minusSeconds(age),active,offer);
        return DriverMonitorController.project(new DriverMonitorRepository.Row(d,account,null,null),now);
    }
    @org.springframework.context.annotation.Configuration
    @org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
    static class Config {
        @org.springframework.context.annotation.Bean
        DriverMonitorController controller() {
            return new DriverMonitorController(org.mockito.Mockito.mock(DriverMonitorRepository.class),
                    org.mockito.Mockito.mock(AssignmentService.class));
        }
    }

    @Test void methodGuardRejectsOtherRolesAndAllowsAdmin() {
        var security=org.springframework.security.core.context.SecurityContextHolder.getContext();
        try(var context = new org.springframework.context.annotation.AnnotationConfigApplicationContext(Config.class)) {
            var controller=context.getBean(DriverMonitorController.class);
            assertThrows(org.springframework.security.core.AuthenticationException.class,controller::read);
            for(String role:java.util.List.of("CUSTOMER","MERCHANT","DRIVER","ADMIN")) {
                security.setAuthentication(new org.springframework.security.authentication.TestingAuthenticationToken(
                        "demo",null,"ROLE_"+role));
                if(role.equals("ADMIN"))assertEquals(200,controller.read().getStatusCode().value());
                else assertThrows(org.springframework.security.access.AccessDeniedException.class,controller::read);
            }
        } finally { org.springframework.security.core.context.SecurityContextHolder.clearContext(); }
    }

    @Test void repeatedSchedulerChecksDoNotEvictOfferAndOutcomesAreBoundToWinner() {
        var history = new DecisionHistory();
        history.add(new DecisionHistory.Round(12,now,101L,7L,java.util.List.of()));
        for(int i=1;i<=110;i++)
            history.add(new DecisionHistory.Round(12,now.plusSeconds(i),null,null,java.util.List.of()));
        assertEquals(2,history.list().size());
        var source = org.mockito.Mockito.mock(DriverMonitorRepository.class);
        var service = org.mockito.Mockito.mock(AssignmentService.class);
        org.mockito.Mockito.when(service.recentDecisions()).thenReturn(history.list());
        var rows=java.util.List.of(
            new DriverMonitorRepository.Outcome(101,12,7,"EXPIRED",null,now.plusSeconds(30)),
            new DriverMonitorRepository.Outcome(101,12,8,"REJECTED",now,null),
            new DriverMonitorRepository.Outcome(101,13,7,"ACCEPTED",now,null));
        org.mockito.Mockito.when(source.outcomes(history.list())).thenReturn(rows);
        var view=new DriverMonitorController(source,service).read().getBody();
        assertEquals(java.util.List.of(rows.getFirst()),view.outcomes());
        assertEquals(7L,view.decisions().getLast().winner());
    }

    @Test void privacyAndFreshness() {
        assertNull(row(false,false,true,1,"ACTIVE"));
        assertEquals("BUSY",row(false,true,false,2,"ACTIVE").state());
        assertEquals("ACCOUNT",row(true,false,false,2,"LOCKED").state());
        assertEquals("OFFER",row(true,false,true,2,"ACTIVE").state());
        assertEquals("READY",row(true,false,false,60,"ACTIVE").state());
        var old = row(true,false,false,61,"ACTIVE");
        assertTrue(old.stale());
        assertEquals(10d, old.lat());
        assertNull(row(true,false,false,61,"LOCKED").lat());
        for (Double lat : new Double[]{null,91d,Double.NaN}) {
            var invalid = new DriverCandidate(1,"APPROVED",true,lat,106d,now,false,false);
            var source = new DriverMonitorRepository.Row(invalid,"ACTIVE",null,null);
            assertNull(DriverMonitorController.project(source,now).lat());
        }
        assertNull(row(true,false,false,-1,"ACTIVE").lng());
    }
}
