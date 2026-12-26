package vn.hutech.fooddelivery.eta;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.hutech.fooddelivery.security.AuthUser;

/** Thoi gian giao du kien cua don (SecurityConfig: /api/orders/** chi CUSTOMER). */
@RestController
@RequestMapping("/api/orders")
@Tag(name = "Orders", description = "Đặt hàng và đơn của khách (chỉ CUSTOMER)")
public class OrderEtaController {

    private final EtaService etaService;

    public OrderEtaController(EtaService etaService) {
        this.etaService = etaService;
    }

    @GetMapping("/{id}/eta")
    @Operation(summary = "Thời gian giao dự kiến của đơn (AI dự đoán lúc đơn vào bếp); đơn của người khác: 403")
    public ResponseEntity<OrderEtaResponse> eta(@AuthenticationPrincipal AuthUser user, @PathVariable long id) {
        return ResponseEntity.ok(etaService.getForCustomer(user.id(), id));
    }
}
