USE advisor_unified_v3;

-- Monetary entries remain unique on (account_id,fee_day) in trade_advice_accrual.
-- Preserve the basis of every uncharged correction separately from actual debits.
CREATE TABLE IF NOT EXISTS wm_accrual_source (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    accrual_id BIGINT NOT NULL,
    source_mode VARCHAR(16) NOT NULL,
    rule_revision INT NOT NULL,
    run_id BIGINT,
    actor_id BIGINT NOT NULL,
    asset_base DECIMAL(20,6) NOT NULL,
    accrued DECIMAL(24,12) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_source(accrual_id,id),
    FOREIGN KEY (accrual_id) REFERENCES trade_advice_accrual(id),
    FOREIGN KEY (run_id) REFERENCES wm_close_run(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
