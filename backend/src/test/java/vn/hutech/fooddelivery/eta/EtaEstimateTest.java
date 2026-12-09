package vn.hutech.fooddelivery.eta;

import org.junit.jupiter.api.Test;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiEtaFeatures;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cong thuc du phong phai cho cung ket qua voi ai-service/app/eta.py (xem tests/test_eta.py). */
class EtaEstimateTest {

    @Test
    void fallbackAddsPrepQueueTravelAndHandover() {
        // 15 chuan bi + 2 hang doi + 3 km o 20 km/h (9 phut) + 5 ban giao
        EtaEstimate eta = EtaEstimate.fallback(new AiEtaFeatures(3.0, 15, 2, 1, 15, 2));
        assertEquals(31, eta.minutes());
        assertEquals(26, eta.lowMinutes());
        assertEquals(36, eta.highMinutes());
        assertEquals("HEURISTIC", eta.method());
        assertEquals("eta-heuristic-v1", eta.modelVersion());
    }

    @Test
    void rushHourAddsFiveMinutes() {
        int lunch = EtaEstimate.fallback(new AiEtaFeatures(3.0, 15, 2, 1, 12, 2)).minutes();
        int dinner = EtaEstimate.fallback(new AiEtaFeatures(3.0, 15, 2, 1, 18, 2)).minutes();
        assertEquals(36, lunch);
        assertEquals(36, dinner);
        assertTrue(EtaEstimate.isRushHour(11));
        assertFalse(EtaEstimate.isRushHour(13));
        assertFalse(EtaEstimate.isRushHour(20));
    }

    @Test
    void fallbackIsClampedToThreeHours() {
        assertEquals(180, EtaEstimate.fallback(new AiEtaFeatures(90, 180, 1, 0, 15, 2)).minutes());
        EtaEstimate near = EtaEstimate.fallback(new AiEtaFeatures(0, 0, 1, 0, 15, 2));
        assertEquals(5, near.minutes());
        assertEquals(1, near.lowMinutes());
    }
}
