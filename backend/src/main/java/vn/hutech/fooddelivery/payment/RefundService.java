package vn.hutech.fooddelivery.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * Hoan tien cho don da thanh toan online (VNPay, MoMo) bi huy (tuan 7), 2 buoc:
 *   1. requestRefundIfPaid: don bi huy ma da tra tien -> ghi 1 yeu cau hoan tien PENDING
 *      (trong cung transaction huy don);
 *   2. sendPendingRefunds: tac vu dinh ky (moi phut) gui cac yeu cau PENDING sang dung cong thanh toan
 *      (API refund cua VNPay hoac MoMo) va ghi ket qua. Rieng VietQR khong co API nay: yeu cau nam cho den khi
 *      admin tu chuyen tra roi bam "Da tra lai tien" (VietQrService.markReturned).
 * Tach 2 buoc de huy don khong phai cho goi mang, va loi mang thi phut sau tu gui lai.
 */
@Service
public class RefundService {

    private static final Logger log = LoggerFactory.getLogger(RefundService.class);
    /** Moi lan quet gui toi da 50 yeu cau, con lai de lan sau. */
    private static final int BATCH = 50;
    /** Bang ma refund VNPay: 00 = nhan yeu cau; 94 = yeu cau gui truoc do dang duoc xu ly (lan truoc da gui duoc). */
    private static final Set<String> VNPAY_ACCEPTED = Set.of("00", "94");
    /** VNPay tu choi han: 91 = khong thay giao dich; 95 = giao dich khong thanh cong ben VNPay. */
    private static final Set<String> VNPAY_REJECTED = Set.of("91", "95");
    /** MoMo: 0 = hoan thanh cong (gui lai cung requestId thi MoMo tra lai dung ket qua cu). */
    private static final Set<String> MOMO_ACCEPTED = Set.of("0");
    /** MoMo tu choi han: 1081 = giao dich goc co the da hoan / vuot so tien duoc hoan; 1088 = khong duoc hoan. */
    private static final Set<String> MOMO_REJECTED = Set.of("1081", "1088");

    private final VnPayProperties vnPayProps;
    private final MomoProperties momoProps;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final VnPayClient vnPayClient;
    private final MomoClient momoClient;
    private final PaymentResultService paymentResultService;

    public RefundService(VnPayProperties vnPayProps, MomoProperties momoProps, PaymentRepository paymentRepository,
                         RefundRepository refundRepository, VnPayClient vnPayClient, MomoClient momoClient,
                         PaymentResultService paymentResultService) {
        this.vnPayProps = vnPayProps;
        this.momoProps = momoProps;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.vnPayClient = vnPayClient;
        this.momoClient = momoClient;
        this.paymentResultService = paymentResultService;
    }

    /**
     * Don bi huy: neu khach da tra tien online thi ghi 1 yeu cau hoan TOAN BO so tien da tra.
     * Goi ben trong transaction huy don (OrderManagementService): huy loi thi yeu cau nay cung rollback.
     * COD hoac chua tra tien thi khong co gi de hoan.
     */
    @Transactional
    public void requestRefundIfPaid(long orderId, String reason) {
        paymentRepository.findSuccessByOrderId(orderId).ifPresent(payment -> {
            if (!refundRepository.existsForPayment(payment.id())) {
                refundRepository.insertPending(payment.id(), payment.amount(), reason);
            }
        });
    }

    /**
     * Gui cac yeu cau hoan tien dang cho sang dung cong thanh toan. VnPayCleanupScheduler goi moi phut.
     *
     * @return so yeu cau da co ket qua (cong thanh toan nhan hoac tu choi)
     */
    public int sendPendingRefunds() {
        int finished = 0;
        for (RefundRow refund : refundRepository.findPending(BATCH)) {
            try {
                if (send(refund)) {
                    finished++;
                }
            } catch (RuntimeException ex) {
                // 1 yeu cau loi khong chan cac yeu cau con lai; lan quet sau gui lai
                log.error("Khong xu ly duoc yeu cau hoan tien #{}", refund.id(), ex);
            }
        }
        return finished;
    }

    /** @return true neu da ghi ket qua, false neu de nguyen PENDING cho lan sau */
    private boolean send(RefundRow refund) {
        String code;
        Set<String> accepted;
        Set<String> rejected;
        if ("MOMO".equals(refund.method())) {
            if (!momoProps.isConfigured()) {
                return false; // chua co khoa MoMo: de nguyen PENDING, co khoa roi gui sau
            }
            code = String.valueOf(momoClient.refund(refund).resultCode());
            accepted = MOMO_ACCEPTED;
            rejected = MOMO_REJECTED;
        } else {
            if (!vnPayProps.isConfigured()) {
                return false;
            }
            code = String.valueOf(vnPayClient.refund(refund).responseCode());
            accepted = VNPAY_ACCEPTED;
            rejected = VNPAY_REJECTED;
        }
        if (accepted.contains(code)) {
            paymentResultService.finishRefund(refund, true);
            return true;
        }
        if (rejected.contains(code)) {
            log.warn("{} tu choi hoan tien #{} cho giao dich {} (ma {}), can admin xu ly", refund.method(),
                    refund.id(), refund.transactionRef(), code);
            paymentResultService.finishRefund(refund, false);
            return true;
        }
        // Loi mang, phan hoi sai chu ky, ma khac: chua ro cong thanh toan da nhan chua -> gui lai lan sau.
        // Neu thuc ra da nhan: VNPay lan sau tra 94, MoMo tra lai ket qua cu (cung requestId) -> ghi hoan tat.
        return false;
    }
}
