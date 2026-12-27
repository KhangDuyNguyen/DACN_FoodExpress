package vn.hutech.fooddelivery.payment;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;
import vn.hutech.fooddelivery.common.ConflictException;
import vn.hutech.fooddelivery.common.ForbiddenException;
import vn.hutech.fooddelivery.common.NotFoundException;
import vn.hutech.fooddelivery.common.PageResponse;
import vn.hutech.fooddelivery.order.OrderRepository;
import vn.hutech.fooddelivery.order.OrderRow;
import vn.hutech.fooddelivery.payment.VietQrTransferRepository.LockedTransfer;
import vn.hutech.fooddelivery.payment.dto.SePayTransfer;
import vn.hutech.fooddelivery.payment.dto.VietQrPaymentResponse;
import vn.hutech.fooddelivery.payment.dto.VietQrTransferResponse;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chuyen khoan bang ma VietQR, SePay bao tien vao (tuan 11). Khac VNPay, MoMo: khong co trang thanh toan, khong co API
 * hoi lai hay hoan tien; don chi duoc xac nhan bang webhook, tien tra lai do admin tu chuyen.
 *   1. createPayment: don VietQR vua tao -> ghi giao dich PENDING;
 *   2. paymentInfo: ma QR va tinh trang don cho trang cua khach;
 *   3. receiveTransfer: SePay bao tien vao -> khop thi xac nhan don, khong khop thi de admin tra lai;
 *   4. expireUnpaidOrders: qua han ma chua co tien thi huy don;
 *   5. listToReturn, markReturned: admin xem va ghi da tra lai tien.
 * Thiet ke: docs/vietqr-sepay.md.
 */
@Service
public class VietQrService {

    static final String METHOD = "VIETQR";

    private static final Logger log = LoggerFactory.getLogger(VietQrService.class);
    private static final Duration TIME_TO_PAY = Duration.ofMinutes(15);
    /** Huy muon hon 1 phut so voi gio hien cho khach, phong khi webhook toi cham. */
    private static final Duration EXPIRE_AFTER = TIME_TO_PAY.plusMinutes(1);
    /** Moi lan quet huy toi da 50 don, con lai de lan sau. */
    private static final int CLEANUP_BATCH = 50;
    /** Giong cach sinh ma don o OrderService: "FD" + yyMMdd + 6 so. */
    private static final Pattern ORDER_CODE = Pattern.compile("FD\\d{12}");
    private static final String QR_IMAGE =
            "https://vietqr.app/img?acc={account}&bank={bank}&amount={amount}&des={content}&template=compact";

    private final VietQrProperties props;
    private final PaymentRepository paymentRepository;
    private final PaymentResultService paymentResultService;
    private final VietQrTransferRepository transferRepository;
    private final RefundRepository refundRepository;
    private final OrderRepository orderRepository;
    private final ObjectMapper objectMapper;

    public VietQrService(VietQrProperties props, PaymentRepository paymentRepository,
                         PaymentResultService paymentResultService, VietQrTransferRepository transferRepository,
                         RefundRepository refundRepository, OrderRepository orderRepository, ObjectMapper objectMapper) {
        this.props = props;
        this.paymentRepository = paymentRepository;
        this.paymentResultService = paymentResultService;
        this.transferRepository = transferRepository;
        this.refundRepository = refundRepository;
        this.orderRepository = orderRepository;
        this.objectMapper = objectMapper;
    }

    // ----- 1. Tao giao dich -----

    /** Goi ben trong transaction dat hang cua OrderService: chua cau hinh thi nem loi, ca don rollback, gio con nguyen. */
    @Transactional
    public void createPayment(long orderId, String orderCode, BigDecimal amount) {
        if (!props.isConfigured()) {
            throw new ConflictException("Hệ thống chưa cấu hình VietQR, vui lòng chọn cách thanh toán khác");
        }
        paymentRepository.insertPending(orderId, METHOD, amount, orderCode, now());
    }

    // ----- 2. Trang quet ma cua khach -----

    public VietQrPaymentResponse paymentInfo(long customerId, long orderId) {
        OrderRow order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng"));
        if (order.customerId() != customerId) {
            throw new ForbiddenException("Bạn không có quyền xem đơn hàng này");
        }
        PaymentRow payment = paymentRepository.findByTransactionRef(METHOD, order.code())
                .orElseThrow(() -> new NotFoundException("Đơn này không thanh toán bằng VietQR"));
        String qrUrl = UriComponentsBuilder.fromUriString(QR_IMAGE).encode()
                .buildAndExpand(props.accountNumber(), props.bank(), payment.amount().toPlainString(), order.code())
                .toUriString();
        Duration left = Duration.between(now(), payment.createdAt().plus(TIME_TO_PAY));
        return new VietQrPaymentResponse(orderId, order.code(), order.status(), order.cancelReason(), payment.amount(),
                props.bank(), props.accountNumber(), props.accountName(), order.code(), qrUrl,
                Math.max(0, left.toSeconds()), transferRepository.sumHeld(payment.id()));
    }

    // ----- 3. SePay bao tien vao -----

    /**
     * Goi sau khi da kiem tra chu ky (VietQrController). Tat ca trong MOT transaction: loi giua chung thi khong ghi gi,
     * SePay nhan ma loi va tu gui lai.
     */
    @Transactional
    public void receiveTransfer(SePayTransfer transfer) {
        if (!isIncomingToOurAccount(transfer)) {
            log.info("Bo qua giao dich SePay {}: khong phai tien vao tai khoan nhan tien don hang", transfer.id());
            return;
        }
        // Khoa dong giao dich truoc khi xem trang thai: 2 webhook, hoac webhook va tac vu huy don qua han,
        // phai lam lan luot chu khong cung thay "dang cho"
        PaymentRow payment = paymentRepository.findByTransactionRef(METHOD, orderCodeIn(transfer.content()))
                .flatMap(found -> paymentRepository.lockById(found.id()))
                .orElse(null);
        String problem = problemWith(transfer, payment);
        try {
            transferRepository.insert(transfer, payment == null ? null : payment.id(), problem);
        } catch (DuplicateKeyException ex) {
            return; // SePay gui lai giao dich da xu ly
        }
        if (problem == null) {
            paymentResultService.apply(payment, true, null, toJson(transfer));
        } else {
            log.warn("Giao dich SePay {} can admin tra lai tien: {}", transfer.id(), problem);
        }
    }

    private boolean isIncomingToOurAccount(SePayTransfer transfer) {
        return props.isConfigured() && transfer.id() > 0 && "in".equals(transfer.transferType())
                && (props.accountNumber().equals(transfer.accountNumber())
                    || props.accountNumber().equals(transfer.subAccount()));
    }

    /** Vi sao khoan tien nay khong xac nhan duoc don; null = khop het. */
    private static String problemWith(SePayTransfer transfer, PaymentRow payment) {
        if (payment == null) {
            return "Không thấy mã đơn VietQR trong nội dung chuyển khoản";
        }
        return switch (payment.status()) {
            case "PENDING" -> transfer.transferAmount().compareTo(payment.amount()) == 0 ? null
                    : "Sai số tiền: đơn cần " + vnd(payment.amount()) + ", nhận được " + vnd(transfer.transferAmount());
            case "FAILED" -> "Tiền vào sau khi đơn đã hủy vì quá hạn thanh toán";
            default -> "Đơn đã được trả tiền trước đó, khách chuyển thêm lần nữa";
        };
    }

    /** Ma don nam trong noi dung chuyen khoan, viet hoa; khong co thi null. */
    static String orderCodeIn(String content) {
        Matcher matcher = ORDER_CODE.matcher(content == null ? "" : content.toUpperCase(Locale.ROOT));
        return matcher.find() ? matcher.group() : null;
    }

    // ----- 4. Don qua han -----

    /**
     * Huy cac don VietQR qua 16 phut chua co tien. Khong co API nao de hoi lai SePay, tien vao muon thi admin tra lai.
     *
     * @return so don da huy
     */
    public int expireUnpaidOrders() {
        int expired = 0;
        for (PaymentRow payment : paymentRepository.findPendingCreatedBefore(METHOD, now().minus(EXPIRE_AFTER),
                CLEANUP_BATCH)) {
            try {
                if (paymentResultService.apply(payment, false, null, null)) {
                    expired++;
                }
            } catch (RuntimeException ex) {
                // 1 don loi khong chan cac don con lai; lan quet sau lam lai
                log.error("Khong huy duoc don VietQR qua han {}", payment.transactionRef(), ex);
            }
        }
        return expired;
    }

    // ----- 5. Admin tra lai tien -----

    @Transactional(readOnly = true)
    public PageResponse<VietQrTransferResponse> listToReturn(int page, int size) {
        return PageResponse.of(transferRepository.findToReturn(size, (long) page * size), page, size,
                transferRepository.countToReturn());
    }

    /** Admin da tu chuyen tra khach. Khoan cua don da huy thi dong luon yeu cau hoan tien cua don do. */
    @Transactional
    public void markReturned(long transferId, long adminId) {
        LockedTransfer transfer = transferRepository.lockForUpdate(transferId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy khoản chuyển khoản này"));
        if ("MATCHED".equals(transfer.status()) && refundRepository.completePending(transfer.paymentId()) > 0) {
            paymentRepository.markRefunded(transfer.paymentId());
        } else if (!"REVIEW".equals(transfer.status())) {
            throw new ConflictException("Khoản này đã được xử lý hoặc không cần trả lại");
        }
        transferRepository.markReturned(transferId, adminId);
        log.info("Admin {} ghi da tra lai khoan VietQR {}", adminId, transferId);
    }

    /** payments.created_at luu gio Viet Nam, nen moi phep so sanh cung tinh theo gio Viet Nam. */
    private static LocalDateTime now() {
        return LocalDateTime.now(VnPayService.VIETNAM).withNano(0);
    }

    /** 60000 -> "60.000đ" */
    private static String vnd(BigDecimal amount) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")).format(amount) + "đ";
    }

    private String toJson(SePayTransfer transfer) {
        try {
            return objectMapper.writeValueAsString(transfer);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Khong doi duoc giao dich SePay sang JSON", ex);
        }
    }
}
