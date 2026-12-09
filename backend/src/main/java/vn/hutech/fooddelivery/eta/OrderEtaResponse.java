package vn.hutech.fooddelivery.eta;

import vn.hutech.fooddelivery.eta.EtaRepository.OrderForEta;
import vn.hutech.fooddelivery.eta.EtaRepository.StoredPrediction;

import java.time.LocalDateTime;

/**
 * Thoi gian giao du kien cua 1 don (trang theo doi don).
 *
 * @param active              don dang lam hoac dang giao
 * @param estimatedDeliveryAt luc du kien giao xong = luc vao bep + estimatedMinutes (gio cua he thong)
 * @param remainingMinutes    so phut con lai tu bay gio (0 khi da qua gio du kien); null khi don khong con dang giao
 * @param late                da qua gio du kien ma chua giao xong
 * @param actualMinutes       don da giao: so phut thuc te tu luc vao bep (chi don DELIVERED moi co delivered_at,
 *                            va DELIVERED khong chuyen sang trang thai nao khac)
 */
public record OrderEtaResponse(
        long orderId,
        String status,
        boolean active,
        LocalDateTime estimatedDeliveryAt,
        Integer estimatedMinutes,
        Integer lowMinutes,
        Integer highMinutes,
        Integer remainingMinutes,
        boolean late,
        Integer actualMinutes,
        String method,
        String methodLabel
) {
    static OrderEtaResponse none(long orderId, String status) {
        return new OrderEtaResponse(orderId, status, EtaService.ACTIVE.contains(status), null, null, null, null, null,
                false, null, null, null);
    }

    static OrderEtaResponse of(OrderForEta order, StoredPrediction p, boolean active) {
        Integer remaining = active ? (int) Math.max(0, Math.ceilDiv(p.remainingSeconds(), 60)) : null;
        boolean late = active && p.remainingSeconds() < 0;
        return new OrderEtaResponse(order.id(), order.status(), active, p.estimatedAt(), p.minutes(), p.lowMinutes(),
                p.highMinutes(), remaining, late, p.actualMinutes(), p.method(), p.methodLabel());
    }
}
