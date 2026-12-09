package vn.hutech.fooddelivery.driver;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.hutech.fooddelivery.common.ConflictException;
import vn.hutech.fooddelivery.common.NotFoundException;
import java.util.Map;

/** Serialize edits with Online, Assignment creation/acceptance and Admin Driver writes.
 * Never acquire an Order lock after Driver: read the committed predicates without locks.
 * Caller must use READ_COMMITTED and keep this transaction open through the mutation.
 */
@Component
public class DriverProfileEditGuard {
    private final NamedParameterJdbcTemplate jdbc;
    public DriverProfileEditGuard(NamedParameterJdbcTemplate jdbc) { this.jdbc=jdbc; }

    @Transactional(propagation=Propagation.MANDATORY)
    public void lockIfDriver(long userId) {
        var roles=jdbc.queryForList("SELECT role FROM users WHERE id=:id",Map.of("id",userId),String.class);
        if(roles.isEmpty()) throw new NotFoundException("Không tìm thấy người dùng");
        if(!"DRIVER".equals(roles.getFirst())) return;
        var rows=jdbc.queryForList("SELECT id, is_online FROM drivers WHERE user_id=:id FOR UPDATE",Map.of("id",userId));
        if(rows.isEmpty()) throw new NotFoundException("Không tìm thấy hồ sơ tài xế");
        // Driver -> User only; never lock an Order after either lock. Revalidate the
        // account after waiting for Driver, and serialize with account locking.
        var users=jdbc.queryForList("SELECT role,status FROM users WHERE id=:id FOR UPDATE",Map.of("id",userId));
        if(users.isEmpty() || !"DRIVER".equals(users.getFirst().get("role")) || !"ACTIVE".equals(users.getFirst().get("status")))
            throw new vn.hutech.fooddelivery.common.UnauthorizedException("Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại");
        long driverId=((Number)rows.getFirst().get("id")).longValue();
        Object online=rows.getFirst().get("is_online");
        if(Boolean.TRUE.equals(online) || online instanceof Number n && n.intValue()!=0)
            throw new ConflictException("Vui lòng chuyển Offline trước khi chỉnh sửa hồ sơ");
        if(Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM orders WHERE driver_id=:id AND status NOT IN ('DELIVERED','CANCELLED','REJECTED'))",Map.of("id",driverId),Boolean.class)))
            throw new ConflictException("Bạn đang có đơn hàng hoạt động, chưa thể chỉnh sửa hồ sơ");
        if(Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM order_assignments WHERE driver_id=:id AND status='OFFERED')",Map.of("id",driverId),Boolean.class)))
            throw new ConflictException("Bạn đang có lời mời nhận đơn chờ xử lý, chưa thể chỉnh sửa hồ sơ");
    }
}
