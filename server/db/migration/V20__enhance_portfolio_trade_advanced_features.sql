ALTER TABLE rebalance_task
    ADD COLUMN approved_by BIGINT DEFAULT NULL AFTER created_by,
    ADD COLUMN approved_at DATETIME DEFAULT NULL AFTER approved_by,
    ADD COLUMN reject_reason VARCHAR(500) DEFAULT NULL AFTER approved_at;

ALTER TABLE rebalance_task_detail
    ADD COLUMN trade_direction VARCHAR(16) DEFAULT NULL AFTER diff_weight,
    ADD COLUMN estimate_amount DECIMAL(20, 6) DEFAULT NULL AFTER trade_direction;

ALTER TABLE account_rebalance
    ADD COLUMN trade_order_id BIGINT DEFAULT NULL AFTER product_id,
    ADD COLUMN approved_by BIGINT DEFAULT NULL AFTER rebalance_reason,
    ADD COLUMN approved_at DATETIME DEFAULT NULL AFTER approved_by,
    ADD COLUMN reject_reason VARCHAR(500) DEFAULT NULL AFTER approved_at,
    ADD KEY idx_account_rebalance_order_id (trade_order_id);
