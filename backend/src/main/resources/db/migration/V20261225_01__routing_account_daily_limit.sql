-- Keep existing debits. Replace both bounds atomically on MySQL 8.4.
ALTER TABLE routing_daily_quota
    DROP CHECK routing_daily_quota_chk_1,
    ADD CONSTRAINT chk_routing_daily_subject_limit
        CHECK (used_count <= IF(subject_id = 0, 50, 30));
