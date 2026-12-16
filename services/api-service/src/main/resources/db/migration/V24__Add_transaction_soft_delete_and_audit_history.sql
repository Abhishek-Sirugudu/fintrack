ALTER TABLE financial_transaction
    ADD COLUMN deleted_at TIMESTAMP NULL;

CREATE INDEX idx_financial_transaction_active
    ON financial_transaction (account_id, transaction_date DESC, id DESC)
    WHERE deleted_at IS NULL;

CREATE TABLE financial_transaction_audit (
    id BIGSERIAL PRIMARY KEY,
    transaction_id BIGINT NOT NULL REFERENCES financial_transaction(id),
    user_id BIGINT NOT NULL REFERENCES fintrack_user(id),
    action VARCHAR(30) NOT NULL,
    old_account_id BIGINT,
    new_account_id BIGINT,
    old_category_id BIGINT,
    new_category_id BIGINT,
    old_transaction_type VARCHAR(20),
    new_transaction_type VARCHAR(20),
    old_amount NUMERIC(19, 2),
    new_amount NUMERIC(19, 2),
    old_merchant VARCHAR(200),
    new_merchant VARCHAR(200),
    old_description VARCHAR(500),
    new_description VARCHAR(500),
    old_transaction_date DATE,
    new_transaction_date DATE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_financial_transaction_audit_tx
    ON financial_transaction_audit (transaction_id, created_at DESC);
