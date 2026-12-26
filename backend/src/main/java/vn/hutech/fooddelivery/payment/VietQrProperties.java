package vn.hutech.fooddelivery.payment;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cau hinh VietQR doc tu app.vietqr.* trong application.yml (gia tri that nam trong file .env, khong commit).
 * Chua dien du thi app van khoi dong binh thuong, chi rieng dat don VietQR bi bao loi.
 *
 * @param bank          ma ngan hang theo danh sach cua SePay, vd MBBank, Vietcombank
 * @param accountNumber so khach chuyen vao (so tai khoan ao neu ngan hang bat buoc dung tai khoan ao)
 * @param webhookSecret khoa bi mat cua webhook tren SePay, dung de kiem tra chu ky
 */
@ConfigurationProperties(prefix = "app.vietqr")
public record VietQrProperties(String bank, String accountNumber, String accountName, String webhookSecret) {

    /** Dien du ca 4 gia tri chua. Thieu khoa webhook thi tien vao cung khong xac nhan duoc don. */
    public boolean isConfigured() {
        return hasText(bank) && hasText(accountNumber) && hasText(accountName) && hasText(webhookSecret);
    }

    /** Record tu sinh toString in ca khoa; viet lai de lo tay log doi tuong nay cung khong lo khoa. */
    @Override
    public String toString() {
        return "VietQrProperties[bank=" + bank + ", accountNumber=" + accountNumber + ", accountName=" + accountName
                + ", webhookSecret=***]";
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
