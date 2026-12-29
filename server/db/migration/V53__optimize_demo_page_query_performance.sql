-- Optimize TASK4 demo page list queries.
-- Idempotent for Kingbase/PostgreSQL-compatible execution.

CREATE INDEX IF NOT EXISTS idx_portfolio_product_status_code
    ON portfolio_product (status, product_code);

CREATE INDEX IF NOT EXISTS idx_product_performance_product_date_id
    ON product_performance (product_id, performance_date, id);

CREATE INDEX IF NOT EXISTS idx_portfolio_risk_metric_product_date_id
    ON portfolio_product_risk_metric (product_id, calculation_date, id);

CREATE INDEX IF NOT EXISTS idx_transaction_flow_customer_account_time
    ON transaction_flow (customer_id, account_id, flow_time, id);

CREATE INDEX IF NOT EXISTS idx_transaction_flow_account_time
    ON transaction_flow (account_id, flow_time, id);

CREATE INDEX IF NOT EXISTS idx_wealth_account_customer_status_asset
    ON wealth_account (customer_id, is_test_data, status, total_asset, id);

CREATE INDEX IF NOT EXISTS idx_wealth_account_account_no
    ON wealth_account (account_no);

CREATE INDEX IF NOT EXISTS idx_wealth_account_customer_name
    ON wealth_account (customer_name);

CREATE INDEX IF NOT EXISTS idx_account_position_account_fund
    ON account_position (wealth_account_id, fund_id);

CREATE INDEX IF NOT EXISTS idx_portfolio_holding_product_fund
    ON portfolio_holding (product_id, fund_id);
