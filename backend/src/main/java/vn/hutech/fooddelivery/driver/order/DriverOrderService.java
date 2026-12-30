package vn.hutech.fooddelivery.driver.order;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.hutech.fooddelivery.common.ConflictException;
import vn.hutech.fooddelivery.common.NotFoundException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.Set;
import vn.hutech.fooddelivery.common.BadRequestException;

@Service
public class DriverOrderService {
    private final DriverOrderRepository orders;
    private final Clock clock;

    @Autowired
    public DriverOrderService(DriverOrderRepository orders) {
        this(orders, Clock.systemDefaultZone());
    }

    DriverOrderService(DriverOrderRepository orders, Clock clock) {
        this.orders = orders;
        this.clock = clock;
    }

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public DriverCurrentOrderResponse getCurrentOrder(long userId) {
        long driverId = orders.findDriverId(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hồ sơ tài xế"));
        var current = orders.findCurrentOrders(driverId);
        if (current.size() > 1) {
            throw new ConflictException("Tài xế đang được gắn nhiều đơn hoạt động. Vui lòng liên hệ hỗ trợ");
        }
        // Loi truy van truyen ra ngoai; null chi dai dien cho ket qua doc thanh cong khong co don.
        return new DriverCurrentOrderResponse(current.isEmpty() ? null : current.getFirst(), LocalDateTime.now(clock));
    }

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
    public DriverOrderDetailsResponse getDetails(long userId, long orderId) {
        if (orderId <= 0) throw new BadRequestException("Mã đơn không hợp lệ");
        long driverId = orders.findDriverId(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hồ sơ tài xế"));
        var active = orders.findDetailsHeaders(driverId);
        if (active.size() > 1) throw new ConflictException("Tài xế đang được gắn nhiều đơn hoạt động");
        if (active.isEmpty() || active.getFirst().id() != orderId)
            throw new NotFoundException("Không tìm thấy đơn đang thực hiện");
        var h = active.getFirst();
        return new DriverOrderDetailsResponse(h.id(), h.status(), h.updatedAt(), LocalDateTime.now(clock),
                paymentProjection(h), orders.findDetailsItems(orderId));
    }

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
    public DeliveredReceipt receipt(long userId, long orderId) {
        var receipt = orders.findDriverId(userId).flatMap(id -> orders.findReceipt(id, orderId))
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn đã giao"));
        return receipt.withItems(orders.findDetailsItems(orderId));
    }

    // Khang review required before merge. This conservative projection does not settle COD/payment/refund.
    static DriverOrderDetailsResponse.Payment paymentProjection(DriverOrderRepository.DetailsHeader h) {
        String status = h.paymentStatus();
        if ("SUCCESS".equals(status)) {
            if ("PENDING".equals(h.refundStatus())) status = "REFUNDING";
            else if ("REJECTED".equals(h.refundStatus())) status = "REFUND_FAILED";
        }
        String collection = "UNCONFIRMED";
        BigDecimal amount = null;
        boolean validMoney = nonNegative(h.subtotal()) && nonNegative(h.deliveryFee())
                && nonNegative(h.discount()) && nonNegative(h.total())
                && h.subtotal().add(h.deliveryFee()).subtract(h.discount()).max(BigDecimal.ZERO).compareTo(h.total()) == 0;
        boolean placed = h.status() != null && Set.of("PLACED", "ACCEPTED", "PREPARING", "READY_FOR_PICKUP", "DELIVERING").contains(h.status());
        if (validMoney && placed && h.refundCount() == 0 && h.refundStatus() == null) {
            if ("COD".equals(h.method()) && h.paymentCount() == 0 && h.paymentStatus() == null) {
                collection = "COLLECT_CASH";
                amount = h.total();
            } else if (h.method() != null && Set.of("MOMO", "VNPAY", "VIETQR").contains(h.method()) && h.method().equals(h.paymentMethod())
                    && "SUCCESS".equals(h.paymentStatus()) && h.successfulPayments() == 1
                    && h.paymentAmount() != null && h.paymentAmount().compareTo(h.total()) == 0) {
                collection = "NO_COLLECTION";
                amount = BigDecimal.ZERO;
            }
        }
        return new DriverOrderDetailsResponse.Payment("VND", h.method(), status, h.refundStatus(), h.subtotal(),
                h.deliveryFee(), h.discount(), h.total(), collection, amount);
    }

    private static boolean nonNegative(BigDecimal value) {
        return value != null && value.signum() >= 0 && value.stripTrailingZeros().scale() <= 0;
    }
}
