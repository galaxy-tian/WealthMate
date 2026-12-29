USE advisor_unified_v3;
CREATE TABLE IF NOT EXISTS wm_rule_version(
 product_id BIGINT NOT NULL, revision INT NOT NULL, status VARCHAR(20) NOT NULL,
 payload JSON NOT NULL, created_by BIGINT NOT NULL, approved_by BIGINT,
 created_at DATETIME DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 PRIMARY KEY(product_id, revision), INDEX ix_rules(product_id,status),
 FOREIGN KEY(product_id) REFERENCES portfolio_product(id)
);
CREATE TABLE IF NOT EXISTS wm_order_rule (
 order_id BIGINT PRIMARY KEY, product_id BIGINT NOT NULL,revision INT NOT NULL, captured_at DATETIME DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(order_id) REFERENCES trade_order(id)
);
-- Backfill only explicitly configured advisory rates. Do not synthesize constituent tariffs.
INSERT IGNORE INTO trade_fee_policy(product_id,cycle_months,effective_from,annual_rate)
SELECT product_id,1,(SELECT MAX(nav_date) FROM ua_nav),advisory_fee_rate
FROM portfolio_product_rule WHERE status='ACTIVE' AND advisory_fee_rate BETWEEN 0 AND 1;