ALTER TABLE notification
    ALTER COLUMN transaction_id DROP NOT NULL;

ALTER TABLE notification
    ADD COLUMN budget_version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE notification
    DROP CONSTRAINT uq_notification_threshold;

ALTER TABLE notification
    ADD CONSTRAINT uq_notification_threshold
        UNIQUE (user_id, category_id, budget_month, notification_type, budget_version);
