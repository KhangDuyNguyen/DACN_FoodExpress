package vn.hutech.fooddelivery.driver;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import vn.hutech.fooddelivery.security.AuthUser;
@RestController
@RequestMapping("/api/driver/profile/edit-permission")
public class DriverProfileEditController {
 private final DriverService service;
 public DriverProfileEditController(DriverService service){this.service=service;}
 @GetMapping
 public java.util.Map<String,Boolean> get(@AuthenticationPrincipal AuthUser user){return service.getEditPermission(user.id());}
}
