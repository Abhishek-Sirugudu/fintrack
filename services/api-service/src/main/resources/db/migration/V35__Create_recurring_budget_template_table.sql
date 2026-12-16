CREATE TABLE recurring_budget_template (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES fintrack_user(id) ON DELETE CASCADE,
    category_id BIGINT NOT NULL REFERENCES category(id),
    amount DECIMAL(19, 2) NOT NULL CHECK (amount > 0),
    warning_threshold_percentage INTEGER NOT NULL DEFAULT 80 CHECK (warning_threshold_percentage BETWEEN 1 AND 100),
    start_month DATE NOT NULL,
    end_month DATE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_recurring_budget_user_category_active
    ON recurring_budget_template (user_id, category_id)
    WHERE active = TRUE;

CREATE INDEX idx_recurring_budget_template_active_months
    ON recurring_budget_template (active, start_month, end_month);

ALTER TABLE budget
    ADD COLUMN template_id BIGINT REFERENCES recurring_budget_template(id) ON DELETE SET NULL;
