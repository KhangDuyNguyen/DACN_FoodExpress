package vn.hutech.fooddelivery.order;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.hutech.fooddelivery.common.NotFoundException;

import java.util.Optional;

/**
 * Service for fetching active delivery order information.
 * Used by tracking banner to show customer's current delivery status.
 */
@Service
public class ActiveDeliveryService {
    private final ActiveDeliveryRepository repository;

    public ActiveDeliveryService(ActiveDeliveryRepository repository) {
        this.repository = repository;
    }

    /**
     * Find customer's most recent active delivery order.
     * Returns Optional.empty() if no order is currently being delivered.
     * 
     * @param customerId Customer ID
     * @return Active delivery order or empty if none
     */
    @Transactional(readOnly = true)
    public Optional<ActiveDeliveryResponse> findActiveDelivery(long customerId) {
        return repository.findActiveDeliveryOrder(customerId);
    }
}
