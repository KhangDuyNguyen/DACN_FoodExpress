package vn.hutech.fooddelivery.ai.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Các DTO nội bộ giao tiếp JSON giữa Spring Boot và Python FastAPI AI Service.
 */
public final class AiEngineDtos {

    private AiEngineDtos() {
    }

    public record ActiveItemPayload(
            long itemId,
            long restaurantId,
            String name,
            long price,
            List<String> cuisineNames,
            boolean isAvailable
    ) {
    }

    public record UserInteractionPayload(
            long userId,
            long itemId,
            double weight,
            String type
    ) {
    }

    public record OrderBasketPayload(
            Long orderId,
            Long userId,
            List<Long> itemIds,
            boolean isSimulated
    ) {
    }

    public record PopularItemPayload(
            long itemId,
            long orderCount,
            long quantitySold
    ) {
    }

    public record SnapshotPayload(
            String snapshotVersion,
            List<ActiveItemPayload> items,
            List<UserInteractionPayload> interactions,
            List<OrderBasketPayload> orderBaskets,
            List<PopularItemPayload> popularItems
    ) {
    }

    public record UserHistorySignalPayload(
            long itemId,
            double weight,
            String type
    ) {
    }

    public record AiRecommendRequest(
            Long userId,
            int limit,
            Long restaurantId,
            List<Long> excludeItemIds,
            boolean excludeOrdered,
            List<UserHistorySignalPayload> userInteractions,
            String snapshotVersion,
            SnapshotPayload snapshot
    ) {
    }

    public record AiRecommendItem(
            long itemId,
            double score,
            String reason,
            double cosineScore,
            double coOccurrenceScore
    ) {
    }

    public record AiRecommendResponse(
            List<AiRecommendItem> recommendations,
            String strategy,
            boolean needsSnapshot,
            String snapshotVersion,
            String message
    ) {
    }

    public record AiChatMenuCandidate(
            long itemId,
            String itemName,
            String description,
            long price,
            String categoryName,
            long restaurantId,
            String restaurantName,
            String restaurantOpenStatus,
            List<String> cuisines,
            boolean isAvailable
    ) {
    }

    public record AiChatTurnPayload(
            String role,
            String content
    ) {
    }

    public record AiChatEngineRequest(
            String message,
            String conversationId,
            List<AiChatTurnPayload> history,
            List<AiChatMenuCandidate> menuItems,
            List<AiChatMenuCandidate> unavailableMatches
    ) {
    }

    public record AiChatEngineResponse(
            String reply,
            List<Long> suggestedItemIds,
            String mode,
            String provider,
            // Chỉ mô hình tự train (mode LOCAL) trả về: ý định đoán được, ví dụ "don_hang". Chế độ khác: null
            String intent
    ) {
        public AiChatEngineResponse(String reply, List<Long> suggestedItemIds, String mode, String provider) {
            this(reply, suggestedItemIds, mode, provider, null);
        }
    }

    public record AiForecastHistoryPoint(
            LocalDate date,
            double revenue,
            long orders
    ) {
    }

    public record AiForecastEngineRequest(
            long restaurantId,
            List<AiForecastHistoryPoint> history,
            LocalDate forecastStartDate,
            int horizon,
            int gapDaysAfterHistory
    ) {
    }

    public record AiForecastDayOut(
            LocalDate date,
            long predictedRevenue,
            long predictedOrders
    ) {
    }

    public record AiForecastEngineResponse(
            long restaurantId,
            String status,
            String method,
            String methodLabel,
            String modelVersion,
            LocalDate forecastStartDate,
            LocalDate forecastEndDate,
            int historyDays,
            int nonZeroDays,
            int missingDaysFilled,
            int anomaliesDetected,
            Integer seasonalPeriod,
            String reason,
            List<AiForecastDayOut> forecast
    ) {
    }

    /** Dac trung 1 don de du doan thoi gian giao (tuan 8). weekday: 0 = thu Hai (giong WEEKDAY() cua MySQL). */
    public record AiEtaFeatures(
            double distanceKm,
            int prepMinutes,
            int itemCount,
            int activeOrders,
            int hour,
            int weekday
    ) {}

    /** 1 don da giao trong lich su: dac trung + so phut thuc te tu luc vao bep den luc giao xong. */
    public record AiEtaHistoryRow(
            double distanceKm,
            int prepMinutes,
            int itemCount,
            int activeOrders,
            int hour,
            int weekday,
            double actualMinutes
    ) {}

    public record AiEtaRequest(AiEtaFeatures order, List<AiEtaHistoryRow> history) {}

    public record AiEtaResponse(
            int minutes,
            int lowMinutes,
            int highMinutes,
            String method,
            String methodLabel,
            String modelVersion,
            int trainingSize,
            Double maeMinutes,
            Double heuristicMaeMinutes
    ) {}
}
