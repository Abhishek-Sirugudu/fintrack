ALTER TABLE transaction_import
    ADD COLUMN files_expired_at TIMESTAMPTZ;

CREATE INDEX idx_refresh_token_expires_revoked
    ON refresh_token (expires_at, revoked_at);

CREATE INDEX idx_outbox_event_published_retention
    ON outbox_event (status, published_at);

CREATE INDEX idx_processed_message_processed_at
    ON processed_message (processed_at);

CREATE INDEX idx_account_security_token_expires_used
    ON account_security_token (expires_at, used_at);
