package vn.hutech.fooddelivery.payment.dto;

import java.math.BigDecimal;

/**
 * Thong tin de khach chuyen khoan cho 1 don VietQR. Trang quet ma goi lai API nay de biet tien da vao chua.
 *
 * @param orderStatus      PENDING_PAYMENT = con cho tien, PLACED = da nhan tien, CANCELLED = da huy
 * @param content          noi dung chuyen khoan bat buoc (= ma don)
 * @param qrUrl            anh ma QR da kem san tai khoan, so tien, noi dung
 * @param remainingSeconds con bao nhieu giay de chuyen khoan (0 = het gio)
 * @param heldAmount       tien da chuyen cho don nay nhung khong khop va chua duoc tra lai; khong co thi null
 */
public record VietQrPaymentResponse(long orderId, String orderCode, String orderStatus, String cancelReason,
                                    BigDecimal amount, String bank, String accountNumber, String accountName,
                                    String content, String qrUrl, long remainingSeconds, BigDecimal heldAmount) {
}
