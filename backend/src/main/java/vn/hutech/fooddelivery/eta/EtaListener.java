package vn.hutech.fooddelivery.eta;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.hutech.fooddelivery.order.event.OrderPlacedEvent;
import vn.hutech.fooddelivery.order.event.OrderStatusChangedEvent;

/**
 * Du doan khi don vao bep, ghi so phut thuc te khi giao xong.
 * Chay sau khi don da luu (AFTER_COMMIT); loi chi ghi log, khong lam hong viec dat don hay doi trang thai.
 */
@Component
public class EtaListener {

    private static final Logger log = LoggerFactory.getLogger(EtaListener.class);

    private final EtaService etaService;

    public EtaListener(EtaService etaService) {
        this.etaService = etaService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderPlaced(OrderPlacedEvent event) {
        try {
            etaService.predictAndStore(event.orderId());
        } catch (RuntimeException ex) {
            log.warn("Chua du doan duoc thoi gian giao don {}, trang theo doi se du doan bu", event.orderId(), ex);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStatusChanged(OrderStatusChangedEvent event) {
        if (!"DELIVERED".equals(event.toStatus())) {
            return;
        }
        try {
            etaService.recordDelivered(event.orderId());
        } catch (RuntimeException ex) {
            log.warn("Chua ghi duoc thoi gian giao thuc te cua don {}", event.orderId(), ex);
        }
    }
}
