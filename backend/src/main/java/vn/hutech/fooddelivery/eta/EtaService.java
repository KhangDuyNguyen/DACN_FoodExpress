package vn.hutech.fooddelivery.eta;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import vn.hutech.fooddelivery.ai.AiServiceClient;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiEtaFeatures;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiEtaHistoryRow;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiEtaRequest;
import vn.hutech.fooddelivery.common.ForbiddenException;
import vn.hutech.fooddelivery.common.NotFoundException;
import vn.hutech.fooddelivery.eta.EtaRepository.OrderForEta;
import vn.hutech.fooddelivery.eta.EtaRepository.StoredPrediction;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Du doan thoi gian giao: xem truoc o trang thanh toan, luu luc don vao bep, hien o trang theo doi don. */
@Service
public class EtaService {

    private static final Logger log = LoggerFactory.getLogger(EtaService.class);

    static final int HISTORY_LIMIT = 2000;
    static final Set<String> ACTIVE = Set.of("PLACED", "ACCEPTED", "PREPARING", "READY_FOR_PICKUP", "PICKED_UP",
            "DELIVERING");

    private final EtaRepository repository;
    private final AiServiceClient aiClient;
    private final TransactionTemplate newTransaction;
    private final long historyCacheMillis;
    // Lich su don da giao doc lai toi da moi historyCacheMillis (truy van nang, xem truoc goi nhieu lan)
    private volatile CachedHistory cachedHistory;

    public EtaService(EtaRepository repository, AiServiceClient aiClient, PlatformTransactionManager transactionManager,
                      @Value("${app.eta.history-cache-seconds:300}") long historyCacheSeconds) {
        this.repository = repository;
        this.aiClient = aiClient;
        this.newTransaction = new TransactionTemplate(transactionManager);
        // Goi tu listener AFTER_COMMIT: phai ghi trong transaction moi, neu khong se khong duoc commit
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.historyCacheMillis = historyCacheSeconds * 1000;
    }

    /** Thoi gian giao du kien cho gio hien tai cua khach (trang thanh toan). Gio trong thi empty. */
    public Optional<EtaEstimate> estimateForCart(long userId, BigDecimal distanceKm) {
        return repository.findCart(userId).map(cart -> {
            int[] now = repository.currentHourAndWeekday();
            return estimate(new AiEtaFeatures(km(distanceKm), repository.findPrepMinutes(cart.restaurantId()),
                    cart.itemCount(), repository.countActiveOrders(cart.restaurantId(), 0), now[0], now[1]));
        });
    }

    /** Du doan cho don vua vao bep va luu lai. Da co du doan thi giu ban cu (moc tinh la luc vao bep). */
    public void predictAndStore(long orderId) {
        repository.findOrder(orderId).ifPresent(this::predictAndStore);
    }

    /** Don giao xong: ghi so phut thuc te de do sai so cua du doan. */
    public void recordDelivered(long orderId) {
        newTransaction.executeWithoutResult(status -> repository.recordActualMinutes(orderId));
    }

    /** ETA cua 1 don cho trang theo doi. Khach chi xem duoc don cua minh. */
    public OrderEtaResponse getForCustomer(long customerId, long orderId) {
        OrderForEta order = repository.findOrder(orderId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng"));
        if (order.customerId() != customerId) {
            throw new ForbiddenException("Bạn không có quyền xem đơn hàng này");
        }
        boolean active = ACTIVE.contains(order.status());
        Optional<StoredPrediction> stored = repository.findPrediction(orderId);
        if (stored.isEmpty() && active) {
            // Luc vao bep chua du doan duoc (vd loi tam thoi): du doan bu ngay bay gio
            predictAndStore(order);
            stored = repository.findPrediction(orderId);
        }
        return stored.map(p -> OrderEtaResponse.of(order, p, active))
                .orElseGet(() -> OrderEtaResponse.none(order.id(), order.status()));
    }

    EtaEstimate estimate(AiEtaFeatures features) {
        return aiClient.requestEta(new AiEtaRequest(features, history()))
                .map(EtaEstimate::from)
                .orElseGet(() -> EtaEstimate.fallback(features));
    }

    private void predictAndStore(OrderForEta order) {
        if (!ACTIVE.contains(order.status())) {
            return;
        }
        EtaEstimate estimate = estimate(new AiEtaFeatures(km(order.distanceKm()),
                repository.findPrepMinutes(order.restaurantId()), order.itemCount(),
                repository.countActiveOrders(order.restaurantId(), order.id()), order.hourOfDay(), order.weekday()));
        Boolean saved = newTransaction.execute(status -> repository.savePrediction(order.id(), estimate));
        if (Boolean.TRUE.equals(saved)) {
            log.info("Du doan giao don {} trong {} phut ({})", order.id(), estimate.minutes(), estimate.method());
        }
    }

    private List<AiEtaHistoryRow> history() {
        CachedHistory current = cachedHistory;
        long now = System.currentTimeMillis();
        if (current != null && now - current.loadedAtMillis() < historyCacheMillis) {
            return current.rows();
        }
        List<AiEtaHistoryRow> rows = repository.findDeliveredHistory(HISTORY_LIMIT);
        cachedHistory = new CachedHistory(rows, now);
        return rows;
    }

    private static double km(BigDecimal distanceKm) {
        return distanceKm == null ? 0 : distanceKm.doubleValue();
    }

    private record CachedHistory(List<AiEtaHistoryRow> rows, long loadedAtMillis) {}
}
