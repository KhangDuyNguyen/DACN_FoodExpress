package vn.hutech.fooddelivery.payment;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.hutech.fooddelivery.common.BadRequestException;
import vn.hutech.fooddelivery.common.ConflictException;
import vn.hutech.fooddelivery.common.NotFoundException;
import vn.hutech.fooddelivery.payment.dto.MomoReturnResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Thanh toan vi MoMo sandbox (API v2, tuan 7) theo tai lieu developers.momo.vn, cung cach lam voi VNPay:
 *   1. createPayment: don MoMo vua tao -> ghi giao dich PENDING, goi MoMo tao giao dich, tra payUrl;
 *   2. handleIpn: MoMo bao ket qua (POST JSON) -> kiem tra chu ky, ma doi tac, giao dich, so tien roi cap nhat;
 *   3. handleReturn: khach quay ve -> kiem tra chu ky; giao dich con cho thi tu hoi MoMo (query);
 *   4. settleExpiredPayments: moi phut hoi MoMo cac giao dich cho qua lau.
 * Khong log khoa bi mat va chu ky.
 */
@Service
public class MomoService {

    static final String METHOD = "MOMO";

    private static final Logger log = LoggerFactory.getLogger(MomoService.class);
    /** Cho qua 15 phut (them 1 phut cho chac) ma chua co ket qua thi tu hoi MoMo, giong VNPay. */
    private static final int CHECK_AFTER_MINUTES = 16;
    /** Moi lan quet hoi toi da 50 giao dich, con lai de lan sau. */
    private static final int CLEANUP_BATCH = 50;
    /** Bang ma MoMo: 0 = thanh cong; 9000 = da xac nhan (thanh toan 1 buoc thi coi nhu thanh cong). */
    private static final Set<Integer> PAID = Set.of(0, 9000);
    /**
     * Ma co "Final Status = Yes" trong bang ma MoMo ma khong phai thanh cong, tuc chac chan khong tra tien:
     * 1001 khong du tien, 1002 bi tu choi, 1003 bi huy, 1004 vuot han muc, 1005 het han, 1006 khach tu choi,
     * 1007 tai khoan khong hoat dong, 1017 doi tac huy, 1026 han che khuyen mai, 4001/4002/4100 tai khoan bi han che.
     */
    private static final Set<Integer> NOT_PAID = Set.of(1001, 1002, 1003, 1004, 1005, 1006, 1007, 1017, 1026,
            4001, 4002, 4100);

    private final MomoProperties props;
    private final PaymentRepository paymentRepository;
    private final PaymentResultService paymentResultService;
    private final MomoClient momoClient;
    private final ObjectMapper objectMapper;

    public MomoService(MomoProperties props, PaymentRepository paymentRepository,
                       PaymentResultService paymentResultService, MomoClient momoClient, ObjectMapper objectMapper) {
        this.props = props;
        this.paymentRepository = paymentRepository;
        this.paymentResultService = paymentResultService;
        this.momoClient = momoClient;
        this.objectMapper = objectMapper;
    }

    // ----- 1. Tao giao dich -----

    /**
     * Goi ben trong transaction dat hang cua OrderService: MoMo tu choi (hoac chua cau hinh) thi nem loi,
     * ca don rollback, gio con nguyen de khach chon cach thanh toan khac.
     *
     * @param txnRef ma don, gui MoMo lam orderId (da duy nhat)
     * @return payUrl de chuyen khach sang trang thanh toan MoMo
     */
    @Transactional
    public String createPayment(long orderId, String txnRef, BigDecimal amount) {
        if (!props.isConfigured()) {
            throw new ConflictException("Hệ thống chưa cấu hình MoMo, vui lòng chọn cách thanh toán khác");
        }
        paymentRepository.insertPending(orderId, METHOD, amount, txnRef,
                LocalDateTime.now(VnPayService.VIETNAM).withNano(0));
        MomoClient.CreateResult result = momoClient.create(txnRef, amount);
        if (!Integer.valueOf(0).equals(result.resultCode()) || result.payUrl() == null) {
            log.warn("MoMo khong tao duoc giao dich cho don {}: ma {}", txnRef, result.resultCode());
            String reason = result.message() == null ? "lỗi không rõ" : result.message();
            throw new ConflictException("Không tạo được thanh toán MoMo: " + reason);
        }
        return result.payUrl();
    }

    // ----- 2. IPN -----

    /**
     * Tai lieu MoMo: phai kiem tra chu ky, va nen doi chieu ma doi tac, ma don, so tien voi database.
     * Du lieu sai thi chi ghi log (controller van tra 204 nhu tai lieu yeu cau).
     */
    public void handleIpn(Map<String, Object> body) {
        if (!MomoSigner.isValidResult(body, props.accessKey(), props.secretKey())) {
            log.warn("IPN MoMo sai chu ky, bo qua (don {})", body.get("orderId"));
            return;
        }
        if (!String.valueOf(props.partnerCode()).equals(String.valueOf(body.get("partnerCode")))) {
            log.warn("IPN MoMo sai ma doi tac, bo qua (don {})", body.get("orderId"));
            return;
        }
        Optional<PaymentRow> found = paymentRepository.findByTransactionRef(METHOD,
                String.valueOf(body.get("orderId")));
        if (found.isEmpty()) {
            log.warn("IPN MoMo cho don khong co: {}", body.get("orderId"));
            return;
        }
        PaymentRow payment = found.get();
        if (!sameAmount(payment, body.get("amount"))) {
            log.warn("IPN MoMo don {} sai so tien, bo qua", payment.transactionRef());
            return;
        }
        if (!"PENDING".equals(payment.status())) {
            return; // da xu ly roi (MoMo goi lai)
        }
        applyResult(payment, number(body.get("resultCode")), body);
    }

    // ----- 3. Trang quay ve -----

    /**
     * Trinh duyet cua khach quay ve tu MoMo kem ket qua (co chu ky giong IPN).
     * Chay o localhost thi MoMo khong goi IPN toi duoc, nen giao dich con cho thi hoi MoMo (query) roi cap nhat
     * theo cau tra loi cua MoMo, khong tin tham so tren URL.
     */
    public MomoReturnResponse handleReturn(Map<String, String> params) {
        if (!MomoSigner.isValidResult(params, props.accessKey(), props.secretKey())) {
            throw new BadRequestException("Sai chữ ký MoMo, không xác nhận được kết quả thanh toán");
        }
        PaymentRow payment = paymentRepository.findByTransactionRef(METHOD, params.get("orderId"))
                .orElseThrow(() -> new NotFoundException("Không tìm thấy giao dịch thanh toán"));
        if ("PENDING".equals(payment.status())) {
            confirmWithMomo(payment);
            payment = paymentRepository.findById(payment.id()).orElseThrow();
        }
        return toReturnResponse(payment, params.get("message"));
    }

    // ----- 4. Giao dich cho qua lau -----

    /**
     * Hoi MoMo cac giao dich MoMo cho qua 16 phut (khach bo ngang, IPN khong toi). Chi huy don khi MoMo tra ma
     * that bai cuoi cung (vd 1005 het han); MoMo bao van dang cho (1000) hoac khong hoi duoc thi de lan sau.
     *
     * @return so giao dich da cap nhat
     */
    public int settleExpiredPayments() {
        if (!props.isConfigured()) {
            return 0;
        }
        LocalDateTime createdBefore = LocalDateTime.now(VnPayService.VIETNAM).minusMinutes(CHECK_AFTER_MINUTES);
        int settled = 0;
        for (PaymentRow payment : paymentRepository.findPendingCreatedBefore(METHOD, createdBefore, CLEANUP_BATCH)) {
            try {
                if (confirmWithMomo(payment)) {
                    settled++;
                }
            } catch (RuntimeException ex) {
                log.error("Khong xu ly duoc giao dich MoMo {}", payment.transactionRef(), ex);
            }
        }
        return settled;
    }

    /** Hoi MoMo trang thai giao dich roi cap nhat. @return true neu da ghi ket qua */
    private boolean confirmWithMomo(PaymentRow payment) {
        MomoClient.QueryResult result = momoClient.query(payment.transactionRef());
        if (isPaid(result.resultCode()) && !sameAmount(payment, result.amount())) {
            log.warn("MoMo bao don {} da tra nhung so tien khong khop, chua cap nhat", payment.transactionRef());
            return false;
        }
        return applyResult(payment, result.resultCode(), result.raw());
    }

    /** Da tra -> xac nhan don; chac chan khong tra -> huy don; con lai (dang cho, loi, chua ro) -> de nguyen. */
    private boolean applyResult(PaymentRow payment, Integer resultCode, Map<String, ?> data) {
        if (isPaid(resultCode)) {
            return paymentResultService.apply(payment, true, String.valueOf(resultCode), toJson(data));
        }
        if (resultCode != null && NOT_PAID.contains(resultCode)) {
            return paymentResultService.apply(payment, false, String.valueOf(resultCode), toJson(data));
        }
        return false;
    }

    private static boolean isPaid(Integer resultCode) {
        return resultCode != null && PAID.contains(resultCode);
    }

    private static MomoReturnResponse toReturnResponse(PaymentRow payment, String momoMessage) {
        String message = switch (payment.status()) {
            case "SUCCESS" -> "Thanh toán thành công";
            case "FAILED" -> "Thanh toán không thành công: " + (momoMessage == null ? "lỗi không rõ" : momoMessage);
            case "REFUNDED" -> "Đơn đã hủy, tiền đã được hoàn lại";
            default -> "Đang chờ MoMo xác nhận thanh toán";
        };
        return new MomoReturnResponse(payment.orderId(), payment.transactionRef(), payment.status(),
                "SUCCESS".equals(payment.status()), message);
    }

    /** MoMo gui so tien bang dong (khong nhan 100 nhu VNPay): IPN la so, trang quay ve la chuoi. */
    private static boolean sameAmount(PaymentRow payment, Object amount) {
        String text = amount == null ? "" : String.valueOf(amount);
        if (!text.matches("\\d+")) {
            return false;
        }
        return new BigDecimal(text).compareTo(payment.amount()) == 0;
    }

    /** resultCode trong IPN la so, tren URL quay ve la chuoi. */
    private static Integer number(Object value) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        if (value instanceof String s && s.matches("-?\\d+")) {
            return Integer.valueOf(s);
        }
        return null;
    }

    /** Du lieu MoMo gui (bo chu ky) doi thanh JSON de luu vao payments.gateway_payload. */
    private String toJson(Map<String, ?> data) {
        Map<String, Object> copy = new TreeMap<>(data);
        copy.remove("signature");
        try {
            return objectMapper.writeValueAsString(copy);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Khong doi duoc du lieu MoMo sang JSON", ex);
        }
    }
}
