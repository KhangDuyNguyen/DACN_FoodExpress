package vn.hutech.fooddelivery.payment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import vn.hutech.fooddelivery.common.ConflictException;
import vn.hutech.fooddelivery.payment.dto.SePayTransfer;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Phan khong can database cua VietQrService. Luong day du nam o VietQrPaymentIntegrationTest. */
class VietQrServiceTest {

    @ParameterizedTest
    @CsvSource({
            "FD261227123456, FD261227123456",
            "MBVCB.3278907687.FD261227123456.CT tu 001 toi 002, FD261227123456",
            // Ngan hang doi chu hoa/thuong, dinh lien voi chu khac
            "chuyen tien fd261227123456gd 98765, FD261227123456",
    })
    void findsOrderCodeInsideBankContent(String content, String expected) {
        assertEquals(expected, VietQrService.orderCodeIn(content));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"chuyen tien an trua", "FD26122712345", "FX261227123456"})
    void findsNothingWhenThereIsNoOrderCode(String content) {
        assertNull(VietQrService.orderCodeIn(content));
    }

    @ParameterizedTest
    @CsvSource(value = {
            "'', 0123456789, FOOD EXPRESS, khoa",
            "MBBank, '', FOOD EXPRESS, khoa",
            "MBBank, 0123456789, '', khoa",
            // Thieu khoa webhook thi tien vao cung khong xac nhan duoc: khong cho dat
            "MBBank, 0123456789, FOOD EXPRESS, ''",
    })
    void refusesOrdersUntilFullyConfigured(String bank, String account, String name, String secret) {
        VietQrService service = new VietQrService(new VietQrProperties(bank, account, name, secret),
                null, null, null, null, null, null);

        assertThrows(ConflictException.class,
                () -> service.createPayment(1, "FD261227123456", new BigDecimal("60000")));
    }

    /**
     * Da dien khoa webhook nhung quen so tai khoan. SePay gui subAccount rong khi tien khong vao tai khoan ao; so voi
     * so tai khoan rong thi "khop", tien la bi ghi vao danh sach cua admin. Repository la null: dong toi la test hong.
     */
    @Test
    void ignoresMoneyWhileTheAccountNumberIsMissing() {
        VietQrService service = new VietQrService(new VietQrProperties("MBBank", "", "FOOD EXPRESS", "khoa"),
                null, null, null, null, null, null);

        assertDoesNotThrow(() -> service.receiveTransfer(new SePayTransfer(92704, "2026-12-27 14:02:37", "9999999999",
                "", "FD261227123456", "in", new BigDecimal("60000"), "FT26361")));
    }

    @Test
    void loggingTheConfigurationDoesNotRevealTheSecret() {
        assertFalse(new VietQrProperties("MBBank", "0123456789", "FOOD EXPRESS", "khoa_rat_bi_mat").toString()
                .contains("khoa_rat_bi_mat"));
    }
}
