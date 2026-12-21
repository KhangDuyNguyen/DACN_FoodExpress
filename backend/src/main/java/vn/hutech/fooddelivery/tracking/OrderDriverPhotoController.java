package vn.hutech.fooddelivery.tracking;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.hutech.fooddelivery.driver.avatar.DriverAvatarService;
import vn.hutech.fooddelivery.driver.avatar.LocalAvatarStorage;
import vn.hutech.fooddelivery.security.AuthUser;

/** Order-scoped photo only. Neither driver identifiers nor storage paths come from the client. */
@RestController
public class OrderDriverPhotoController {
    private final NamedParameterJdbcTemplate jdbc;
    private final LocalAvatarStorage storage;

    public OrderDriverPhotoController(NamedParameterJdbcTemplate jdbc, LocalAvatarStorage storage) {
        this.jdbc = jdbc;
        this.storage = storage;
    }

    @GetMapping(value = "/api/orders/{orderId}/driver-photo", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> photo(@AuthenticationPrincipal AuthUser user, @PathVariable long orderId)
            throws IOException {
        var asset = jdbc.query("""
                SELECT u.avatar_url FROM orders o JOIN drivers d ON d.id = o.driver_id
                JOIN users u ON u.id = d.user_id
                WHERE o.id = :id AND o.customer_id = :customer AND u.avatar_url IS NOT NULL
                  AND o.status IN ('PLACED','ACCEPTED','PREPARING','READY_FOR_PICKUP','DELIVERING','DELIVERED')
                """, Map.of("id", orderId, "customer", user.id()), (rs, i) -> rs.getString("avatar_url"))
                .stream().filter(url -> url.startsWith(DriverAvatarService.PREFIX))
                .map(url -> url.substring(DriverAvatarService.PREFIX.length()))
                .filter(id -> id.matches("[a-f0-9]{32}[.]jpg")).findFirst().orElse(null);
        if (asset == null) return ResponseEntity.notFound().build();
        try {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .contentType(MediaType.IMAGE_JPEG).body(storage.read(asset));
        } catch (NoSuchFileException missing) {
            return ResponseEntity.notFound().build();
        }
    }
}
