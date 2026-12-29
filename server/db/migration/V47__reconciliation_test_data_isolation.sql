ALTER TABLE wealth_account
    ADD COLUMN is_test_data TINYINT(1) NOT NULL DEFAULT 0 AFTER status;

CREATE INDEX idx_wealth_account_test_data ON wealth_account (is_test_data, id);

UPDATE wealth_account
SET is_test_data = 1,
    updated_at = CURRENT_TIMESTAMP
WHERE account_no LIKE 'E2E\_%'
   OR account_no LIKE 'TEST\_%'
   OR account_no LIKE 'DEMO\_%'
   OR customer_no LIKE 'CUST_E2E\_%'
   OR customer_no LIKE 'E2E\_%'
   OR customer_no LIKE 'TEST\_%'
   OR customer_no LIKE 'DEMO\_%'
   OR customer_name LIKE 'E2E%'
   OR customer_name LIKE 'TEST%'
   OR customer_name LIKE 'DEMO%'
   OR customer_name LIKE '%Trace Test%';

CREATE INDEX idx_trade_reconciliation_issue_risk_level ON trade_reconciliation_issue (risk_level);
CREATE INDEX idx_trade_reconciliation_issue_discovered_at ON trade_reconciliation_issue (discovered_at);
CREATE INDEX idx_trade_reconciliation_issue_status_risk ON trade_reconciliation_issue (status, risk_level);
