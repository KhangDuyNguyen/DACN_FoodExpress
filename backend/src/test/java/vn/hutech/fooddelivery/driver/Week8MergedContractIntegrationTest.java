package vn.hutech.fooddelivery.driver;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validator;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import vn.hutech.fooddelivery.user.dto.ChangePasswordRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Regression for the merged contract; database and credentials are synthetic Testcontainers fixtures. */
@SpringBootTest(properties = {"spring.config.import=", "app.jwt.secret=integration_fixture_only_secret_32_characters",
        "app.admin.phone=", "app.admin.password=", "app.fcm.project-id=", "app.assignment.scheduling.enabled=false"})
@Testcontainers
class Week8MergedContractIntegrationTest {
    @Container @ServiceConnection static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");
    @Autowired Flyway flyway;
    @Autowired JdbcTemplate jdbc;
    @Autowired Validator validator;
    @Autowired ObjectMapper mapper;

    @Test void freshQaSchemaValidatesBothHistoriesAndForecastMetadata() {
        flyway.validate();
        assertThat(flyway.info().pending()).isEmpty();
        // Moi migration trong db/migration deu da chay. Khong dem cung "12": nhanh nao them migration moi se lam test sai.
        assertThat(flyway.info().applied()).hasSameSizeAs(flyway.info().all());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE version = '20261202.01' AND success = 1", Integer.class)).isEqualTo(1);
        var columns = jdbc.queryForList("SELECT column_name FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'demand_forecasts'", String.class);
        assertThat(columns).containsAll(List.of("forecast_method", "data_source", "history_days", "reason", "updated_at"));
    }

    @Test void passwordByteBoundarySurvivesAccountApiMerge() {
        assertThat(validator.validate(new ChangePasswordRequest("fixture-current", "á".repeat(36)))).isEmpty();
        assertThat(validator.validate(new ChangePasswordRequest("fixture-current", "á".repeat(37)))).isNotEmpty();
    }

    @Test void validationHelperDoesNotExpandThePasswordJsonContract() {
        var tree = mapper.valueToTree(new ChangePasswordRequest("fixture-current", "fixture-next"));
        assertThat(tree.has("currentPassword")).isTrue();
        assertThat(tree.has("newPassword")).isTrue();
        assertThat(tree.has("newPasswordBytesValid")).isFalse();
    }
}
