package vn.hutech.fooddelivery.driver;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Chay 1 lan khi backend khoi dong: tao ho so tai xe DA DUYET cho tai khoan demo 0933000001
 * (seed V20261026_01 chi tao dong users, khong tao dong drivers, nen app tai xe dang nhap duoc
 * nhung bat Online, gui vi tri, nhan don deu bi 404 "Khong tim thay ho so tai xe").
 *
 * Khong lam bang migration vi integration test dung chinh tai khoan demo nay va tu tao ho so rieng.
 * Bat mac dinh (app.demo.driver-profile, tat bang DEMO_DRIVER_PROFILE=false); test tat qua pom.xml.
 * Bo qua neu tai khoan khong ton tai, khong phai DRIVER, hoac da co ho so (vd da dang ky lai).
 */
@Component
@ConditionalOnProperty(prefix = "app.demo", name = "driver-profile", havingValue = "true")
public class DemoDriverProfileInitializer implements ApplicationRunner {

    static final String DEMO_DRIVER_PHONE = "0933000001";

    private static final Logger log = LoggerFactory.getLogger(DemoDriverProfileInitializer.class);

    private final NamedParameterJdbcTemplate jdbc;

    public DemoDriverProfileInitializer(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            int created = jdbc.update("""
                    INSERT INTO drivers (user_id, vehicle_type, license_plate, status, is_online)
                    SELECT u.id, 'MOTORBIKE', '59X1-999.99', 'APPROVED', 0
                    FROM users u
                    WHERE u.phone = :phone AND u.role = 'DRIVER'
                      AND NOT EXISTS (SELECT 1 FROM drivers d WHERE d.user_id = u.id)
                    """, Map.of("phone", DEMO_DRIVER_PHONE));
            if (created > 0) {
                log.info("Da tao ho so tai xe demo (da duyet) cho tai khoan {}", DEMO_DRIVER_PHONE);
            }
        } catch (DuplicateKeyException alreadyCreated) {
            // 2 backend khoi dong cung luc: ben kia da tao truoc, khong can lam gi
        }
    }
}
