package vn.hutech.fooddelivery.order;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;

/**
 * Repository for querying active delivery orders.
 * Optimized for tracking banner use case.
 */
@Repository
public class ActiveDeliveryRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public ActiveDeliveryRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Find most recent DELIVERING order for customer.
     * Returns null if no active delivery order exists.
     */
    public Optional<ActiveDeliveryResponse> findActiveDeliveryOrder(long customerId) {
        String sql = """
                SELECT 
                    o.id as order_id,
                    o.code as order_code,
                    o.status,
                    o.delivery_address,
                    o.distance_km,
                    r.name as restaurant_name,
                    d.id as driver_id,
                    d.full_name as driver_name,
                    d.phone as driver_phone,
                    d.vehicle_type,
                    d.license_plate,
                    p.predicted_minutes,
                    p.remaining_minutes
                FROM orders o
                JOIN restaurants r ON o.restaurant_id = r.id
                LEFT JOIN drivers d ON o.driver_id = d.id
                LEFT JOIN delivery_time_predictions p ON o.id = p.order_id
                WHERE o.customer_id = :customerId 
                  AND o.status = 'DELIVERING'
                ORDER BY o.created_at DESC
                LIMIT 1
                """;

        return jdbc.query(sql, Map.of("customerId", customerId), rs -> {
            if (!rs.next()) {
                return Optional.empty();
            }

            // Driver info (null if self-delivery)
            ActiveDeliveryResponse.DriverInfo driver = null;
            Long driverId = rs.getObject("driver_id", Long.class);
            if (driverId != null) {
                driver = new ActiveDeliveryResponse.DriverInfo(
                        rs.getString("driver_name"),
                        rs.getString("driver_phone"),
                        rs.getString("vehicle_type"),
                        rs.getString("license_plate")
                );
            }

            // ETA info (null if not available)
            ActiveDeliveryResponse.EtaInfo eta = null;
            Integer remainingMinutes = rs.getObject("remaining_minutes", Integer.class);
            if (remainingMinutes != null && remainingMinutes > 0) {
                double distanceKm = rs.getDouble("distance_km");
                eta = new ActiveDeliveryResponse.EtaInfo(
                        remainingMinutes,
                        Math.round(distanceKm * 10.0) / 10.0  // Round to 1 decimal
                );
            }

            return Optional.of(new ActiveDeliveryResponse(
                    rs.getLong("order_id"),
                    rs.getString("order_code"),
                    rs.getString("status"),
                    driver,
                    rs.getString("delivery_address"),
                    rs.getString("restaurant_name"),
                    eta
            ));
        });
    }
}
