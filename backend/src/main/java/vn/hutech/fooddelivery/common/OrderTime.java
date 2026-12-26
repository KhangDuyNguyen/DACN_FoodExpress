package vn.hutech.fooddelivery.common;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Order DATETIME values follow the MySQL clock (NOW). Select UNIX_TIMESTAMP in
 * the storage session, then expose Vietnam wall time to existing ISO clients. */
public final class OrderTime {
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private OrderTime() {}

    public static LocalDateTime read(ResultSet rs, String epochColumn) throws SQLException {
        var value = rs.getBigDecimal(epochColumn);
        return value == null ? null : readInstant(Instant.ofEpochSecond(value.longValueExact()));
    }

    public static LocalDateTime readInstant(Instant instant) {
        return LocalDateTime.ofInstant(instant, VN);
    }

    public static Long dayStart(LocalDate date) {
        return date == null ? null : date.atStartOfDay(VN).toEpochSecond();
    }
}
