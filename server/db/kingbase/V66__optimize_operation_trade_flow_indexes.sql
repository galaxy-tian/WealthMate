-- Optimize WebRunner operation_trade_flow read queries.
-- Idempotent Kingbase/PostgreSQL-compatible indexes only; no demo data changes.

CREATE INDEX IF NOT EXISTS idx_err_trade_status_time
    ON error_trade_record (handle_status, create_time, id);

CREATE INDEX IF NOT EXISTS idx_err_trade_time_id
    ON error_trade_record (create_time DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_err_trade_type_time
    ON error_trade_record (error_type, create_time, id);

CREATE INDEX IF NOT EXISTS idx_err_trade_product_time
    ON error_trade_record (product_id, create_time, id);

CREATE INDEX IF NOT EXISTS idx_err_trade_account_time
    ON error_trade_record (account_id, create_time, id);

CREATE INDEX IF NOT EXISTS idx_err_trade_order
    ON error_trade_record (order_id);

CREATE INDEX IF NOT EXISTS idx_err_trade_settlement
    ON error_trade_record (settlement_id);

CREATE INDEX IF NOT EXISTS idx_err_trade_retry_order
    ON error_trade_record (retry_order_id);

CREATE INDEX IF NOT EXISTS idx_err_trade_original_fund
    ON error_trade_record (original_fund_id);

CREATE INDEX IF NOT EXISTS idx_err_trade_replacement_fund
    ON error_trade_record (replacement_fund_id);

CREATE INDEX IF NOT EXISTS idx_err_task_delivery
    ON error_handling_task (delivery_order_id, id);

CREATE INDEX IF NOT EXISTS idx_err_task_original_order
    ON error_handling_task (original_order_id, id);

CREATE INDEX IF NOT EXISTS idx_err_task_account_status
    ON error_handling_task (wealth_account_id, status, id);

CREATE INDEX IF NOT EXISTS idx_err_candidate_record_score
    ON error_trade_replacement_candidate (error_record_id, recommended, similarity_score, id);

CREATE INDEX IF NOT EXISTS idx_err_log_record
    ON error_trade_handle_log (error_record_id, id);

CREATE INDEX IF NOT EXISTS idx_rebalance_task_no
    ON rebalance_task (task_no);

CREATE INDEX IF NOT EXISTS idx_rebalance_task_status_time
    ON rebalance_task (status, created_at, id);

CREATE INDEX IF NOT EXISTS idx_rebalance_task_created_id
    ON rebalance_task (created_at DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_rebalance_task_task_status_time
    ON rebalance_task (task_status, created_at, id);

CREATE INDEX IF NOT EXISTS idx_rebalance_task_product_time
    ON rebalance_task (product_id, created_at, id);

CREATE INDEX IF NOT EXISTS idx_rebalance_task_strategy_time
    ON rebalance_task (strategy_id, created_at, id);

CREATE INDEX IF NOT EXISTS idx_rebalance_detail_task
    ON rebalance_task_detail (task_id, id);

CREATE INDEX IF NOT EXISTS idx_rebalance_account_task
    ON rebalance_task_account (task_id, wealth_account_id);

CREATE INDEX IF NOT EXISTS idx_rebalance_snapshot_task
    ON rebalance_comparison_snapshot (task_id, id);

CREATE INDEX IF NOT EXISTS idx_rebalance_approval_task
    ON rebalance_approval_log (task_id, id);

CREATE INDEX IF NOT EXISTS idx_account_rebalance_no
    ON account_rebalance (rebalance_no);

CREATE INDEX IF NOT EXISTS idx_account_rebalance_account_product
    ON account_rebalance (account_id, product_id, id);

CREATE INDEX IF NOT EXISTS idx_account_rebalance_product_status
    ON account_rebalance (product_id, status, created_at, id);

CREATE INDEX IF NOT EXISTS idx_trade_order_task
    ON trade_order (task_id, id);

CREATE INDEX IF NOT EXISTS idx_trade_order_no
    ON trade_order (order_no);

CREATE INDEX IF NOT EXISTS idx_trade_order_business_key
    ON trade_order (business_key);

CREATE INDEX IF NOT EXISTS idx_trade_order_error_record
    ON trade_order (error_record_id, id);

CREATE INDEX IF NOT EXISTS idx_trade_order_original_order
    ON trade_order (original_order_id, id);

CREATE INDEX IF NOT EXISTS idx_trade_order_original_delivery
    ON trade_order (original_delivery_id, id);

CREATE INDEX IF NOT EXISTS idx_trade_order_account_rebalance
    ON trade_order (account_rebalance_id, id);

CREATE INDEX IF NOT EXISTS idx_trade_order_status_time
    ON trade_order (status, created_at, id);

CREATE INDEX IF NOT EXISTS idx_trade_order_created_id
    ON trade_order (created_at DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_trade_order_source_time
    ON trade_order (source_type, created_at, id);

CREATE INDEX IF NOT EXISTS idx_trade_item_order_fund
    ON trade_order_item (order_id, fund_id, id);

CREATE INDEX IF NOT EXISTS idx_delivery_order_order
    ON delivery_order (order_id, id);

CREATE INDEX IF NOT EXISTS idx_delivery_order_no
    ON delivery_order (delivery_no);

CREATE INDEX IF NOT EXISTS idx_delivery_order_account_time
    ON delivery_order (wealth_account_id, confirmed_at, id);

CREATE INDEX IF NOT EXISTS idx_delivery_order_result_time
    ON delivery_order (result, confirmed_at, id);

CREATE INDEX IF NOT EXISTS idx_delivery_order_confirmed_id
    ON delivery_order (confirmed_at DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_recon_issue_code
    ON trade_reconciliation_issue (issue_code);

CREATE INDEX IF NOT EXISTS idx_recon_issue_status_time
    ON trade_reconciliation_issue (status, discovered_at, id);

CREATE INDEX IF NOT EXISTS idx_recon_issue_discovered_id
    ON trade_reconciliation_issue (discovered_at DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_recon_issue_risk_time
    ON trade_reconciliation_issue (risk_level, discovered_at, id);

CREATE INDEX IF NOT EXISTS idx_recon_issue_account_time
    ON trade_reconciliation_issue (wealth_account_id, discovered_at, id);

CREATE INDEX IF NOT EXISTS idx_recon_issue_trade_order
    ON trade_reconciliation_issue (source_trade_order_id);

CREATE INDEX IF NOT EXISTS idx_recon_issue_delivery
    ON trade_reconciliation_issue (source_delivery_order_id);

CREATE INDEX IF NOT EXISTS idx_tx_flow_trade_order
    ON transaction_flow (trade_order_id, id);

CREATE INDEX IF NOT EXISTS idx_tx_flow_delivery
    ON transaction_flow (delivery_order_id, id);

CREATE INDEX IF NOT EXISTS idx_tx_flow_business_key
    ON transaction_flow (business_key, id);

CREATE INDEX IF NOT EXISTS idx_tx_flow_account_time
    ON transaction_flow (account_id, flow_time, id);

CREATE INDEX IF NOT EXISTS idx_tx_flow_customer_time
    ON transaction_flow (customer_id, flow_time, id);

CREATE INDEX IF NOT EXISTS idx_tx_flow_product_time
    ON transaction_flow (product_id, flow_time, id);

CREATE INDEX IF NOT EXISTS idx_tx_flow_type_time
    ON transaction_flow (flow_type, flow_time, id);

CREATE INDEX IF NOT EXISTS idx_tx_flow_time_id
    ON transaction_flow (flow_time DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_fee_trade_order
    ON fee_detail (trade_order_id, id);

CREATE INDEX IF NOT EXISTS idx_fee_delivery
    ON fee_detail (delivery_order_id, id);

CREATE INDEX IF NOT EXISTS idx_fee_business_key
    ON fee_detail (business_key, id);

CREATE INDEX IF NOT EXISTS idx_fee_account_date
    ON fee_detail (account_id, fee_date, id);

CREATE INDEX IF NOT EXISTS idx_fee_product_date
    ON fee_detail (product_id, fee_date, id);

CREATE INDEX IF NOT EXISTS idx_fee_type_date
    ON fee_detail (fee_type, fee_date, id);

CREATE INDEX IF NOT EXISTS idx_fee_date_id
    ON fee_detail (fee_date DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_position_trade_order
    ON position_change_log (trade_order_id, id);

CREATE INDEX IF NOT EXISTS idx_position_delivery
    ON position_change_log (delivery_order_id, id);

CREATE INDEX IF NOT EXISTS idx_position_business_key
    ON position_change_log (business_key, id);

CREATE INDEX IF NOT EXISTS idx_position_account_time
    ON position_change_log (wealth_account_id, created_at, id);

CREATE INDEX IF NOT EXISTS idx_position_fund_time
    ON position_change_log (fund_id, created_at, id);

CREATE INDEX IF NOT EXISTS idx_position_source_time
    ON position_change_log (source_type, created_at, id);

CREATE INDEX IF NOT EXISTS idx_position_created_id
    ON position_change_log (created_at DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_wealth_account_test_id
    ON wealth_account (is_test_data, id);

CREATE INDEX IF NOT EXISTS idx_wealth_account_no
    ON wealth_account (account_no);

CREATE INDEX IF NOT EXISTS idx_wealth_asset_account_date
    ON wealth_account_asset (account_id, asset_date, id);

CREATE INDEX IF NOT EXISTS idx_fund_return_latest
    ON fund_return (fund_id, return_date, id);

CREATE INDEX IF NOT EXISTS idx_fund_metric_latest
    ON fund_risk_metric (fund_id, metric_date, id);

CREATE INDEX IF NOT EXISTS idx_fund_company
    ON fund (company_id);
