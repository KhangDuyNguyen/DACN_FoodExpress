package vn.hutech.fooddelivery.payment.dto;

/**
 * Ket qua trang quay ve tu MoMo, giong cach tra ve cua VNPay de web dung chung 1 trang (PaymentReturn).
 *
 * @param paymentStatus PENDING (chua ro), SUCCESS, FAILED
 * @param message       cau hien cho khach, kem ly do khi that bai
 */
public record MomoReturnResponse(long orderId, String orderCode, String paymentStatus, boolean success,
                                 String message) {
}
