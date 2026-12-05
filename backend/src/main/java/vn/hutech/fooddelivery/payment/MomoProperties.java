package vn.hutech.fooddelivery.payment;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cau hinh MoMo doc tu app.momo.* trong application.yml (gia tri that nam trong file .env, khong commit).
 * Chua dien partnerCode/accessKey/secretKey thi app van khoi dong binh thuong, chi rieng dat don MoMo bi bao loi.
 *
 * @param apiUrl dia chi API v2 cua MoMo, vd https://test-payment.momo.vn/v2/gateway/api (them /create, /query, /refund)
 */
@ConfigurationProperties(prefix = "app.momo")
public record MomoProperties(String partnerCode, String accessKey, String secretKey, String apiUrl,
                             String redirectUrl, String ipnUrl) {

    /** Da dien du MOMO_PARTNER_CODE, MOMO_ACCESS_KEY, MOMO_SECRET_KEY chua. */
    public boolean isConfigured() {
        return hasText(partnerCode) && hasText(accessKey) && hasText(secretKey);
    }

    /** Record tu sinh toString in ca khoa; viet lai de lo tay log doi tuong nay cung khong lo khoa. */
    @Override
    public String toString() {
        return "MomoProperties[partnerCode=" + partnerCode + ", accessKey=***, secretKey=***, apiUrl=" + apiUrl
                + ", redirectUrl=" + redirectUrl + ", ipnUrl=" + ipnUrl + "]";
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
