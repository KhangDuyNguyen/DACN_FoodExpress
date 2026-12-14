package vn.hutech.fooddelivery.assignment;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Standard startup enables recovery; isolated tests/QA can explicitly disable it. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "app.assignment.scheduling", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableScheduling
public class AssignmentSchedulingConfiguration {
    @Bean
    AssignmentScheduler assignmentScheduler(AssignmentRecoveryService recovery) {
        return new AssignmentScheduler(recovery);
    }
}
