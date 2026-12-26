package vn.hutech.fooddelivery.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Moi phut huy cac don VietQR qua han chua co tien (VietQrService.expireUnpaidOrders).
 * Bat mac dinh; tat bang app.vietqr.cleanup.enabled=false (bien moi truong VIETQR_CLEANUP_ENABLED=false).
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(prefix = "app.vietqr.cleanup", name = "enabled", havingValue = "true", matchIfMissing = true)
public class VietQrCleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(VietQrCleanupScheduler.class);

    private final VietQrService vietQrService;

    public VietQrCleanupScheduler(VietQrService vietQrService) {
        this.vietQrService = vietQrService;
    }

    @Scheduled(fixedDelayString = "${app.vietqr.cleanup.delay-ms:60000}",
            initialDelayString = "${app.vietqr.cleanup.initial-delay-ms:60000}")
    public void expireUnpaidOrders() {
        try {
            int expired = vietQrService.expireUnpaidOrders();
            if (expired > 0) {
                log.info("Da huy {} don VietQR qua han thanh toan", expired);
            }
        } catch (RuntimeException ex) {
            log.error("Loi khi huy don VietQR qua han", ex);
        }
    }
}
