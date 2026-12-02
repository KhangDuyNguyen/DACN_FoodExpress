package vn.hutech.fooddelivery.ai.dto;

import java.util.List;

/** Lịch sử các lượt hội thoại thuộc về phiên chat của người dùng hiện tại. */
public record ChatHistoryResponse(
        String conversationId,
        List<ChatMessageDTO> messages
) {
}
