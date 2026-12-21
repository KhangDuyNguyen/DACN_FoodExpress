-- Run only with a read-only account, after Flyway 16. Save one JSON line privately.
-- No coordinates, credentials, order content, or user contact fields.
SELECT JSON_OBJECT(
  'database', DATABASE(),
  'observed_utc', DATE_FORMAT(UTC_TIMESTAMP(6), '%Y-%m-%dT%H:%i:%s.%fZ'),
  'successes', (SELECT COUNT(*) FROM flyway_schema_history WHERE success=1 AND type='SQL'),
  'failures', (SELECT COUNT(*) FROM flyway_schema_history WHERE success=0),
  'routing_crc', (SELECT checksum FROM flyway_schema_history
                  WHERE script='V20261215_01__routing_quota.sql' AND success=1),
  'reconciled', (SELECT CAST(reconciled AS UNSIGNED) FROM routing_quota_guard WHERE id=1),
  'latest_day', (SELECT DATE_FORMAT(latest_day, '%Y-%m-%d') FROM routing_quota_guard WHERE id=1),
  'slot_count', (SELECT COUNT(*) FROM routing_quota_slot),
  'busy_slots', (SELECT COUNT(*) FROM routing_quota_slot WHERE reservation_id IS NOT NULL),
  'open_orders', (SELECT COUNT(*) FROM orders WHERE status NOT IN ('DELIVERED','CANCELLED','REJECTED')),
  'daily', COALESCE((SELECT JSON_ARRAYAGG(JSON_ARRAY(
             DATE_FORMAT(quota_day, '%Y-%m-%d'),subject_id,used_count)) FROM routing_daily_quota), JSON_ARRAY()),
  'orders', COALESCE((SELECT JSON_ARRAYAGG(JSON_ARRAY(
             order_id,used_count,DATE_FORMAT(last_reserved_at, '%Y-%m-%dT%H:%i:%s.%fZ')))
             FROM routing_order_quota), JSON_ARRAY())
) AS private_routing_inventory;
