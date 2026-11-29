package vn.hutech.fooddelivery.payment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.hutech.fooddelivery.payment.dto.MomoReturnResponse;

import java.util.Map;

/**
 * 2 API MoMo (tuan 7). SecurityConfig da de cong khai /api/payments/{@literal *}/ipn va /return vi MoMo va trang
 * quay ve goi khong kem token; thay vao do moi yeu cau phai dung chu ky HMAC-SHA256 (MomoSigner).
 */
@RestController
@RequestMapping("/api/payments/momo")
@Tag(name = "Payments MoMo", description = "Thanh toán MoMo sandbox (công khai, xác thực bằng chữ ký của MoMo)")
public class MomoController {

    private final MomoService momoService;

    public MomoController(MomoService momoService) {
        this.momoService = momoService;
    }

    @PostMapping("/ipn")
    @Operation(summary = "MoMo gọi báo kết quả thanh toán (IPN, JSON); trả 204 theo tài liệu MoMo")
    public ResponseEntity<Void> ipn(@RequestBody Map<String, Object> body) {
        momoService.handleIpn(body);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/return")
    @Operation(summary = "Trang web gọi khi khách quay về từ MoMo: kiểm tra chữ ký, hỏi lại MoMo nếu đơn còn chờ")
    public MomoReturnResponse momoReturn(@RequestParam Map<String, String> params) {
        return momoService.handleReturn(params);
    }
}
