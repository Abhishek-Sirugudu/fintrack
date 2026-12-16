ALTER TABLE refresh_token
    ADD COLUMN family_id UUID NOT NULL DEFAULT gen_random_uuid();

CREATE INDEX idx_refresh_token_family_id
    ON refresh_token (family_id);

ALTER TABLE fintrack_user
    ADD COLUMN token_version INTEGER NOT NULL DEFAULT 0;
