package vn.hutech.fooddelivery.payment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import vn.hutech.fooddelivery.common.ConflictException;

import java.math.BigDecimal;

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

    @Test
    void loggingTheConfigurationDoesNotRevealTheSecret() {
        assertFalse(new VietQrProperties("MBBank", "0123456789", "FOOD EXPRESS", "khoa_rat_bi_mat").toString()
                .contains("khoa_rat_bi_mat"));
    }
}
