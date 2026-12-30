package vn.hutech.fooddelivery.payment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.hutech.fooddelivery.common.PageResponse;
import vn.hutech.fooddelivery.payment.dto.VietQrTransferResponse;
import vn.hutech.fooddelivery.security.AuthUser;

/** Tien chuyen khoan VietQR admin phai tra lai khach. /api/admin/** chi ADMIN goi duoc (SecurityConfig). */
@RestController
@RequestMapping("/api/admin/vietqr/transfers")
@Tag(name = "Admin - Chuyển khoản VietQR", description = "Các khoản tiền cần chuyển trả lại khách")
public class AdminVietQrController {

    private final VietQrService vietQrService;

    public AdminVietQrController(VietQrService vietQrService) {
        this.vietQrService = vietQrService;
    }

    @GetMapping
    @Operation(summary = "Tiền không khớp đơn và đơn đã trả tiền rồi bị hủy, cũ nhất trước")
    public PageResponse<VietQrTransferResponse> list(@RequestParam(defaultValue = "0") @Min(0) int page,
                                                     @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return vietQrService.listToReturn(page, size);
    }

    @PostMapping("/{id}/returned")
    @Operation(summary = "Ghi đã tự chuyển trả khách khoản này; đã xử lý rồi thì 409")
    public ResponseEntity<Void> markReturned(@AuthenticationPrincipal AuthUser admin, @PathVariable long id) {
        vietQrService.markReturned(id, admin.id());
        return ResponseEntity.noContent().build();
    }
}
