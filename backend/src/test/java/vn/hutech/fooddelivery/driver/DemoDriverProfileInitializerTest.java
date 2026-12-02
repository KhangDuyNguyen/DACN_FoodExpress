package vn.hutech.fooddelivery.driver;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DemoDriverProfileInitializerTest {

    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(DemoDriverProfileInitializer.class)
            .withBean(NamedParameterJdbcTemplate.class, () -> mock(NamedParameterJdbcTemplate.class));

    @Test
    void notRegisteredUnlessExplicitlyEnabled() {
        context.run(app -> assertFalse(app.containsBean("demoDriverProfileInitializer")));
        context.withPropertyValues("app.demo.driver-profile=false")
                .run(app -> assertFalse(app.containsBean("demoDriverProfileInitializer")));
        context.withPropertyValues("app.demo.driver-profile=true")
                .run(app -> assertTrue(app.containsBean("demoDriverProfileInitializer")));
    }

    @Test
    void insertsApprovedProfileOnlyForTheDemoDriverWithoutProfile() {
        var jdbc = mock(NamedParameterJdbcTemplate.class);
        new DemoDriverProfileInitializer(jdbc).run(new DefaultApplicationArguments());

        verify(jdbc).update(contains("NOT EXISTS (SELECT 1 FROM drivers d WHERE d.user_id = u.id)"),
                eq(Map.of("phone", DemoDriverProfileInitializer.DEMO_DRIVER_PHONE)));
        verify(jdbc).update(contains("'APPROVED'"), anyMap());
    }

    @Test
    void concurrentStartupThatAlreadyCreatedTheProfileDoesNotFailStartup() {
        var jdbc = mock(NamedParameterJdbcTemplate.class);
        when(jdbc.update(anyString(), anyMap())).thenThrow(new DuplicateKeyException("uq_drivers_user"));
        assertDoesNotThrow(() -> new DemoDriverProfileInitializer(jdbc).run(new DefaultApplicationArguments()));
    }
}
