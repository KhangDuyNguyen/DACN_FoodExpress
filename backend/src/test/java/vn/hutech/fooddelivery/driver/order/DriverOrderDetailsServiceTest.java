package vn.hutech.fooddelivery.driver.order;

import org.junit.jupiter.api.Test;
import vn.hutech.fooddelivery.common.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DriverOrderDetailsServiceTest {
    private static BigDecimal money(long n) { return BigDecimal.valueOf(n); }
    private DriverOrderRepository.DetailsHeader header(String method, String paidMethod, String status,
            String refund, long count, long successes, long refunds, BigDecimal amount) {
        return new DriverOrderRepository.DetailsHeader(301, "DELIVERING", LocalDateTime.now(), method,
                money(94000), money(15000), money(10000), money(99000), paidMethod, status, amount,
                refund, count, successes, refunds);
    }
    private void unknown(DriverOrderRepository.DetailsHeader h) {
        var p = DriverOrderService.paymentProjection(h);
        assertEquals("UNCONFIRMED", p.collectionStatus()); assertNull(p.amountToCollect());
    }
    @Test void codUsesOrderTotalNotDeliveryFeeOrEarnings() {
        var p = DriverOrderService.paymentProjection(header("COD", null, null, null, 0, 0, 0, null));
        assertEquals("COLLECT_CASH", p.collectionStatus()); assertEquals(money(99000), p.amountToCollect());
        assertNull(p.status());
    }
    @Test void verifiedOnlineOnlyAndFailedRetriesCanPrecedeSuccess() {
        for (String method : List.of("MOMO", "VNPAY")) {
            var p = DriverOrderService.paymentProjection(header(method, method, "SUCCESS", null, 3, 1, 0, money(99000)));
            assertEquals("NO_COLLECTION", p.collectionStatus()); assertEquals(BigDecimal.ZERO, p.amountToCollect());
        }
    }
    @Test void vietQrRequiresVerifiedPaymentForExactTotal() {
        var p = DriverOrderService.paymentProjection(header("VIETQR", "VIETQR", "SUCCESS", null, 1, 1, 0, money(99000)));
        assertEquals("NO_COLLECTION", p.collectionStatus());
        assertEquals(BigDecimal.ZERO, p.amountToCollect());
        unknown(header("VIETQR", "VIETQR", "PENDING", null, 1, 0, 0, money(99000)));
        unknown(header("VIETQR", "VIETQR", "SUCCESS", null, 1, 1, 0, money(98000)));
        unknown(header("VIETQR", "VIETQR", "SUCCESS", "PENDING", 1, 1, 1, money(99000)));
        unknown(header("VIETQR", "VNPAY", "SUCCESS", null, 1, 1, 0, money(99000)));
        unknown(header("VIETQR", "VIETQR", "SUCCESS", null, 2, 2, 0, money(99000)));
    }
    @Test void onlineSelectionDoesNotProvePayment() {
        for (String status : List.of("PENDING", "FAILED", "REFUNDED", "UNKNOWN"))
            unknown(header("MOMO", "MOMO", status, null, 1, 0, 0, money(99000)));
        unknown(header("MOMO", null, null, null, 0, 0, 0, null));
    }
    @Test void contradictionsAndMissingAmountsNeverGuess() {
        unknown(header("COD", "COD", "SUCCESS", null, 1, 1, 0, money(99000)));
        unknown(header("MOMO", "VNPAY", "SUCCESS", null, 1, 1, 0, money(99000)));
        unknown(header("MOMO", "MOMO", "SUCCESS", null, 1, 1, 0, money(98000)));
        unknown(header("MOMO", "MOMO", "SUCCESS", null, 1, 1, 0, null));
        unknown(header("MOMO", "MOMO", "SUCCESS", null, 2, 2, 0, money(99000)));
        unknown(header("MOMO", "MOMO", "FAILED", null, 2, 1, 0, money(99000)));
        unknown(header("MOMO", "MOMO", "SUCCESS", null, 2, 1, 1, money(99000)));
    }
    @Test void allRefundStatesPreventCollectionProjection() {
        for (String refund : List.of("PENDING", "COMPLETED", "REJECTED"))
            unknown(header("MOMO", "MOMO", "SUCCESS", refund, 1, 1, 1, money(99000)));
        assertEquals("REFUNDING", DriverOrderService.paymentProjection(header("MOMO", "MOMO", "SUCCESS", "PENDING", 1, 1, 1, money(99000))).status());
        assertEquals("REFUND_FAILED", DriverOrderService.paymentProjection(header("MOMO", "MOMO", "SUCCESS", "REJECTED", 1, 1, 1, money(99000))).status());
    }
    @Test void invalidFinancialSnapshotAndPendingOrderAreUnconfirmed() {
        var h = header("COD", null, null, null, 0, 0, 0, null);
        for (BigDecimal total : new BigDecimal[]{null, money(-1), money(98000), new BigDecimal("99000.5")})
            unknown(new DriverOrderRepository.DetailsHeader(h.id(), h.status(), h.updatedAt(), h.method(), h.subtotal(), h.deliveryFee(), h.discount(), total, null, null, null, null, 0, 0, 0));
        unknown(new DriverOrderRepository.DetailsHeader(h.id(), "PENDING_PAYMENT", h.updatedAt(), h.method(), h.subtotal(), h.deliveryFee(), h.discount(), h.total(), null, null, null, null, 0, 0, 0));
    }
    @Test void ownershipAndMultipleOrdersCheckedBeforeItems() {
        var repo = mock(DriverOrderRepository.class); var service = new DriverOrderService(repo);
        when(repo.findDriverId(42)).thenReturn(Optional.of(7L));
        when(repo.findDetailsHeaders(7)).thenReturn(List.of());
        assertThrows(NotFoundException.class, () -> service.getDetails(42,301));
        var h = header("COD", null, null, null, 0, 0, 0, null);
        when(repo.findDetailsHeaders(7)).thenReturn(List.of(h));
        assertThrows(NotFoundException.class, () -> service.getDetails(42,302));
        when(repo.findDetailsHeaders(7)).thenReturn(List.of(h,h));
        assertThrows(ConflictException.class, () -> service.getDetails(42,301));
        verify(repo, never()).findDetailsItems(anyLong());
        assertThrows(BadRequestException.class, () -> service.getDetails(42,0));
    }
}
