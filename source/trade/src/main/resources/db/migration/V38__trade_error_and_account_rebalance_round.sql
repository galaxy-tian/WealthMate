CREATE TABLE IF NOT EXISTS error_trade_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    error_no VARCHAR(64) NOT NULL,
    settlement_id BIGINT NOT NULL,
    order_id BIGINT NOT NULL,
    order_detail_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    account_id BIGINT NOT NULL,
    original_fund_id BIGINT NOT NULL,
    error_type VARCHAR(64) NOT NULL,
    error_reason VARCHAR(500) DEFAULT NULL,
    failed_amount DECIMAL(20, 6) DEFAULT NULL,
    failed_share DECIMAL(20, 6) DEFAULT NULL,
    handle_status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    handle_method VARCHAR(32) DEFAULT NULL,
    replacement_fund_id BIGINT DEFAULT NULL,
    retry_order_id BIGINT DEFAULT NULL,
    handler_id BIGINT DEFAULT NULL,
    handler_name VARCHAR(64) DEFAULT NULL,
    handle_opinion VARCHAR(500) DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    resolved_at DATETIME DEFAULT NULL,
    closed_at DATETIME DEFAULT NULL,
    UNIQUE KEY uk_error_trade_no (error_no),
    UNIQUE KEY uk_error_trade_settlement (settlement_id),
    KEY idx_error_trade_order (order_id),
    KEY idx_error_trade_account (account_id),
    KEY idx_error_trade_status (handle_status),
    KEY idx_error_trade_type (error_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS error_trade_handle_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    error_record_id BIGINT NOT NULL,
    operation_type VARCHAR(64) NOT NULL,
    before_status VARCHAR(32) DEFAULT NULL,
    after_status VARCHAR(32) DEFAULT NULL,
    original_fund_id BIGINT DEFAULT NULL,
    replacement_fund_id BIGINT DEFAULT NULL,
    operation_content VARCHAR(500) DEFAULT NULL,
    operator_name VARCHAR(64) DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_error_trade_log_record (error_record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS error_trade_replacement_candidate (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    error_record_id BIGINT NOT NULL,
    candidate_fund_id BIGINT NOT NULL,
    similarity_score DECIMAL(10, 2) NOT NULL DEFAULT 0,
    risk_match TINYINT(1) NOT NULL DEFAULT 1,
    type_match TINYINT(1) NOT NULL DEFAULT 1,
    liquidity_score DECIMAL(10, 2) NOT NULL DEFAULT 80,
    selection_reason VARCHAR(500) DEFAULT NULL,
    recommended TINYINT(1) NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_error_candidate (error_record_id, candidate_fund_id),
    KEY idx_error_candidate_record (error_record_id),
    KEY idx_error_candidate_fund (candidate_fund_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE trade_order
    ADD COLUMN account_rebalance_id BIGINT DEFAULT NULL AFTER wealth_account_id,
    ADD COLUMN original_order_id BIGINT DEFAULT NULL AFTER account_rebalance_id,
    ADD COLUMN original_delivery_id BIGINT DEFAULT NULL AFTER original_order_id,
    ADD COLUMN error_record_id BIGINT DEFAULT NULL AFTER original_delivery_id,
    ADD COLUMN original_fund_id BIGINT DEFAULT NULL AFTER error_record_id,
    ADD COLUMN replacement_fund_id BIGINT DEFAULT NULL AFTER original_fund_id,
    ADD COLUMN source_type VARCHAR(64) DEFAULT NULL AFTER order_type,
    ADD KEY idx_trade_order_account_rebalance (account_rebalance_id),
    ADD KEY idx_trade_order_error_record (error_record_id);

ALTER TABLE account_rebalance
    ADD COLUMN rebalance_no VARCHAR(64) DEFAULT NULL AFTER id,
    ADD COLUMN customer_id BIGINT DEFAULT NULL AFTER account_id,
    ADD COLUMN strategy_id BIGINT DEFAULT NULL AFTER product_id,
    ADD COLUMN total_asset DECIMAL(20, 6) DEFAULT NULL AFTER rebalance_reason,
    ADD COLUMN available_amount DECIMAL(20, 6) DEFAULT NULL AFTER total_asset,
    ADD COLUMN before_risk_level VARCHAR(32) DEFAULT NULL AFTER available_amount,
    ADD COLUMN after_risk_level VARCHAR(32) DEFAULT NULL AFTER before_risk_level,
    ADD COLUMN max_deviation DECIMAL(10, 6) DEFAULT NULL AFTER after_risk_level,
    ADD COLUMN estimated_buy_amount DECIMAL(20, 6) DEFAULT NULL AFTER max_deviation,
    ADD COLUMN estimated_sell_amount DECIMAL(20, 6) DEFAULT NULL AFTER estimated_buy_amount,
    ADD COLUMN estimated_fee DECIMAL(20, 6) DEFAULT NULL AFTER estimated_sell_amount,
    ADD COLUMN creator_name VARCHAR(64) DEFAULT NULL AFTER estimated_fee,
    ADD COLUMN confirmer_name VARCHAR(64) DEFAULT NULL AFTER creator_name,
    ADD COLUMN confirm_opinion VARCHAR(500) DEFAULT NULL AFTER confirmer_name,
    ADD COLUMN confirmed_at DATETIME DEFAULT NULL AFTER updated_at,
    ADD COLUMN completed_at DATETIME DEFAULT NULL AFTER confirmed_at,
    ADD UNIQUE KEY uk_account_rebalance_no (rebalance_no);

CREATE TABLE IF NOT EXISTS account_rebalance_detail (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_rebalance_id BIGINT NOT NULL,
    fund_id BIGINT NOT NULL,
    standard_weight DECIMAL(10, 6) NOT NULL DEFAULT 0,
    current_weight DECIMAL(10, 6) NOT NULL DEFAULT 0,
    weight_deviation DECIMAL(10, 6) NOT NULL DEFAULT 0,
    current_market_value DECIMAL(20, 6) NOT NULL DEFAULT 0,
    target_market_value DECIMAL(20, 6) NOT NULL DEFAULT 0,
    adjustment_direction VARCHAR(16) NOT NULL DEFAULT 'HOLD',
    adjustment_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    estimated_share DECIMAL(20, 6) DEFAULT NULL,
    adjustment_reason VARCHAR(500) DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_account_rebalance_detail_task (account_rebalance_id),
    KEY idx_account_rebalance_detail_fund (fund_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS account_rebalance_snapshot (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_rebalance_id BIGINT NOT NULL,
    snapshot_type VARCHAR(32) NOT NULL,
    fund_id BIGINT NOT NULL,
    weight DECIMAL(10, 6) NOT NULL DEFAULT 0,
    market_value DECIMAL(20, 6) NOT NULL DEFAULT 0,
    share DECIMAL(20, 6) DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_account_rebalance_snapshot_task (account_rebalance_id),
    KEY idx_account_rebalance_snapshot_type (snapshot_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET @seed_product_id = (
    SELECT p.id
    FROM portfolio_product p
    JOIN portfolio_holding ph ON ph.product_id = p.id
    JOIN wealth_account wa ON wa.product_id = p.id AND wa.status = 'ACTIVE'
    WHERE p.status IN ('LISTED', 'ACTIVE')
    GROUP BY p.id
    ORDER BY COUNT(DISTINCT wa.id) DESC, p.id
    LIMIT 1
);

SET @seed_strategy_id = (SELECT strategy_id FROM portfolio_product WHERE id = @seed_product_id);

INSERT INTO error_trade_record (
    error_no, settlement_id, order_id, order_detail_id, product_id, account_id,
    original_fund_id, error_type, error_reason, failed_amount, failed_share,
    handle_status, handle_method, replacement_fund_id, handler_name,
    handle_opinion, create_time, resolved_at
)
WITH failed_rows AS (
    SELECT d.id AS settlement_id,
           d.order_id,
           d.order_item_id,
           o.product_id,
           d.wealth_account_id,
           d.fund_id,
           CASE
               WHEN LOWER(COALESCE(d.error_reason, '')) LIKE '%资金%' THEN 'INSUFFICIENT_BALANCE'
               WHEN LOWER(COALESCE(d.error_reason, '')) LIKE '%份额%' THEN 'INSUFFICIENT_SHARE'
               WHEN LOWER(COALESCE(d.error_reason, '')) LIKE '%暂停%' THEN 'FUND_SUSPENDED'
               ELSE 'CONFIRMATION_FAILED'
           END AS error_type,
           COALESCE(d.error_reason, '基金公司确认失败，需进入差错处理。') AS error_reason,
           GREATEST(COALESCE(i.amount, 0) - COALESCE(d.confirmed_amount, 0), 0) AS failed_amount,
           GREATEST(COALESCE(i.share_amount, 0) - COALESCE(d.confirmed_share, 0), 0) AS failed_share,
           ROW_NUMBER() OVER (ORDER BY d.id) AS rn
    FROM delivery_order d
    JOIN trade_order o ON o.id = d.order_id
    JOIN trade_order_item i ON i.id = d.order_item_id
    WHERE d.result IN ('FAILED', 'PARTIAL_SUCCESS')
    ORDER BY d.id
    LIMIT 24
)
SELECT CONCAT('ET20260613', LPAD(rn, 4, '0')),
       settlement_id,
       order_id,
       order_item_id,
       product_id,
       wealth_account_id,
       fund_id,
       error_type,
       error_reason,
       failed_amount,
       failed_share,
       CASE
           WHEN rn <= 8 THEN 'OPEN'
           WHEN rn <= 12 THEN 'REPLACEMENT_SELECTED'
           WHEN rn <= 18 THEN 'RETRY_ORDER_CREATED'
           ELSE 'RESOLVED'
       END,
       CASE
           WHEN rn BETWEEN 9 AND 24 THEN 'REPLACE_FUND'
           ELSE NULL
       END,
       CASE WHEN rn BETWEEN 9 AND 24 THEN (
           SELECT f.id FROM fund f WHERE f.id <> fund_id AND f.status = 1 ORDER BY f.id LIMIT 1
       ) ELSE NULL END,
       CASE WHEN rn >= 9 THEN '交易运营员' ELSE NULL END,
       CASE
           WHEN rn <= 8 THEN NULL
           WHEN rn <= 12 THEN '已选择替代基金，等待校验和补单。'
           WHEN rn <= 18 THEN '已生成差错补单，等待重新下发。'
           ELSE '补单已确认成功，差错已解决。'
       END,
       TIMESTAMP('2026-06-13 09:00:00') + INTERVAL rn MINUTE,
       CASE WHEN rn > 18 THEN TIMESTAMP('2026-06-13 16:00:00') + INTERVAL rn MINUTE ELSE NULL END
FROM failed_rows
ON DUPLICATE KEY UPDATE
    handle_status = VALUES(handle_status),
    handle_method = VALUES(handle_method),
    replacement_fund_id = VALUES(replacement_fund_id),
    handle_opinion = VALUES(handle_opinion),
    resolved_at = VALUES(resolved_at);

INSERT INTO error_trade_replacement_candidate (
    error_record_id, candidate_fund_id, similarity_score, risk_match,
    type_match, liquidity_score, selection_reason, recommended, create_time
)
WITH ranked_candidates AS (
    SELECT e.id AS error_id,
           f.id AS fund_id,
           ROW_NUMBER() OVER (
               PARTITION BY e.id
               ORDER BY
                   CASE WHEN f.fund_type = ofd.fund_type THEN 0 ELSE 1 END,
                   ABS(f.risk_level - ofd.risk_level),
                   f.id
           ) AS rn,
           CASE WHEN f.fund_type = ofd.fund_type THEN 1 ELSE 0 END AS type_match,
           CASE WHEN f.risk_level <= ofd.risk_level + 1 THEN 1 ELSE 0 END AS risk_match
    FROM error_trade_record e
    JOIN fund ofd ON ofd.id = e.original_fund_id
    JOIN fund f ON f.id <> e.original_fund_id AND f.status = 1
    WHERE e.error_no LIKE 'ET20260613%'
)
SELECT error_id,
       fund_id,
       96 - rn * 3,
       risk_match,
       type_match,
       90 - rn * 2,
       CASE
           WHEN type_match = 1 AND risk_match = 1 THEN '基金类型与原基金一致，风险等级相同或更低，适合作为本次差错补单候选。'
           WHEN type_match = 1 THEN '基金类型与原基金一致，提交前需复核账户风险承受能力。'
           ELSE '基金状态可交易，流动性满足补单要求，可作为人工复核备选方案。'
       END,
       CASE WHEN rn <= 3 THEN 1 ELSE 0 END,
       TIMESTAMP('2026-06-13 09:30:00') + INTERVAL rn MINUTE
FROM ranked_candidates
WHERE rn <= 5
ON DUPLICATE KEY UPDATE
    similarity_score = VALUES(similarity_score),
    risk_match = VALUES(risk_match),
    type_match = VALUES(type_match),
    selection_reason = VALUES(selection_reason),
    recommended = VALUES(recommended);

INSERT INTO error_trade_handle_log (
    error_record_id, operation_type, before_status, after_status,
    original_fund_id, replacement_fund_id, operation_content,
    operator_name, create_time
)
SELECT e.id, 'CREATE', NULL, 'OPEN', e.original_fund_id, e.replacement_fund_id,
       '系统自动识别失败交割并创建差错记录', '系统', e.create_time
FROM error_trade_record e
WHERE e.error_no LIKE 'ET20260613%'
UNION ALL
SELECT e.id, 'ANALYZE', 'OPEN', e.handle_status, e.original_fund_id, e.replacement_fund_id,
       CASE
           WHEN e.handle_status = 'OPEN' THEN '等待交易运营员处理'
           WHEN e.handle_status = 'REPLACEMENT_SELECTED' THEN '已分析失败原因并选择替代基金'
           WHEN e.handle_status = 'RETRY_ORDER_CREATED' THEN '已生成差错补单'
           ELSE '补单确认成功，差错已解决'
       END,
       '交易运营员', e.create_time + INTERVAL 10 MINUTE
FROM error_trade_record e
WHERE e.error_no LIKE 'ET20260613%';

INSERT INTO trade_order (
    order_no, task_id, product_id, wealth_account_id, original_order_id,
    original_delivery_id, error_record_id, original_fund_id, replacement_fund_id,
    order_type, source_type, status, submitted_at, created_at, updated_at
)
SELECT CONCAT('ER20260613', LPAD(rn, 4, '0')),
       original.task_id,
       e.product_id,
       e.account_id,
       e.order_id,
       e.settlement_id,
       e.id,
       e.original_fund_id,
       COALESCE(e.replacement_fund_id, e.original_fund_id),
       'ERROR_RETRY',
       'ERROR_RETRY',
       CASE WHEN rn > 6 THEN 'CONFIRMED' ELSE 'CREATED' END,
       CASE WHEN rn > 6 THEN TIMESTAMP('2026-06-13 13:00:00') + INTERVAL rn MINUTE ELSE NULL END,
       TIMESTAMP('2026-06-13 12:00:00') + INTERVAL rn MINUTE,
       TIMESTAMP('2026-06-13 12:05:00') + INTERVAL rn MINUTE
FROM (
    SELECT e.*, ROW_NUMBER() OVER (ORDER BY e.id) AS rn
    FROM error_trade_record e
    WHERE e.error_no LIKE 'ET20260613%'
      AND e.handle_status IN ('RETRY_ORDER_CREATED', 'RESOLVED')
    ORDER BY e.id
    LIMIT 12
) e
JOIN trade_order original ON original.id = e.order_id
ON DUPLICATE KEY UPDATE
    status = VALUES(status),
    replacement_fund_id = VALUES(replacement_fund_id);

UPDATE error_trade_record e
JOIN trade_order o ON o.error_record_id = e.id AND o.order_no LIKE 'ER20260613%'
SET e.retry_order_id = o.id
WHERE e.error_no LIKE 'ET20260613%';

INSERT INTO trade_order_item (
    order_id, fund_id, direction, amount, share_amount, status, created_at, updated_at
)
SELECT o.id,
       COALESCE(o.replacement_fund_id, o.original_fund_id),
       original_item.direction,
       e.failed_amount,
       e.failed_share,
       CASE WHEN o.status = 'CONFIRMED' THEN 'CONFIRMED' ELSE 'CREATED' END,
       o.created_at,
       o.updated_at
FROM trade_order o
JOIN error_trade_record e ON e.id = o.error_record_id
JOIN trade_order_item original_item ON original_item.id = e.order_detail_id
WHERE o.order_no LIKE 'ER20260613%'
  AND NOT EXISTS (SELECT 1 FROM trade_order_item existing WHERE existing.order_id = o.id);

INSERT INTO delivery_order (
    delivery_no, order_id, order_item_id, wealth_account_id, fund_id,
    direction, confirmed_amount, confirmed_share, result, error_code,
    error_reason, confirmed_at, created_at
)
SELECT CONCAT('ST20260613', LPAD(500 + ROW_NUMBER() OVER (ORDER BY item.id), 4, '0')),
       o.id,
       item.id,
       o.wealth_account_id,
       item.fund_id,
       item.direction,
       item.amount,
       item.share_amount,
       'SUCCESS',
       NULL,
       NULL,
       TIMESTAMP('2026-06-13 15:00:00') + INTERVAL item.id SECOND,
       TIMESTAMP('2026-06-13 14:30:00') + INTERVAL item.id SECOND
FROM trade_order o
JOIN trade_order_item item ON item.order_id = o.id
WHERE o.order_no LIKE 'ER20260613%'
  AND o.status = 'CONFIRMED'
  AND NOT EXISTS (SELECT 1 FROM delivery_order d WHERE d.order_item_id = item.id);

INSERT INTO account_rebalance (
    rebalance_no, account_id, customer_id, product_id, strategy_id,
    trade_order_id, rebalance_reason, total_asset, available_amount,
    before_risk_level, after_risk_level, max_deviation,
    estimated_buy_amount, estimated_sell_amount, estimated_fee,
    creator_name, confirmer_name, confirm_opinion, approved_at,
    status, created_at, updated_at, confirmed_at, completed_at
)
SELECT CONCAT('AR20260613', LPAD(rn, 4, '0')),
       wa.id,
       wa.customer_id,
       wa.product_id,
       pp.strategy_id,
       NULL,
       CASE MOD(rn, 5)
           WHEN 0 THEN 'HOLDING_DEVIATION'
           WHEN 1 THEN 'CUSTOMER_REQUEST'
           WHEN 2 THEN 'RISK_ADJUSTMENT'
           WHEN 3 THEN 'ERROR_ACCUMULATION'
           ELSE 'MANUAL'
       END,
       wa.total_asset,
       wa.available_cash,
       pp.risk_level,
       pp.risk_level,
       0.080000 + rn / 1000,
       2000 + rn * 80,
       1500 + rn * 60,
       5 + rn,
       '投顾人员',
       CASE WHEN rn >= 4 THEN '投顾主管' ELSE NULL END,
       CASE WHEN rn >= 4 THEN '账户调仓方案已确认' ELSE NULL END,
       CASE WHEN rn >= 4 THEN TIMESTAMP('2026-06-13 10:00:00') + INTERVAL rn MINUTE ELSE NULL END,
       CASE
           WHEN rn <= 3 THEN 'ANALYZED'
           WHEN rn <= 5 THEN 'VALIDATED'
           WHEN rn <= 7 THEN 'CONFIRMED'
           WHEN rn <= 10 THEN 'ORDER_GENERATED'
           WHEN rn <= 12 THEN 'EXECUTING'
           WHEN rn <= 15 THEN 'COMPLETED'
           ELSE 'VALIDATED'
       END,
       TIMESTAMP('2026-06-13 08:00:00') + INTERVAL rn MINUTE,
       TIMESTAMP('2026-06-13 08:05:00') + INTERVAL rn MINUTE,
       CASE WHEN rn >= 4 THEN TIMESTAMP('2026-06-13 10:00:00') + INTERVAL rn MINUTE ELSE NULL END,
       CASE WHEN rn BETWEEN 13 AND 15 THEN TIMESTAMP('2026-06-13 16:00:00') + INTERVAL rn MINUTE ELSE NULL END
FROM (
    SELECT wa.*, ROW_NUMBER() OVER (ORDER BY wa.id) AS rn
    FROM wealth_account wa
    WHERE wa.status = 'ACTIVE'
      AND EXISTS (SELECT 1 FROM portfolio_holding ph WHERE ph.product_id = wa.product_id)
    ORDER BY wa.id
    LIMIT 20
) wa
JOIN portfolio_product pp ON pp.id = wa.product_id
ON DUPLICATE KEY UPDATE
    status = VALUES(status),
    max_deviation = VALUES(max_deviation),
    estimated_buy_amount = VALUES(estimated_buy_amount),
    estimated_sell_amount = VALUES(estimated_sell_amount),
    estimated_fee = VALUES(estimated_fee);

INSERT INTO account_rebalance_detail (
    account_rebalance_id, fund_id, standard_weight, current_weight,
    weight_deviation, current_market_value, target_market_value,
    adjustment_direction, adjustment_amount, estimated_share,
    adjustment_reason, create_time
)
SELECT ar.id,
       ph.fund_id,
       ph.target_weight,
       COALESCE(ap.market_value / NULLIF(ar.total_asset, 0), 0),
       COALESCE(ap.market_value / NULLIF(ar.total_asset, 0), 0) - ph.target_weight,
       COALESCE(ap.market_value, 0),
       ar.total_asset * ph.target_weight,
       CASE
           WHEN ar.total_asset * ph.target_weight - COALESCE(ap.market_value, 0) > 1 THEN 'BUY'
           WHEN ar.total_asset * ph.target_weight - COALESCE(ap.market_value, 0) < -1 THEN 'SELL'
           ELSE 'HOLD'
       END,
       ABS(ar.total_asset * ph.target_weight - COALESCE(ap.market_value, 0)),
       ABS(ar.total_asset * ph.target_weight - COALESCE(ap.market_value, 0)) / COALESCE(NULLIF(f.latest_nav, 0), 1),
       '根据账户当前权重与标准组合权重差异生成调仓建议。',
       ar.created_at
FROM account_rebalance ar
JOIN portfolio_holding ph ON ph.product_id = ar.product_id
LEFT JOIN account_position ap ON ap.wealth_account_id = ar.account_id AND ap.fund_id = ph.fund_id
LEFT JOIN fund f ON f.id = ph.fund_id
WHERE ar.rebalance_no LIKE 'AR20260613%'
  AND NOT EXISTS (
      SELECT 1 FROM account_rebalance_detail existing
      WHERE existing.account_rebalance_id = ar.id
        AND existing.fund_id = ph.fund_id
  );

INSERT INTO account_rebalance_snapshot (
    account_rebalance_id, snapshot_type, fund_id, weight,
    market_value, share, create_time
)
SELECT d.account_rebalance_id, snapshot_type, d.fund_id,
       CASE snapshot_type
           WHEN 'BEFORE' THEN d.current_weight
           ELSE d.standard_weight
       END,
       CASE snapshot_type
           WHEN 'BEFORE' THEN d.current_market_value
           ELSE d.target_market_value
       END,
       d.estimated_share,
       d.create_time
FROM account_rebalance_detail d
JOIN (
    SELECT 'BEFORE' AS snapshot_type UNION ALL
    SELECT 'STANDARD' UNION ALL
    SELECT 'AFTER'
) s
WHERE NOT EXISTS (
    SELECT 1 FROM account_rebalance_snapshot existing
    WHERE existing.account_rebalance_id = d.account_rebalance_id
      AND existing.snapshot_type = s.snapshot_type
      AND existing.fund_id = d.fund_id
);

INSERT INTO trade_order (
    order_no, task_id, product_id, wealth_account_id, account_rebalance_id,
    order_type, source_type, status, submitted_at, created_at, updated_at
)
SELECT CONCAT('TO20260613', LPAD(500 + rn, 4, '0')),
       NULL,
       ar.product_id,
       ar.account_id,
       ar.id,
       'ACCOUNT_REBALANCE',
       'ACCOUNT_REBALANCE',
       CASE
           WHEN rn <= 5 THEN 'CREATED'
           WHEN rn <= 10 THEN 'SUBMITTED'
           ELSE 'CONFIRMED'
       END,
       CASE WHEN rn > 5 THEN TIMESTAMP('2026-06-13 13:30:00') + INTERVAL rn MINUTE ELSE NULL END,
       TIMESTAMP('2026-06-13 12:30:00') + INTERVAL rn MINUTE,
       TIMESTAMP('2026-06-13 12:35:00') + INTERVAL rn MINUTE
FROM (
    SELECT ar.*, ROW_NUMBER() OVER (ORDER BY ar.id) AS rn
    FROM account_rebalance ar
    WHERE ar.rebalance_no LIKE 'AR20260613%'
    ORDER BY ar.id
    LIMIT 15
) ar
ON DUPLICATE KEY UPDATE
    status = VALUES(status),
    submitted_at = VALUES(submitted_at),
    account_rebalance_id = VALUES(account_rebalance_id);

UPDATE account_rebalance ar
JOIN trade_order o ON o.account_rebalance_id = ar.id AND o.order_no LIKE 'TO20260613%'
SET ar.trade_order_id = o.id,
    ar.status = CASE
        WHEN o.status = 'CREATED' THEN 'ORDER_GENERATED'
        WHEN o.status = 'SUBMITTED' THEN 'EXECUTING'
        ELSE 'COMPLETED'
    END,
    ar.completed_at = CASE WHEN o.status = 'CONFIRMED' THEN TIMESTAMP('2026-06-13 16:30:00') ELSE ar.completed_at END
WHERE ar.rebalance_no LIKE 'AR20260613%';

INSERT INTO trade_order_item (
    order_id, fund_id, direction, amount, share_amount, status, created_at, updated_at
)
SELECT o.id,
       d.fund_id,
       d.adjustment_direction,
       d.adjustment_amount,
       CASE WHEN d.adjustment_direction = 'SELL' THEN d.estimated_share ELSE NULL END,
       CASE WHEN o.status = 'CONFIRMED' THEN 'CONFIRMED' WHEN o.status = 'SUBMITTED' THEN 'SUBMITTED' ELSE 'CREATED' END,
       o.created_at,
       o.updated_at
FROM trade_order o
JOIN account_rebalance_detail d ON d.account_rebalance_id = o.account_rebalance_id
WHERE o.order_no LIKE 'TO20260613%'
  AND d.adjustment_direction IN ('BUY', 'SELL')
  AND d.adjustment_amount >= 1
  AND NOT EXISTS (SELECT 1 FROM trade_order_item existing WHERE existing.order_id = o.id);

INSERT INTO delivery_order (
    delivery_no, order_id, order_item_id, wealth_account_id, fund_id,
    direction, confirmed_amount, confirmed_share, result, error_code,
    error_reason, confirmed_at, created_at
)
SELECT CONCAT('ST20260613', LPAD(800 + ROW_NUMBER() OVER (ORDER BY item.id), 4, '0')),
       o.id,
       item.id,
       o.wealth_account_id,
       item.fund_id,
       item.direction,
       CASE WHEN o.status = 'CONFIRMED' THEN item.amount ELSE NULL END,
       CASE WHEN o.status = 'CONFIRMED' THEN item.share_amount ELSE NULL END,
       CASE WHEN o.status = 'CONFIRMED' THEN 'SUCCESS' ELSE 'PENDING' END,
       NULL,
       NULL,
       TIMESTAMP('2026-06-13 15:30:00') + INTERVAL item.id SECOND,
       TIMESTAMP('2026-06-13 15:00:00') + INTERVAL item.id SECOND
FROM trade_order o
JOIN trade_order_item item ON item.order_id = o.id
WHERE o.order_no LIKE 'TO20260613%'
  AND o.status IN ('SUBMITTED', 'CONFIRMED')
  AND NOT EXISTS (SELECT 1 FROM delivery_order d WHERE d.order_item_id = item.id);
