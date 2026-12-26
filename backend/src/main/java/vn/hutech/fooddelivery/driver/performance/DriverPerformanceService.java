package vn.hutech.fooddelivery.driver.performance;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DriverPerformanceService {
    private final DriverPerformanceRepository repository;

    public DriverPerformanceService(DriverPerformanceRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DriverPerformanceRepository.Performance forUser(long userId) {
        return repository.forUser(userId);
    }
}
