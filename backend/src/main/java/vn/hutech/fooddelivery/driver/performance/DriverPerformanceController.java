package vn.hutech.fooddelivery.driver.performance;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import vn.hutech.fooddelivery.security.AuthUser;
import vn.hutech.fooddelivery.common.NotFoundException;
import java.util.*;
@RestController
@RequestMapping("/api/driver/profile/performance")
public class DriverPerformanceController {
 private final DriverPerformanceService performance;
 public DriverPerformanceController(DriverPerformanceService performance){this.performance=performance;}
 @GetMapping public DriverPerformanceRepository.Performance get(@AuthenticationPrincipal AuthUser user){
  return performance.forUser(user.id());
 }
}
