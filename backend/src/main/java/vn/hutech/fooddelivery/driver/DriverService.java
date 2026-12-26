package vn.hutech.fooddelivery.driver;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import vn.hutech.fooddelivery.common.BadRequestException;
import vn.hutech.fooddelivery.common.ConflictException;
import vn.hutech.fooddelivery.common.ForbiddenException;
import vn.hutech.fooddelivery.common.NotFoundException;
import vn.hutech.fooddelivery.driver.dto.DriverProfileResponse;
import vn.hutech.fooddelivery.driver.dto.UpdateDriverProfileRequest;
import vn.hutech.fooddelivery.driver.dto.DriverLocationRequest;
import vn.hutech.fooddelivery.driver.dto.DriverLocationResponse;
import vn.hutech.fooddelivery.driver.dto.DriverStatusRequest;
import vn.hutech.fooddelivery.driver.dto.DriverStatusResponse;
import vn.hutech.fooddelivery.tracking.OrderTrackingLocationSavedEvent;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;

@Service
public class DriverService {
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public java.util.Map<String, Boolean> getEditPermission(long userId) {
        profileEditGuard.lockIfDriver(userId);
        return java.util.Map.of("allowed", true);
    }

    private final DriverRepository driverRepository;
    private final DriverLocationRepository driverLocationRepository;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Autowired
    public DriverService(DriverRepository driverRepository, DriverLocationRepository driverLocationRepository,
                         ApplicationEventPublisher events) {
        this(driverRepository, driverLocationRepository, events, Clock.systemDefaultZone());
    }

    DriverService(DriverRepository driverRepository, DriverLocationRepository driverLocationRepository,
                  ApplicationEventPublisher events, Clock clock) {
        this.driverRepository = driverRepository;
        this.driverLocationRepository = driverLocationRepository;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DriverProfileResponse getProfile(long userId) {
        return driverRepository.findProfileByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hồ sơ tài xế"));
    }

    @Autowired private DriverProfileEditGuard profileEditGuard;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DriverProfileResponse updateProfile(long userId, UpdateDriverProfileRequest request) {
        profileEditGuard.lockIfDriver(userId);
        DriverProfileResponse profile = getProfile(userId);
        if (!Set.of("PENDING", "APPROVED", "REJECTED").contains(profile.status()))
            throw new ForbiddenException("Trạng thái quản trị hiện tại không cho phép đổi phương tiện");
        if (!Set.of("MOTORBIKE", "CAR").contains(request.vehicleType()))
            throw new BadRequestException("Vui lòng chọn xe máy hoặc ô tô");
        if (request.vehicleType().equals(profile.vehicleType())
                && java.util.Objects.equals(request.licensePlate(), profile.licensePlate())) return profile;
        int updated = driverRepository.updateVehicleForReview(userId, request.vehicleType(), request.licensePlate(), profile.status());
        if (updated != 1) throw new ConflictException("Hồ sơ đã thay đổi. Vui lòng tải lại");
        return getProfile(userId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public DriverLocationResponse recordLocation(long userId, DriverLocationRequest request) {
        // Lock Order before Driver, including READY_FOR_PICKUP orders that could start delivery.
        var lockedOrderIds = new HashSet<>(driverLocationRepository.lockActiveOrderIds(userId));
        long driverId = driverRepository.findIdByUserIdForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hồ sơ tài xế"));
        Long trackingOrderId = findTrackingOrderId(driverId, lockedOrderIds);
        var lat = request.lat().setScale(7, RoundingMode.HALF_UP);
        var lng = request.lng().setScale(7, RoundingMode.HALF_UP);
        // drivers.last_location_at la DATETIME(0); dung cung thoi diem cho ca hai bang.
        var recordedAt = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        driverLocationRepository.insert(driverId, trackingOrderId, lat, lng, recordedAt);
        if (driverRepository.updateLocation(driverId, lat, lng, recordedAt) != 1) {
            throw new NotFoundException("Không tìm thấy hồ sơ tài xế");
        }
        if (trackingOrderId != null) {
            events.publishEvent(new OrderTrackingLocationSavedEvent(trackingOrderId, lat, lng, recordedAt));
        }
        return new DriverLocationResponse(lat, lng, recordedAt);
    }

    private Long findTrackingOrderId(long driverId, Set<Long> lockedOrderIds) {
        Long deliveringOrderId = null;
        for (var order : driverLocationRepository.findActiveOrders(driverId)) {
            // Accept may have committed while we waited for Driver. An INSERT with a new order ID
            // would acquire its foreign-key lock after Driver, so leave this fix unlinked.
            if (!lockedOrderIds.contains(order.id())) {
                return null;
            }
            if ("DELIVERING".equals(order.status())) {
                if (deliveringOrderId != null) {
                    return null;
                }
                deliveringOrderId = order.id();
            }
        }
        return deliveringOrderId;
    }

    // Independent READ_COMMITTED avoids inheriting an earlier caller snapshot.
    // Driver is the shared mutex with Accept; never lock Order after Driver here.
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public DriverStatusResponse updateStatus(long userId, DriverStatusRequest request) {
        // Giu khoa den khi commit: Admin/location request khong chen thay doi giua kiem tra va UPDATE.
        var driver = driverRepository.findStatusByUserIdForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hồ sơ tài xế"));
        boolean online = request.isOnline();
        if (online) {
            if (!"APPROVED".equals(driver.approvalStatus())) {
                throw new ForbiddenException("Chỉ tài xế APPROVED được bật nhận đơn");
            }
            if (!validCoordinate(driver.lat(), 90) || !validCoordinate(driver.lng(), 180)
                    || driver.lastLocationAt() == null) {
                throw new ConflictException("Chưa có vị trí hợp lệ. Vui lòng gửi vị trí trước khi bật nhận đơn");
            }
            // Cung gio Backend va do chinh xac giay nhu POST Location/DATETIME(0).
            var now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
            if (driver.lastLocationAt().isAfter(now)) {
                throw new ConflictException("Thời gian vị trí nằm trong tương lai. Vui lòng gửi lại vị trí");
            }
            if (driver.lastLocationAt().isBefore(now.minusSeconds(60))) {
                throw new ConflictException("Vị trí đã cũ quá 60 giây. Vui lòng gửi vị trí mới");
            }
        }
        if (driver.isOnline() == online) {
            return new DriverStatusResponse(driver.isOnline());
        }
        if (!online && driverRepository.hasActiveOrder(driver.id())) {
            throw new ConflictException("Tài xế đang thực hiện đơn hàng, chưa thể tắt nhận đơn");
        }
        if (driverRepository.updateOnline(driver.id(), online) != 1) {
            throw new ConflictException("Không thể cập nhật trạng thái. Vui lòng tải lại hồ sơ");
        }
        return new DriverStatusResponse(online);
    }

    private static boolean validCoordinate(BigDecimal value, int limit) {
        return value != null && value.abs().compareTo(BigDecimal.valueOf(limit)) <= 0;
    }
}
