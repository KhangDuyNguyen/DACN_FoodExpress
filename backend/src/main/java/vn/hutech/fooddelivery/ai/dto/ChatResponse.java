package vn.hutech.fooddelivery.ai.dto;

import java.util.List;

/**
 * Response trả về cho POST /api/ai/chat.
 */
public record ChatResponse(
        String conversationId,
        String reply,
        String mode,
        String provider,
        List<SuggestedMenuItemDTO> suggestedItems
) {
}
