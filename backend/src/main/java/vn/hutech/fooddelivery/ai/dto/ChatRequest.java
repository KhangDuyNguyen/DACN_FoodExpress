package vn.hutech.fooddelivery.ai.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Request gửi câu hỏi tới Trợ lý Chatbot FoodExpress (POST /api/ai/chat).
 */
public record ChatRequest(
        @NotBlank(message = "Tin nhắn không được để trống")
        @Size(max = 500, message = "Tin nhắn tối đa 500 ký tự")
        @Schema(description = "Nội dung câu hỏi bằng tiếng Việt", example = "Tôi muốn tìm món ăn cay, giá dưới 50.000 đồng")
        String message,

        @Size(max = 100, message = "conversationId tối đa 100 ký tự")
        @Schema(description = "Mã cuộc hội thoại hiện tại (tùy chọn)", example = "12")
        String conversationId,

        @Positive(message = "restaurantId phải là số dương")
        @Schema(description = "Giới hạn tư vấn trong 1 nhà hàng cụ thể (tùy chọn)")
        Long restaurantId
) {
}
