CREATE TABLE notification_preference (
    user_id BIGINT PRIMARY KEY REFERENCES fintrack_user(id) ON DELETE CASCADE,
    email_alerts_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    email_on_warning BOOLEAN NOT NULL DEFAULT TRUE,
    email_on_exceeded BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE notification_email_delivery (
    id BIGSERIAL PRIMARY KEY,
    notification_id BIGINT NOT NULL UNIQUE REFERENCES notification(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES fintrack_user(id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_error VARCHAR(500),
    sent_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notification_email_delivery_pending
    ON notification_email_delivery (status, next_attempt_at);
