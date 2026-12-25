package vn.hutech.fooddelivery.ai;

import vn.hutech.fooddelivery.ai.ChatRepository.ChatMenuItemRecord;
import vn.hutech.fooddelivery.ai.ChatRepository.LatestOrder;
import vn.hutech.fooddelivery.order.DeliveryFeeRule;
import vn.hutech.fooddelivery.order.OrderStatusFlow;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Câu trả lời của chatbot tự train (mode LOCAL) cho các câu hỏi cần dữ liệu trong database (Khang, tuần 11).
 * ai-service chỉ đoán khách hỏi gì; đơn hàng, quán, phí giao do backend tự đọc nên không gửi dữ liệu khách ra ngoài.
 * Lớp này chỉ ghép câu, không đọc database.
 */
final class ChatIntentReplies {

    private static final int MAX_RESTAURANTS = 5;

    private ChatIntentReplies() {
    }

    static String latestOrder(boolean loggedIn, Optional<LatestOrder> latest) {
        if (!loggedIn) {
            return "Bạn đăng nhập để mình xem đơn giúp nhé.";
        }
        if (latest.isEmpty()) {
            return "Bạn chưa có đơn nào. Bạn muốn ăn món gì để mình gợi ý?";
        }
        LatestOrder order = latest.get();
        return "Đơn **%s** tại %s (%s) đang ở trạng thái: **%s**. Bạn xem chi tiết và theo dõi ở mục Đơn hàng.".formatted(
                order.code(), order.restaurantName(), vnd(order.totalAmount()), OrderStatusFlow.label(order.status()));
    }

    /** items đã sắp theo điểm đánh giá giảm dần, mỗi quán có nhiều món nên phải bỏ tên quán trùng. */
    static String openRestaurants(List<ChatMenuItemRecord> items) {
        Set<String> names = new LinkedHashSet<>();
        for (ChatMenuItemRecord item : items) {
            if ("OPEN".equals(item.restaurantOpenStatus())) {
                names.add(item.restaurantName());
            }
        }
        if (names.isEmpty()) {
            return "Hiện chưa có quán nào mở cửa, bạn quay lại sau nhé.";
        }
        StringBuilder reply = new StringBuilder("Đang có " + names.size() + " quán mở cửa");
        reply.append(names.size() > MAX_RESTAURANTS ? ", các quán được đánh giá cao nhất:" : ":");
        names.stream().limit(MAX_RESTAURANTS).forEach(name -> reply.append("\n- ").append(name));
        return reply.toString();
    }

    static String deliveryFee(Optional<DeliveryFeeRule> activeRule) {
        if (activeRule.isEmpty()) {
            return "Phí giao tính theo khoảng cách, hiện ở trang Thanh toán khi bạn chọn địa chỉ.";
        }
        DeliveryFeeRule rule = activeRule.get();
        return "Phí giao là %s cho %s km đầu, mỗi km tiếp theo thêm %s. Phí chính xác hiện ở trang Thanh toán khi bạn chọn địa chỉ."
                .formatted(vnd(rule.baseFee()), rule.baseDistanceKm().stripTrailingZeros().toPlainString(), vnd(rule.perKmFee()));
    }

    /** 15000 -> "15.000đ" */
    private static String vnd(BigDecimal amount) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")).format(amount) + "đ";
    }
}
