package vn.hutech.fooddelivery.ai.dto;

import java.time.LocalDateTime;

/** Một lượt tin nhắn trong lịch sử hội thoại chatbot. */
public record ChatMessageDTO(
        long id,
        String role,
        String content,
        LocalDateTime createdAt
) {
}
