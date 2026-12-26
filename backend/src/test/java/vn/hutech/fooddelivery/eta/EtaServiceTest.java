package vn.hutech.fooddelivery.eta;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import vn.hutech.fooddelivery.ai.AiServiceClient;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiEtaFeatures;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiEtaHistoryRow;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiEtaRequest;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiEtaResponse;
import vn.hutech.fooddelivery.common.ForbiddenException;
import vn.hutech.fooddelivery.common.NotFoundException;
import vn.hutech.fooddelivery.eta.EtaRepository.CartForEta;
import vn.hutech.fooddelivery.eta.EtaRepository.OrderForEta;
import vn.hutech.fooddelivery.eta.EtaRepository.StoredPrediction;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EtaServiceTest {

    private final EtaRepository repository = mock(EtaRepository.class);
    private final AiServiceClient ai = mock(AiServiceClient.class);
    private final EtaService service = new EtaService(repository, ai, mock(PlatformTransactionManager.class), 300);

    private final AiEtaHistoryRow delivered = new AiEtaHistoryRow(2.0, 15, 2, 1, 12, 3, 33.0);

    @BeforeEach
    void setUp() {
        when(repository.findCart(7L)).thenReturn(Optional.of(new CartForEta(13L, 3)));
        when(repository.findPrepMinutes(13L)).thenReturn(15);
        when(repository.countActiveOrders(eq(13L), anyLong())).thenReturn(2);
        when(repository.currentHourAndWeekday()).thenReturn(new int[]{15, 2});
        when(repository.findDeliveredHistory(anyInt())).thenReturn(List.of(delivered));
    }

    @Test
    void usesAiPredictionAndSendsOrderFeaturesWithHistory() {
        when(ai.requestEta(any())).thenReturn(Optional.of(
                new AiEtaResponse(27, 22, 32, "RIDGE", "Mô hình hồi quy Ridge", "eta-ridge-v1", 40, 4.0, 6.0)));

        EtaEstimate eta = service.estimateForCart(7L, new BigDecimal("1.50")).orElseThrow();

        assertEquals(27, eta.minutes());
        assertEquals("RIDGE", eta.method());
        ArgumentCaptor<AiEtaRequest> sent = ArgumentCaptor.forClass(AiEtaRequest.class);
        verify(ai).requestEta(sent.capture());
        assertEquals(new AiEtaFeatures(1.5, 15, 3, 2, 15, 2), sent.getValue().order());
        assertEquals(List.of(delivered), sent.getValue().history());
    }

    @Test
    void fallsBackToFormulaWhenAiServiceIsDown() {
        when(ai.requestEta(any())).thenReturn(Optional.empty());

        EtaEstimate eta = service.estimateForCart(7L, new BigDecimal("1.50")).orElseThrow();

        // 15 chuan bi + 2 x 2 don dang lam + 1,5 km o 20 km/h (4,5 phut) + 5 ban giao = 28,5
        assertEquals(29, eta.minutes());
        assertEquals("HEURISTIC", eta.method());
        assertTrue(eta.methodLabel().contains("dịch vụ AI tạm thời không phản hồi"));
    }

    @Test
    void historyIsReadOnceWhileCached() {
        when(ai.requestEta(any())).thenReturn(Optional.empty());
        service.estimateForCart(7L, BigDecimal.ONE);
        service.estimateForCart(7L, BigDecimal.TEN);
        verify(repository, times(1)).findDeliveredHistory(EtaService.HISTORY_LIMIT);
    }

    @Test
    void emptyCartHasNoEstimate() {
        when(repository.findCart(8L)).thenReturn(Optional.empty());
        assertTrue(service.estimateForCart(8L, BigDecimal.ONE).isEmpty());
        verify(ai, never()).requestEta(any());
    }

    @Test
    void customerOnlySeesOwnOrder() {
        when(repository.findOrder(50L)).thenReturn(Optional.of(order(50L, "PREPARING")));
        assertThrows(ForbiddenException.class, () -> service.getForCustomer(99L, 50L));
        when(repository.findOrder(51L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.getForCustomer(7L, 51L));
    }

    @Test
    void activeOrderWithoutPredictionIsPredictedOnDemand() {
        when(ai.requestEta(any())).thenReturn(Optional.empty());
        when(repository.findOrder(50L)).thenReturn(Optional.of(order(50L, "PREPARING")));
        when(repository.findPrediction(50L)).thenReturn(Optional.empty(), Optional.of(stored(30, 600, null)));
        when(repository.savePrediction(eq(50L), any())).thenReturn(true);

        OrderEtaResponse eta = service.getForCustomer(7L, 50L);

        verify(repository).savePrediction(eq(50L), any());
        assertTrue(eta.active());
        assertEquals(30, eta.estimatedMinutes());
        assertEquals(10, eta.remainingMinutes());
        assertFalse(eta.late());
        assertNull(eta.actualMinutes());
    }

    @Test
    void lateOrderShowsZeroMinutesLeft() {
        when(repository.findOrder(50L)).thenReturn(Optional.of(order(50L, "DELIVERING")));
        when(repository.findPrediction(50L)).thenReturn(Optional.of(stored(30, -125, null)));

        OrderEtaResponse eta = service.getForCustomer(7L, 50L);

        assertEquals(0, eta.remainingMinutes());
        assertTrue(eta.late());
    }

    @Test
    void deliveredOrderShowsActualMinutes() {
        when(repository.findOrder(50L)).thenReturn(Optional.of(order(50L, "DELIVERED")));
        when(repository.findPrediction(50L)).thenReturn(Optional.of(stored(30, -900, 26)));

        OrderEtaResponse eta = service.getForCustomer(7L, 50L);

        assertFalse(eta.active());
        assertEquals(26, eta.actualMinutes());
        assertNull(eta.remainingMinutes());
        assertFalse(eta.late());
    }

    @Test
    void cancelledOrderIsNotPredicted() {
        when(repository.findOrder(50L)).thenReturn(Optional.of(order(50L, "CANCELLED")));
        when(repository.findPrediction(50L)).thenReturn(Optional.empty());

        OrderEtaResponse eta = service.getForCustomer(7L, 50L);

        assertNull(eta.estimatedMinutes());
        assertFalse(eta.active());
        verify(repository, never()).savePrediction(anyLong(), any());
        service.predictAndStore(50L);
        verify(ai, never()).requestEta(any());
    }

    private static OrderForEta order(long id, String status) {
        return new OrderForEta(id, 7L, 13L, status, new BigDecimal("2.40"), 2, 12, 4);
    }

    private static StoredPrediction stored(int minutes, long remainingSeconds, Integer actual) {
        return new StoredPrediction(minutes, minutes - 5, minutes + 5, "HEURISTIC", "Ước tính",
                LocalDateTime.of(2026, 12, 9, 12, 30), remainingSeconds, actual);
    }
}
