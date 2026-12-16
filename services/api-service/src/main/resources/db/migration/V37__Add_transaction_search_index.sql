CREATE INDEX idx_financial_transaction_merchant_lower_active
    ON financial_transaction (LOWER(merchant))
    WHERE deleted_at IS NULL;
