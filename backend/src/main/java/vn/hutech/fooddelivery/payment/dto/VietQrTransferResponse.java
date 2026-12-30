package vn.hutech.fooddelivery.payment.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 1 khoan tien admin phai chuyen tra lai. SePay khong cho biet so tai khoan nguoi chuyen, nen admin goi khach de hoi.
 * Khoan khong tim thay ma don thi order..., customer... la null; admin doi chieu bang noi dung va ma tham chieu.
 */
public record VietQrTransferResponse(long id, BigDecimal amount, String content, String referenceCode,
                                     LocalDateTime transferredAt, String reason, Long orderId, String orderCode,
                                     String customerName, String customerPhone) {
}
