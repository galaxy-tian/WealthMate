-- Optimize WebRunner client core flow read queries.
-- Idempotent Kingbase/PostgreSQL-compatible indexes only; no demo data changes.

CREATE INDEX IF NOT EXISTS idx_wealth_account_client_core
    ON wealth_account (customer_id, is_test_data, status, product_id, id);

CREATE INDEX IF NOT EXISTS idx_trade_order_client_time
    ON trade_order (wealth_account_id, submitted_at, created_at, id);

CREATE INDEX IF NOT EXISTS idx_trade_order_client_status_time
    ON trade_order (wealth_account_id, status, submitted_at, created_at, id);

CREATE INDEX IF NOT EXISTS idx_trade_order_client_type_time
    ON trade_order (wealth_account_id, order_type, submitted_at, created_at, id);

CREATE INDEX IF NOT EXISTS idx_trade_order_client_product_time
    ON trade_order (wealth_account_id, product_id, submitted_at, created_at, id);

CREATE INDEX IF NOT EXISTS idx_trade_order_item_order_amount
    ON trade_order_item (order_id, amount, share_amount);

CREATE INDEX IF NOT EXISTS idx_delivery_order_order_confirmed
    ON delivery_order (order_id, confirmed_at);

CREATE INDEX IF NOT EXISTS idx_fee_detail_order_amount
    ON fee_detail (order_id, fee_amount);

CREATE INDEX IF NOT EXISTS idx_fee_detail_trade_order_amount
    ON fee_detail (trade_order_id, fee_amount);

CREATE INDEX IF NOT EXISTS idx_product_disclosure_client_list
    ON portfolio_product_disclosure (product_id, status, is_deleted, publish_time, id);

CREATE INDEX IF NOT EXISTS idx_disclosure_target_customer_disclosure
    ON portfolio_product_disclosure_target (customer_id, disclosure_id);

CREATE INDEX IF NOT EXISTS idx_client_disclosure_read_customer_disclosure
    ON client_disclosure_read (customer_id, disclosure_id, read_status);

CREATE INDEX IF NOT EXISTS idx_transaction_flow_customer_product
    ON transaction_flow (customer_id, product_id, id);
