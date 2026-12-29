CREATE TABLE IF NOT EXISTS rebalance_approval_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NOT NULL,
    approval_no VARCHAR(64) NOT NULL,
    approval_role VARCHAR(64) NOT NULL,
    before_status VARCHAR(32) DEFAULT NULL,
    after_status VARCHAR(32) DEFAULT NULL,
    approval_result VARCHAR(32) NOT NULL,
    approval_opinion VARCHAR(500) DEFAULT NULL,
    approver_id BIGINT DEFAULT NULL,
    approver_name VARCHAR(64) DEFAULT NULL,
    approval_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_rebalance_approval_no (approval_no),
    KEY idx_rebalance_approval_task_id (task_id),
    KEY idx_rebalance_approval_result (approval_result),
    CONSTRAINT fk_rebalance_approval_task FOREIGN KEY (task_id) REFERENCES rebalance_task (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET @seed_product_id = (
    SELECT product_id
    FROM wealth_account
    WHERE status = 'ACTIVE'
      AND account_no NOT LIKE 'E2E%'
      AND account_no NOT LIKE 'DEMO%'
      AND account_no NOT LIKE 'TEST%'
    ORDER BY id
    LIMIT 1
);

SET @seed_product_id = COALESCE(@seed_product_id, (
    SELECT id
    FROM portfolio_product
    WHERE status IN ('LISTED', 'ACTIVE')
      AND product_code NOT LIKE 'E2E%'
      AND product_code NOT LIKE 'DEMO%'
      AND product_code NOT LIKE 'TEST%'
    ORDER BY id
    LIMIT 1
));

SET @seed_strategy_id = (
    SELECT strategy_id
    FROM portfolio_product
    WHERE id = @seed_product_id
    LIMIT 1
);

SET @seed_account_id = (
    SELECT id
    FROM wealth_account
    WHERE product_id = @seed_product_id
      AND status = 'ACTIVE'
      AND account_no NOT LIKE 'E2E%'
      AND account_no NOT LIKE 'DEMO%'
      AND account_no NOT LIKE 'TEST%'
    ORDER BY id
    LIMIT 1
);

SET @seed_fund_1 = (SELECT id FROM fund WHERE fund_code NOT LIKE 'E2E%' AND fund_code NOT LIKE 'DEMO%' AND fund_code NOT LIKE 'TEST%' ORDER BY id LIMIT 1 OFFSET 0);
SET @seed_fund_2 = (SELECT id FROM fund WHERE fund_code NOT LIKE 'E2E%' AND fund_code NOT LIKE 'DEMO%' AND fund_code NOT LIKE 'TEST%' ORDER BY id LIMIT 1 OFFSET 1);
SET @seed_fund_3 = (SELECT id FROM fund WHERE fund_code NOT LIKE 'E2E%' AND fund_code NOT LIKE 'DEMO%' AND fund_code NOT LIKE 'TEST%' ORDER BY id LIMIT 1 OFFSET 2);
SET @seed_fund_4 = (SELECT id FROM fund WHERE fund_code NOT LIKE 'E2E%' AND fund_code NOT LIKE 'DEMO%' AND fund_code NOT LIKE 'TEST%' ORDER BY id LIMIT 1 OFFSET 3);

INSERT INTO rebalance_task (
    task_no, task_name, product_id, strategy_id, source_type, task_status,
    total_asset, estimated_buy_amount, estimated_sell_amount, estimated_fee,
    operator_name, confirm_time, complete_time, trigger_reason, status,
    created_at, updated_at, create_time, update_time
)
WITH RECURSIVE seq(n) AS (
    SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 24
)
SELECT
    CONCAT('RB20260612', LPAD(n, 4, '0')),
    CONCAT('组合调仓计划', LPAD(n, 2, '0')),
    @seed_product_id,
    @seed_strategy_id,
    CASE MOD(n, 4)
        WHEN 0 THEN 'STRATEGY_REBALANCE'
        WHEN 1 THEN 'PRODUCT_REBALANCE'
        WHEN 2 THEN 'RISK_WARNING'
        ELSE 'MANUAL'
    END,
    CASE
        WHEN n BETWEEN 1 AND 4 THEN 'UNDER_REVIEW'
        WHEN n BETWEEN 5 AND 9 THEN 'APPROVED'
        WHEN n BETWEEN 10 AND 14 THEN 'ORDER_GENERATED'
        WHEN n BETWEEN 15 AND 19 THEN 'COMPLETED'
        WHEN n BETWEEN 20 AND 21 THEN 'REJECTED'
        WHEN n = 22 THEN 'DRAFT'
        WHEN n = 23 THEN 'EXECUTING'
        ELSE 'CANCELLED'
    END,
    152500.00 + n * 1000,
    8000.00 + n * 120,
    6500.00 + n * 90,
    28.00 + n,
    '投顾人员',
    CASE WHEN n >= 1 THEN TIMESTAMP('2026-06-12 09:00:00') + INTERVAL n MINUTE ELSE NULL END,
    CASE WHEN n BETWEEN 15 AND 19 THEN TIMESTAMP('2026-06-12 16:00:00') + INTERVAL n MINUTE ELSE NULL END,
    '根据组合目标权重、风险预算和客户持仓规模进行本次调仓。',
    CASE
        WHEN n BETWEEN 1 AND 4 THEN 'UNDER_REVIEW'
        WHEN n BETWEEN 5 AND 9 THEN 'APPROVED'
        WHEN n BETWEEN 10 AND 14 THEN 'ORDER_GENERATED'
        WHEN n BETWEEN 15 AND 19 THEN 'COMPLETED'
        WHEN n BETWEEN 20 AND 21 THEN 'REJECTED'
        WHEN n = 22 THEN 'DRAFT'
        WHEN n = 23 THEN 'EXECUTING'
        ELSE 'CANCELLED'
    END,
    TIMESTAMP('2026-06-12 08:30:00') + INTERVAL n MINUTE,
    TIMESTAMP('2026-06-12 08:35:00') + INTERVAL n MINUTE,
    TIMESTAMP('2026-06-12 08:30:00') + INTERVAL n MINUTE,
    TIMESTAMP('2026-06-12 08:35:00') + INTERVAL n MINUTE
FROM seq
WHERE @seed_product_id IS NOT NULL
ON DUPLICATE KEY UPDATE
    task_status = VALUES(task_status),
    status = VALUES(status),
    estimated_buy_amount = VALUES(estimated_buy_amount),
    estimated_sell_amount = VALUES(estimated_sell_amount),
    estimated_fee = VALUES(estimated_fee),
    update_time = CURRENT_TIMESTAMP,
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO rebalance_task_detail (
    task_id, fund_id, current_weight, target_weight, weight_deviation,
    current_market_value, target_market_value, adjustment_direction,
    adjustment_amount, estimated_share, reason,
    old_weight, new_weight, diff_weight, trade_direction, estimate_amount,
    created_at, updated_at
)
SELECT
    rt.id,
    fund_rows.fund_id,
    fund_rows.old_weight,
    fund_rows.new_weight,
    fund_rows.new_weight - fund_rows.old_weight,
    ROUND(rt.total_asset * fund_rows.old_weight, 2),
    ROUND(rt.total_asset * fund_rows.new_weight, 2),
    CASE
        WHEN fund_rows.new_weight > fund_rows.old_weight THEN 'BUY'
        WHEN fund_rows.new_weight < fund_rows.old_weight THEN 'SELL'
        ELSE 'HOLD'
    END,
    ROUND(rt.total_asset * ABS(fund_rows.new_weight - fund_rows.old_weight), 2),
    ROUND(rt.total_asset * ABS(fund_rows.new_weight - fund_rows.old_weight), 6),
    '目标权重校准',
    fund_rows.old_weight,
    fund_rows.new_weight,
    fund_rows.new_weight - fund_rows.old_weight,
    CASE
        WHEN fund_rows.new_weight > fund_rows.old_weight THEN 'BUY'
        WHEN fund_rows.new_weight < fund_rows.old_weight THEN 'SELL'
        ELSE 'HOLD'
    END,
    ROUND(rt.total_asset * ABS(fund_rows.new_weight - fund_rows.old_weight), 6),
    rt.created_at,
    rt.updated_at
FROM rebalance_task rt
JOIN (
    SELECT @seed_fund_1 AS fund_id, 0.220000 AS old_weight, 0.250000 AS new_weight UNION ALL
    SELECT @seed_fund_2, 0.280000, 0.250000 UNION ALL
    SELECT @seed_fund_3, 0.250000, 0.300000 UNION ALL
    SELECT @seed_fund_4, 0.250000, 0.200000
) fund_rows
WHERE rt.task_no BETWEEN 'RB202606120001' AND 'RB202606120024'
  AND fund_rows.fund_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1
      FROM rebalance_task_detail existing
      WHERE existing.task_id = rt.id
        AND existing.fund_id = fund_rows.fund_id
  );

INSERT INTO rebalance_approval_log (
    task_id, approval_no, approval_role, before_status, after_status,
    approval_result, approval_opinion, approver_id, approver_name,
    approval_time, create_time
)
WITH RECURSIVE seq(n) AS (
    SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 36
)
SELECT
    rt.id,
    CONCAT('RA20260612', LPAD(n, 4, '0')),
    CASE WHEN n <= 12 THEN '投顾人员' WHEN n <= 30 THEN '风控人员' ELSE '交易员' END,
    CASE WHEN n <= 12 THEN 'DRAFT' WHEN n <= 30 THEN 'UNDER_REVIEW' ELSE 'ORDER_GENERATED' END,
    CASE
        WHEN n <= 12 THEN 'UNDER_REVIEW'
        WHEN n BETWEEN 13 AND 28 THEN 'APPROVED'
        WHEN n BETWEEN 29 AND 30 THEN 'REJECTED'
        ELSE 'EXECUTING'
    END,
    CASE
        WHEN n <= 12 THEN 'SUBMIT'
        WHEN n BETWEEN 13 AND 28 THEN 'APPROVED'
        WHEN n BETWEEN 29 AND 30 THEN 'REJECTED'
        ELSE 'SUBMIT_ORDER'
    END,
    CASE
        WHEN n <= 12 THEN '提交调仓计划审批'
        WHEN n BETWEEN 13 AND 28 THEN '风险指标和交易规则校验通过'
        WHEN n BETWEEN 29 AND 30 THEN '需补充调仓理由后重新提交'
        ELSE '交易员确认下单'
    END,
    NULL,
    CASE WHEN n <= 12 THEN '投顾人员' WHEN n <= 30 THEN '风控人员' ELSE '交易员' END,
    TIMESTAMP('2026-06-12 09:10:00') + INTERVAL n MINUTE,
    TIMESTAMP('2026-06-12 09:10:00') + INTERVAL n MINUTE
FROM seq
JOIN rebalance_task rt ON rt.task_no = CONCAT('RB20260612', LPAD(1 + MOD(n - 1, 24), 4, '0'))
ON DUPLICATE KEY UPDATE
    before_status = VALUES(before_status),
    after_status = VALUES(after_status),
    approval_result = VALUES(approval_result),
    approval_opinion = VALUES(approval_opinion),
    approval_time = VALUES(approval_time);

INSERT INTO trade_order (
    order_no, task_id, product_id, wealth_account_id, order_type,
    status, reject_reason, submitted_at, created_at, updated_at
)
WITH RECURSIVE seq(n) AS (
    SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 60
)
SELECT
    CONCAT('TO20260612', LPAD(n, 4, '0')),
    rt.id,
    @seed_product_id,
    @seed_account_id,
    CASE MOD(n, 3)
        WHEN 0 THEN 'REBALANCE'
        WHEN 1 THEN 'BUY'
        ELSE 'REDEEM'
    END,
    CASE
        WHEN n BETWEEN 1 AND 8 THEN 'PENDING_APPROVAL'
        WHEN n BETWEEN 9 AND 16 THEN 'SUBMITTED'
        WHEN n BETWEEN 17 AND 26 THEN 'PARTIAL_CONFIRMED'
        WHEN n BETWEEN 27 AND 51 THEN 'CONFIRMED'
        WHEN n BETWEEN 52 AND 55 THEN 'REJECTED'
        ELSE 'FAILED'
    END,
    CASE WHEN n BETWEEN 52 AND 55 THEN '交易员驳回：需复核目标权重。' ELSE NULL END,
    CASE WHEN n >= 9 THEN TIMESTAMP('2026-06-12 10:00:00') + INTERVAL n MINUTE ELSE NULL END,
    TIMESTAMP('2026-06-12 09:40:00') + INTERVAL n MINUTE,
    TIMESTAMP('2026-06-12 09:45:00') + INTERVAL n MINUTE
FROM seq
JOIN rebalance_task rt ON rt.task_no = CONCAT('RB20260612', LPAD(10 + MOD(n - 1, 10), 4, '0'))
WHERE @seed_product_id IS NOT NULL AND @seed_account_id IS NOT NULL
ON DUPLICATE KEY UPDATE
    status = VALUES(status),
    reject_reason = VALUES(reject_reason),
    submitted_at = VALUES(submitted_at),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO trade_order_item (
    order_id, fund_id, direction, amount, share_amount, status, created_at, updated_at
)
SELECT
    o.id,
    CASE MOD(n.n + item_rows.item_no, 4)
        WHEN 0 THEN @seed_fund_1
        WHEN 1 THEN @seed_fund_2
        WHEN 2 THEN @seed_fund_3
        ELSE @seed_fund_4
    END,
    CASE
        WHEN o.order_type = 'REDEEM' THEN 'SELL'
        WHEN o.order_type = 'REBALANCE' AND item_rows.item_no = 2 THEN 'SELL'
        ELSE 'BUY'
    END,
    1200.00 + n.n * 35 + item_rows.item_no * 120,
    900.00 + n.n * 8 + item_rows.item_no * 30,
    CASE
        WHEN o.status IN ('CONFIRMED', 'PARTIAL_CONFIRMED') THEN 'CONFIRMED'
        WHEN o.status IN ('FAILED', 'REJECTED', 'CANCELLED') THEN o.status
        ELSE 'SUBMITTED'
    END,
    o.created_at,
    o.updated_at
FROM trade_order o
JOIN (
    WITH RECURSIVE seq(n) AS (
        SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 60
    )
    SELECT n FROM seq
) n ON o.order_no = CONCAT('TO20260612', LPAD(n.n, 4, '0'))
JOIN (
    SELECT 1 AS item_no UNION ALL SELECT 2
) item_rows
WHERE NOT EXISTS (
    SELECT 1 FROM trade_order_item existing
    WHERE existing.order_id = o.id
)
  AND @seed_fund_1 IS NOT NULL
  AND @seed_fund_2 IS NOT NULL
  AND @seed_fund_3 IS NOT NULL
  AND @seed_fund_4 IS NOT NULL;

SET @seed_settlement_seq = 0;

INSERT INTO delivery_order (
    delivery_no, order_id, order_item_id, wealth_account_id, fund_id,
    direction, confirmed_amount, confirmed_share, result, error_code,
    error_reason, confirmed_at, created_at
)
SELECT
    CONCAT('ST20260612', LPAD(@seed_settlement_seq := @seed_settlement_seq + 1, 4, '0')),
    o.id,
    item.id,
    o.wealth_account_id,
    item.fund_id,
    item.direction,
    CASE
        WHEN o.status = 'CONFIRMED' THEN item.amount
        WHEN o.status = 'PARTIAL_CONFIRMED' AND MOD(item.id, 2) = 0 THEN item.amount * 0.600000
        ELSE NULL
    END,
    CASE
        WHEN o.status = 'CONFIRMED' THEN item.share_amount
        WHEN o.status = 'PARTIAL_CONFIRMED' AND MOD(item.id, 2) = 0 THEN item.share_amount * 0.600000
        ELSE NULL
    END,
    CASE
        WHEN o.status = 'CONFIRMED' THEN 'SUCCESS'
        WHEN o.status = 'PARTIAL_CONFIRMED' AND MOD(item.id, 2) = 0 THEN 'PARTIAL_SUCCESS'
        WHEN o.status IN ('FAILED', 'PARTIAL_CONFIRMED') THEN 'FAILED'
        WHEN o.status = 'REJECTED' THEN 'CANCELLED'
        ELSE 'PENDING'
    END,
    CASE WHEN o.status IN ('FAILED', 'PARTIAL_CONFIRMED') AND MOD(item.id, 2) = 1 THEN 'CONFIRM_FAILED' ELSE NULL END,
    CASE WHEN o.status IN ('FAILED', 'PARTIAL_CONFIRMED') AND MOD(item.id, 2) = 1 THEN '基金公司回报失败，等待差错处理。' ELSE NULL END,
    TIMESTAMP('2026-06-12 15:00:00') + INTERVAL item.id SECOND,
    TIMESTAMP('2026-06-12 14:30:00') + INTERVAL item.id SECOND
FROM trade_order o
JOIN trade_order_item item ON item.order_id = o.id
WHERE o.order_no BETWEEN 'TO202606120001' AND 'TO202606120060'
  AND NOT EXISTS (
      SELECT 1
      FROM delivery_order existing
      WHERE existing.order_item_id = item.id
  )
ORDER BY item.id;

INSERT INTO transaction_flow (
    account_id, customer_id, product_id, flow_no, flow_type, amount,
    before_amount, after_amount, status, flow_time, remark
)
SELECT
    wa.id,
    wa.customer_id,
    wa.product_id,
    CONCAT('TF20260612', LPAD(n, 4, '0')),
    CASE WHEN MOD(n, 2) = 0 THEN 'REBALANCE_CONFIRM' ELSE 'FEE' END,
    CASE WHEN MOD(n, 2) = 0 THEN 1800.00 + n * 20 ELSE 18.00 + n END,
    wa.available_cash,
    wa.available_cash,
    'SUCCESS',
    TIMESTAMP('2026-06-12 16:30:00') + INTERVAL n MINUTE,
    CASE WHEN MOD(n, 2) = 0 THEN '组合调仓交割确认流水' ELSE '组合调仓费用扣收' END
FROM wealth_account wa
JOIN (
    WITH RECURSIVE seq(n) AS (
        SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 12
    )
    SELECT n FROM seq
) seq_rows
WHERE wa.id = @seed_account_id
ON DUPLICATE KEY UPDATE
    amount = VALUES(amount),
    flow_time = VALUES(flow_time),
    remark = VALUES(remark),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fee_detail (
    account_id, product_id, fee_type, fee_amount, fee_date, fee_rate, remark
)
SELECT
    @seed_account_id,
    @seed_product_id,
    'TRADE_FEE',
    12.00 + n,
    '2026-06-12',
    0.001000,
    '组合调仓交易费用'
FROM (
    WITH RECURSIVE seq(n) AS (
        SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 8
    )
    SELECT n FROM seq
) seq_rows
WHERE @seed_account_id IS NOT NULL AND @seed_product_id IS NOT NULL;

INSERT INTO income_detail (
    account_id, product_id, fund_id, income_date, income_type, income_amount, accumulated_income
)
SELECT
    @seed_account_id,
    @seed_product_id,
    NULL,
    '2026-06-12',
    'SETTLEMENT_INCOME',
    0.00,
    0.00
FROM (
    WITH RECURSIVE seq(n) AS (
        SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 8
    )
    SELECT n FROM seq
) seq_rows
WHERE @seed_account_id IS NOT NULL AND @seed_product_id IS NOT NULL;
