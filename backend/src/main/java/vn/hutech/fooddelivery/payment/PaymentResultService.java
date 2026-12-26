package vn.hutech.fooddelivery.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.hutech.fooddelivery.order.OrderRepository;
import vn.hutech.fooddelivery.order.OrderRow;
import vn.hutech.fooddelivery.order.dto.OrderDetailResponse;
import vn.hutech.fooddelivery.order.event.OrderPlacedEvent;
import vn.hutech.fooddelivery.order.event.OrderStatusChangedEvent;

/**
 * Ghi ket qua thanh toan vao database trong MOT transaction: bang payments va trang thai don + lich su.
 * Dung chung cho VNPay, MoMo (tuan 7) va VietQR (tuan 11): IPN, lan hoi lai cong thanh toan khi khach quay ve; ghi ca ket qua hoan tien.
 *
 * Tach thanh class rieng vi VnPayService / MomoService goi ham nay sau khi goi HTTP sang cong thanh toan: goi 1 ham
 * @Transactional ngay trong cung class thi Spring KHONG mo transaction (khong di qua proxy), goi sang bean khac thi co.
 */
@Service
public class PaymentResultService {

    private static final Logger log = LoggerFactory.getLogger(PaymentResultService.class);

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final OrderRepository orderRepository;
    private final ApplicationEventPublisher events;

    public PaymentResultService(PaymentRepository paymentRepository, RefundRepository refundRepository,
                                OrderRepository orderRepository, ApplicationEventPublisher events) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.orderRepository = orderRepository;
        this.events = events;
    }

    /**
     * @param success true = cong thanh toan xac nhan da tru tien
     * @param code    ma ket qua cua cong (VNPay: vnp_ResponseCode, MoMo: resultCode), ghi vao ly do huy khi that bai;
     *                VietQR khong co ma: that bai chi vi qua han ma tien chua vao
     * @param payload du lieu cong thanh toan tra ve (JSON), luu de doi soat va de hoan tien sau nay
     * @return false neu giao dich da duoc xu ly truoc do (khong lam gi them)
     */
    @Transactional
    public boolean apply(PaymentRow payment, boolean success, String code, String payload) {
        // 1. Chi xu ly 1 lan: UPDATE ... WHERE status = 'PENDING' khop 0 dong nghia la da xu ly roi
        if (paymentRepository.updateResult(payment.id(), success ? "SUCCESS" : "FAILED", payload) == 0) {
            return false;
        }
        OrderRow order = orderRepository.findById(payment.orderId())
                .orElseThrow(() -> new IllegalStateException("Khong tim thay don " + payment.orderId()));
        if (success) {
            placePaidOrder(order, payment);
        } else {
            cancelUnpaidOrder(order, "VIETQR".equals(payment.method())
                    ? "Quá hạn thanh toán, chưa nhận được tiền chuyển khoản VietQR"
                    : "Thanh toán " + gatewayName(payment) + " không thành công (mã " + code + ")");
        }
        return true;
    }

    /**
     * Ghi ket qua hoan tien (tuan 7) trong 1 transaction:
     * cong thanh toan nhan -> refunds COMPLETED va payments REFUNDED; cong tu choi -> refunds REJECTED
     * (giao dich van SUCCESS, admin xu ly tay).
     */
    @Transactional
    public void finishRefund(RefundRow refund, boolean accepted) {
        if (refundRepository.updateResult(refund.id(), accepted ? "COMPLETED" : "REJECTED") == 0) {
            return; // da xu ly roi
        }
        if (accepted) {
            paymentRepository.markRefunded(refund.paymentId());
        }
    }

    /** Da tra tien: don sang "Cho xac nhan", roi bao quan va moi tai xe giong het don COD vua dat. */
    private void placePaidOrder(OrderRow order, PaymentRow payment) {
        if (orderRepository.updateStatus(order.id(), "PENDING_PAYMENT", "PLACED", null) == 0) {
            // Tien da ve nhung don khong con cho thanh toan nua (vd da bi huy): khong mo lai don,
            // ghi yeu cau hoan tien; tac vu dinh ky se gui sang cong thanh toan (RefundService)
            log.warn("Don {} da duoc xac nhan thanh toan nhung dang o trang thai {}, tao yeu cau hoan tien",
                    order.id(), order.status());
            refundRepository.insertPending(payment.id(), payment.amount(),
                    "Đơn đã hủy trước khi nhận được tiền " + gatewayName(payment));
            return;
        }
        orderRepository.insertStatusHistory(order.id(), "PLACED", order.customerId(),
                "Đã thanh toán " + gatewayName(payment));
        events.publishEvent(new OrderStatusChangedEvent(order.id(), order.restaurantId(), order.customerId(),
                "PENDING_PAYMENT", "PLACED", order.customerId()));
        // Ben nghe dung AFTER_COMMIT: chi chay khi transaction nay commit (giong luc dat don COD)
        OrderRow placed = orderRepository.findById(order.id()).orElseThrow();
        OrderDetailResponse detail = OrderDetailResponse.from(placed, orderRepository.findItems(order.id()),
                orderRepository.findHistory(order.id()), "SUCCESS");
        events.publishEvent(new OrderPlacedEvent(order.id(), order.restaurantId(), detail));
    }

    /**
     * Thanh toan that bai: huy don dang cho thanh toan (quan chua tung thay don nay).
     * TODO(khang): tra lai luot voucher cua don khi Diep co ham tra luot (ke hoach tuan 5, cau 3)
     */
    private void cancelUnpaidOrder(OrderRow order, String reason) {
        if (orderRepository.updateStatus(order.id(), "PENDING_PAYMENT", "CANCELLED", reason) == 0) {
            return;
        }
        orderRepository.insertStatusHistory(order.id(), "CANCELLED", order.customerId(), reason);
        events.publishEvent(new OrderStatusChangedEvent(order.id(), order.restaurantId(), order.customerId(),
                "PENDING_PAYMENT", "CANCELLED", order.customerId()));
    }

    /** Ten cach thanh toan de ghi ly do huy, lich su. */
    private static String gatewayName(PaymentRow payment) {
        return switch (payment.method()) {
            case "MOMO" -> "MoMo";
            case "VIETQR" -> "VietQR";
            default -> "VNPay";
        };
    }
}
