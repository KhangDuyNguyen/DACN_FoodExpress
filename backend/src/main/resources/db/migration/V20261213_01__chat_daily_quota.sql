CREATE TABLE chat_daily_quota (
    quota_day DATE NOT NULL,
    subject_type ENUM('global','user','ip') NOT NULL,
    subject_hash BINARY(32) NOT NULL,
    used_count INT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (quota_day, subject_type, subject_hash)
) ENGINE=InnoDB;
