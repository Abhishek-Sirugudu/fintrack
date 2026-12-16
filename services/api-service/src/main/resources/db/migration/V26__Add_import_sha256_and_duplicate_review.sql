ALTER TABLE transaction_import
    ADD COLUMN file_sha256 VARCHAR(64);

CREATE INDEX idx_transaction_import_account_sha256
    ON transaction_import (account_id, file_sha256)
    WHERE file_sha256 IS NOT NULL;

ALTER TABLE financial_transaction
    ADD COLUMN needs_review BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_financial_transaction_lookalike
    ON financial_transaction (account_id, transaction_date, transaction_type, amount)
    WHERE deleted_at IS NULL;
