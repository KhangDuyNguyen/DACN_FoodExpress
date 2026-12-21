-- No activation until the operator reconciles the prior deployment.
-- The admission service uses UTC_TIMESTAMP(6) and the Asia/Ho_Chi_Minh day.
CREATE TABLE routing_quota_guard (
    id TINYINT UNSIGNED NOT NULL PRIMARY KEY CHECK (id = 1),
    reconciled BOOLEAN NOT NULL DEFAULT FALSE,
    latest_day DATE NULL,
    CHECK (reconciled = 0 OR (reconciled = 1 AND latest_day IS NOT NULL))
) ENGINE=InnoDB;

CREATE TABLE routing_daily_quota (
    quota_day DATE NOT NULL,
    subject_id BIGINT UNSIGNED NOT NULL COMMENT '0 global, otherwise customer ID',
    used_count TINYINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (quota_day, subject_id),
    CHECK (used_count <= IF(subject_id = 0, 50, 15))
) ENGINE=InnoDB;

CREATE TABLE routing_order_quota (
    order_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
    used_count TINYINT UNSIGNED NOT NULL DEFAULT 0 CHECK (used_count <= 10),
    last_reserved_at DATETIME(6) NULL,
    CHECK (used_count = 0 OR last_reserved_at IS NOT NULL)
) ENGINE=InnoDB;

CREATE TABLE routing_quota_slot (
    slot_id TINYINT UNSIGNED NOT NULL PRIMARY KEY CHECK (slot_id BETWEEN 1 AND 4),
    reservation_id CHAR(36) CHARACTER SET ascii UNIQUE,
    customer_id BIGINT UNSIGNED UNIQUE,
    order_id BIGINT UNSIGNED UNIQUE,
    expires_at DATETIME(6) NULL,
    CHECK ((reservation_id IS NULL AND customer_id IS NULL AND order_id IS NULL AND expires_at IS NULL)
        OR (reservation_id IS NOT NULL AND customer_id IS NOT NULL AND order_id IS NOT NULL AND expires_at IS NOT NULL))
) ENGINE=InnoDB;

INSERT INTO routing_quota_slot (slot_id) VALUES (1), (2), (3), (4);
INSERT INTO routing_quota_guard (id) VALUES (1);
