ALTER TABLE category
    ADD COLUMN user_id BIGINT NULL REFERENCES fintrack_user(id);

DROP INDEX uq_category_name_ci;

CREATE UNIQUE INDEX uq_category_system_name_ci
    ON category (LOWER(name))
    WHERE user_id IS NULL;

CREATE UNIQUE INDEX uq_category_user_name_ci
    ON category (user_id, LOWER(name))
    WHERE user_id IS NOT NULL;

ALTER TABLE categorization_rule
    ADD COLUMN user_id BIGINT NULL REFERENCES fintrack_user(id);

DROP INDEX uq_categorization_rule_pattern_ci;

CREATE UNIQUE INDEX uq_categorization_rule_system_pattern_ci
    ON categorization_rule (LOWER(merchant_pattern))
    WHERE user_id IS NULL;

CREATE UNIQUE INDEX uq_categorization_rule_user_pattern_ci
    ON categorization_rule (user_id, LOWER(merchant_pattern))
    WHERE user_id IS NOT NULL;

CREATE INDEX idx_categorization_rule_user_active_priority
    ON categorization_rule (user_id, active, priority, id);

INSERT INTO categorization_rule (merchant_pattern, category_id, priority)
SELECT seed.merchant_pattern, category.id, seed.priority
FROM (
    VALUES
        ('RENT', 'Housing', 35),
        ('MORTGAGE', 'Housing', 35),
        ('APARTMENT', 'Housing', 35),
        ('HOA', 'Housing', 35)
) AS seed (merchant_pattern, category_name, priority)
JOIN category
  ON LOWER(category.name) = LOWER(seed.category_name)
 AND category.user_id IS NULL;
