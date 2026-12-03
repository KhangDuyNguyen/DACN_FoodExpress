package vn.hutech.fooddelivery.ai.dto;

/**
 * Món ăn thật từ database được chatbot đề xuất trong câu trả lời.
 * Giá và tên món luôn lấy từ MySQL, không bao giờ tin giá trị do LLM tự sinh.
 */
public record SuggestedMenuItemDTO(
        long itemId,
        String itemName,
        long price,
        String description,
        String imageUrl,
        long restaurantId,
        String restaurantName,
        String restaurantOpenStatus,
        boolean available
) {
}
