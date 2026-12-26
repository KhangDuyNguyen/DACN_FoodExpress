package vn.hutech.fooddelivery.common;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

class OrderTimeTest {
    @Test void clockAndDayBoundary() {
        assertEquals(LocalDateTime.parse("2026-12-14T22:31:32"),
                OrderTime.readInstant(Instant.parse("2026-12-14T15:31:32Z")));
        var next = LocalDate.parse("2026-12-15");
        var start = Instant.ofEpochSecond(OrderTime.dayStart(next));
        assertEquals(Instant.parse("2026-12-14T17:00:00Z"), start);
        assertEquals(next.minusDays(1), OrderTime.readInstant(start.minusSeconds(1)).toLocalDate());
        assertEquals(next.atStartOfDay(), OrderTime.readInstant(start));
        assertNull(OrderTime.dayStart(null));
    }
}
