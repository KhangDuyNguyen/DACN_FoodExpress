package vn.hutech.fooddelivery.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import vn.hutech.fooddelivery.common.BadRequestException;
import vn.hutech.fooddelivery.common.UnauthorizedException;
import vn.hutech.fooddelivery.payment.dto.SePayTransfer;
import vn.hutech.fooddelivery.payment.dto.VietQrPaymentResponse;
import vn.hutech.fooddelivery.security.AuthUser;

import java.io.IOException;
import java.util.Map;

/**
 * VietQR (tuan 11): thong tin quet ma cho khach va webhook cho SePay. SecurityConfig da de cong khai
 * /api/payments/{@literal *}/ipn vi SePay goi khong kem token; thay vao do webhook phai dung chu ky (SePaySigner).
 */
@RestController
@Tag(name = "Payments VietQR", description = "Chuyển khoản VietQR, SePay báo tiền vào")
public class VietQrController {

    private static final Logger log = LoggerFactory.getLogger(VietQrController.class);

    private final VietQrService vietQrService;
    private final VietQrProperties props;
    private final ObjectMapper objectMapper;

    public VietQrController(VietQrService vietQrService, VietQrProperties props, ObjectMapper objectMapper) {
        this.vietQrService = vietQrService;
        this.props = props;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/api/orders/{id}/vietqr")
    @Operation(summary = "Mã QR và tình trạng thanh toán của 1 đơn VietQR (chỉ chủ đơn)")
    public VietQrPaymentResponse paymentInfo(@AuthenticationPrincipal AuthUser user, @PathVariable long id) {
        return vietQrService.paymentInfo(user.id(), id);
    }

    /**
     * Nhan than yeu cau dang byte vi chu ky tinh tren dung cac byte SePay gui. Kiem tra chu ky o day, truoc khi mo
     * transaction, de yeu cau gia khong chiem ket noi database. SePay can 200 kem {"success": true}, khac di thi gui lai.
     */
    @PostMapping("/api/payments/vietqr/ipn")
    @Operation(summary = "SePay gọi báo có tiền vào (webhook, xác thực bằng chữ ký HMAC-SHA256)")
    public Map<String, Boolean> ipn(@RequestBody byte[] body,
                                    @RequestHeader(name = "X-SePay-Timestamp", required = false) String timestamp,
                                    @RequestHeader(name = "X-SePay-Signature", required = false) String signature) {
        if (!SePaySigner.isValid(body, timestamp, signature, props.webhookSecret())) {
            log.warn("Webhook VietQR sai chu ky hoac chua cau hinh SEPAY_WEBHOOK_SECRET, tu choi");
            throw new UnauthorizedException("Sai chữ ký webhook");
        }
        SePayTransfer transfer;
        try {
            transfer = objectMapper.readValue(body, SePayTransfer.class);
        } catch (IOException ex) {
            throw new BadRequestException("Webhook không đúng định dạng");
        }
        vietQrService.receiveTransfer(transfer);
        return Map.of("success", true);
    }
}
