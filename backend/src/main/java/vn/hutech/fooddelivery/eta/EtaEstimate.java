package vn.hutech.fooddelivery.eta;

import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiEtaFeatures;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiEtaResponse;

/**
 * Thoi gian giao du kien (phut, tinh tu luc don vao bep) kem khoang dao dong va cach du doan.
 *
 * @param method RIDGE (mo hinh hoc tu don da giao) hoac HEURISTIC (cong thuc)
 */
public record EtaEstimate(int minutes, int lowMinutes, int highMinutes, String method, String methodLabel,
                          String modelVersion) {

    static final int MIN_MINUTES = 5;
    static final int MAX_MINUTES = 180;
    static final double SPEED_KMH = 20.0;
    static final int HANDOVER_MINUTES = 5;
    static final int RUSH_HOUR_EXTRA = 5;
    static final int QUEUE_MINUTES_PER_ORDER = 2;
    static final int BAND = 5;

    static EtaEstimate from(AiEtaResponse r) {
        return new EtaEstimate(r.minutes(), r.lowMinutes(), r.highMinutes(), r.method(), r.methodLabel(),
                r.modelVersion());
    }

    /** Cong thuc du phong khi AI service tat, giong cong thuc trong ai-service/app/eta.py. */
    static EtaEstimate fallback(AiEtaFeatures f) {
        double travel = f.distanceKm() / SPEED_KMH * 60;
        double minutes = f.prepMinutes() + QUEUE_MINUTES_PER_ORDER * f.activeOrders() + travel + HANDOVER_MINUTES
                + (isRushHour(f.hour()) ? RUSH_HOUR_EXTRA : 0);
        int value = (int) Math.round(Math.min(Math.max(minutes, MIN_MINUTES), MAX_MINUTES));
        return new EtaEstimate(value, Math.max(1, value - BAND), value + BAND, "HEURISTIC",
                "Ước tính theo thời gian chuẩn bị của quán và quãng đường (dịch vụ AI tạm thời không phản hồi)",
                "eta-heuristic-v1");
    }

    /** Gio cao diem bua trua 11:00-12:59 va bua toi 17:00-19:59. */
    static boolean isRushHour(int hour) {
        return (hour >= 11 && hour <= 12) || (hour >= 17 && hour <= 19);
    }
}
