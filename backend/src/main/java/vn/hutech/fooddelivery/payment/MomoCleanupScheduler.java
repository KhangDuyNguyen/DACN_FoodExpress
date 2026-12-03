package vn.hutech.fooddelivery.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Moi phut hoi MoMo cac don MoMo cho thanh toan qua lau (MomoService.settleExpiredPayments).
 * Yeu cau hoan tien (ca VNPay va MoMo) do VnPayCleanupScheduler gui.
 * Bat mac dinh; tat bang app.momo.cleanup.enabled=false (bien moi truong MOMO_CLEANUP_ENABLED=false).
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(prefix = "app.momo.cleanup", name = "enabled", havingValue = "true", matchIfMissing = true)
public class MomoCleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(MomoCleanupScheduler.class);

    private final MomoService momoService;

    public MomoCleanupScheduler(MomoService momoService) {
        this.momoService = momoService;
    }

    @Scheduled(fixedDelayString = "${app.momo.cleanup.delay-ms:60000}",
            initialDelayString = "${app.momo.cleanup.initial-delay-ms:60000}")
    public void settleExpiredPayments() {
        try {
            int settled = momoService.settleExpiredPayments();
            if (settled > 0) {
                log.info("Da xu ly {} giao dich MoMo cho qua lau", settled);
            }
        } catch (RuntimeException ex) {
            log.error("Loi khi xu ly giao dich MoMo cho qua lau", ex);
        }
    }
}
