SET NAMES utf8mb4;
SET collation_connection = 'utf8mb4_unicode_ci';

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE fee_detail ADD COLUMN fee_no VARCHAR(64) DEFAULT NULL AFTER id',
        'SELECT 1')
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fee_detail' AND COLUMN_NAME = 'fee_no'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE fee_detail ADD COLUMN customer_id BIGINT DEFAULT NULL AFTER fee_no',
        'SELECT 1')
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fee_detail' AND COLUMN_NAME = 'customer_id'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE fee_detail ADD COLUMN order_id BIGINT DEFAULT NULL AFTER product_id',
        'SELECT 1')
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fee_detail' AND COLUMN_NAME = 'order_id'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE fee_detail ADD COLUMN trade_order_id BIGINT DEFAULT NULL AFTER order_id',
        'SELECT 1')
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fee_detail' AND COLUMN_NAME = 'trade_order_id'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE fee_detail ADD COLUMN settlement_id BIGINT DEFAULT NULL AFTER trade_order_id',
        'SELECT 1')
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fee_detail' AND COLUMN_NAME = 'settlement_id'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE fee_detail ADD COLUMN calculation_base DECIMAL(20, 6) DEFAULT NULL AFTER fee_rate',
        'SELECT 1')
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fee_detail' AND COLUMN_NAME = 'calculation_base'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE fee_detail ADD COLUMN fee_description VARCHAR(500) DEFAULT NULL AFTER calculation_base',
        'SELECT 1')
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fee_detail' AND COLUMN_NAME = 'fee_description'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE fee_detail ADD COLUMN charge_date DATE DEFAULT NULL AFTER fee_description',
        'SELECT 1')
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fee_detail' AND COLUMN_NAME = 'charge_date'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE fee_detail ADD COLUMN status VARCHAR(32) NOT NULL DEFAULT ''CHARGED'' AFTER charge_date',
        'SELECT 1')
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fee_detail' AND COLUMN_NAME = 'status'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE fee_detail ADD COLUMN create_time DATETIME DEFAULT NULL AFTER status',
        'SELECT 1')
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fee_detail' AND COLUMN_NAME = 'create_time'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

UPDATE fee_detail fd
JOIN wealth_account wa ON wa.id = fd.account_id
SET fd.customer_id = COALESCE(fd.customer_id, wa.customer_id),
    fd.fee_no = COALESCE(fd.fee_no, CONCAT('FEE', DATE_FORMAT(COALESCE(fd.fee_date, CURDATE()), '%Y%m%d'), LPAD(fd.id, 6, '0'))),
    fd.charge_date = COALESCE(fd.charge_date, fd.fee_date),
    fd.status = COALESCE(fd.status, 'CHARGED'),
    fd.calculation_base = COALESCE(fd.calculation_base, CASE WHEN fd.fee_rate IS NOT NULL AND fd.fee_rate > 0 THEN ROUND(fd.fee_amount / fd.fee_rate, 6) ELSE fd.fee_amount END),
    fd.fee_description = COALESCE(fd.fee_description, fd.remark),
    fd.create_time = COALESCE(fd.create_time, fd.created_at);

SET @client_customer_id = (SELECT id FROM customer WHERE customer_no = 'CUST20260001' LIMIT 1);
SET @p1 = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026001' LIMIT 1);
SET @p2 = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026002' LIMIT 1);
SET @p3 = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026003' LIMIT 1);
SET @p4 = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026004' LIMIT 1);

INSERT INTO wealth_account (
    account_no, customer_id, customer_no, customer_name, product_id, status,
    available_cash, frozen_amount, total_asset, created_at, updated_at
)
SELECT seed.account_no,
       @client_customer_id,
       'CUST20260001',
       '张明远',
       seed.product_id,
       'ACTIVE',
       seed.available_cash,
       0.000000,
       seed.total_asset,
       seed.created_at,
       CURRENT_TIMESTAMP
FROM (
    SELECT 'WA20260001' account_no, @p1 product_id, 28500.000000 available_cash, 168800.000000 total_asset, TIMESTAMP('2025-12-18 09:20:00') created_at UNION ALL
    SELECT 'WA20260002', @p2, 18300.000000, 132600.000000, TIMESTAMP('2026-01-08 10:10:00') UNION ALL
    SELECT 'WA20260003', @p3, 12100.000000, 97500.000000, TIMESTAMP('2026-02-12 11:05:00') UNION ALL
    SELECT 'WA20260004', @p4, 9600.000000, 72400.000000, TIMESTAMP('2026-03-18 14:30:00')
) seed
WHERE @client_customer_id IS NOT NULL AND seed.product_id IS NOT NULL
ON DUPLICATE KEY UPDATE
    customer_id = VALUES(customer_id),
    customer_no = VALUES(customer_no),
    customer_name = VALUES(customer_name),
    product_id = VALUES(product_id),
    status = VALUES(status),
    available_cash = VALUES(available_cash),
    frozen_amount = VALUES(frozen_amount),
    total_asset = VALUES(total_asset),
    updated_at = CURRENT_TIMESTAMP;

SET @wa1 = (SELECT id FROM wealth_account WHERE account_no = 'WA20260001' LIMIT 1);
SET @wa2 = (SELECT id FROM wealth_account WHERE account_no = 'WA20260002' LIMIT 1);
SET @wa3 = (SELECT id FROM wealth_account WHERE account_no = 'WA20260003' LIMIT 1);
SET @wa4 = (SELECT id FROM wealth_account WHERE account_no = 'WA20260004' LIMIT 1);

INSERT INTO product_performance (product_id, performance_date, nav, daily_return, cumulative_return)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 179
),
products AS (
    SELECT @p1 AS product_id, 1 AS product_seq UNION ALL
    SELECT @p2, 2 UNION ALL
    SELECT @p3, 3 UNION ALL
    SELECT @p4, 4
)
SELECT p.product_id,
       DATE_SUB('2026-06-14', INTERVAL (180 - seq.n) DAY),
       ROUND(1.000000 + seq.n * (0.000520 + p.product_seq * 0.000040) + MOD(seq.n + p.product_seq, 9) * 0.000350, 6),
       ROUND(0.020000 + MOD(seq.n + p.product_seq, 7) * 0.006000 - CASE WHEN MOD(seq.n, 37) = 0 THEN 0.080000 ELSE 0 END, 6),
       ROUND(seq.n * (0.000520 + p.product_seq * 0.000040), 6)
FROM seq
JOIN products p
WHERE p.product_id IS NOT NULL
ON DUPLICATE KEY UPDATE
    nav = VALUES(nav),
    daily_return = VALUES(daily_return),
    cumulative_return = VALUES(cumulative_return);

DELETE FROM account_position
WHERE wealth_account_id IN (@wa1, @wa2, @wa3, @wa4);

INSERT INTO account_position (
    wealth_account_id, fund_id, share_amount, market_value, cost_amount, created_at, updated_at
)
SELECT account_rows.account_id,
       holdings.fund_id,
       ROUND(account_rows.market_value * holdings.weight_ratio / latest_nav.nav, 6),
       ROUND(account_rows.market_value * holdings.weight_ratio, 6),
       ROUND(account_rows.market_value * holdings.weight_ratio * (0.925000 + holdings.rn * 0.006000), 6),
       account_rows.created_at,
       CURRENT_TIMESTAMP
FROM (
    SELECT @wa1 account_id, @p1 product_id, 140300.000000 market_value, TIMESTAMP('2025-12-18 09:20:00') created_at UNION ALL
    SELECT @wa2, @p2, 114300.000000, TIMESTAMP('2026-01-08 10:10:00') UNION ALL
    SELECT @wa3, @p3, 85400.000000, TIMESTAMP('2026-02-12 11:05:00') UNION ALL
    SELECT @wa4, @p4, 62800.000000, TIMESTAMP('2026-03-18 14:30:00')
) account_rows
JOIN (
    SELECT product_id,
           fund_id,
           CASE WHEN target_weight > 1 THEN target_weight / 100 ELSE target_weight END AS weight_ratio,
           ROW_NUMBER() OVER (PARTITION BY product_id ORDER BY sort_no ASC, id ASC) rn
    FROM portfolio_holding
    WHERE product_id IN (@p1, @p2, @p3, @p4)
) holdings ON holdings.product_id = account_rows.product_id AND holdings.rn <= 4
JOIN (
    SELECT id fund_id, GREATEST(latest_nav, 0.000001) nav
    FROM fund
) latest_nav ON latest_nav.fund_id = holdings.fund_id
WHERE account_rows.account_id IS NOT NULL
  AND account_rows.product_id IS NOT NULL
ON DUPLICATE KEY UPDATE
    share_amount = VALUES(share_amount),
    market_value = VALUES(market_value),
    cost_amount = VALUES(cost_amount),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM wealth_account_asset
WHERE account_id IN (@wa1, @wa2, @wa3, @wa4)
  AND asset_date BETWEEN '2025-12-17' AND '2026-06-14';

INSERT INTO wealth_account_asset (
    account_id, asset_date, total_asset, available_amount, frozen_amount,
    market_value, accumulated_income, daily_income
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 180
),
accounts AS (
    SELECT @wa1 account_id, 125000.000000 base_market, 22000.000000 base_cash, 1 account_seq UNION ALL
    SELECT @wa2, 97000.000000, 16000.000000, 2 UNION ALL
    SELECT @wa3, 73000.000000, 10500.000000, 3 UNION ALL
    SELECT @wa4, 52000.000000, 8200.000000, 4
)
SELECT a.account_id,
       DATE_SUB('2026-06-14', INTERVAL (179 - seq.n) DAY),
       ROUND(a.base_market + a.base_cash + seq.n * (78 + a.account_seq * 11) + MOD(seq.n, 8) * 43, 6),
       ROUND(a.base_cash + MOD(seq.n, 10) * 120, 6),
       0.000000,
       ROUND(a.base_market + seq.n * (64 + a.account_seq * 8) + MOD(seq.n, 9) * 36, 6),
       ROUND(1800.000000 + seq.n * (32 + a.account_seq * 4) + MOD(seq.n, 7) * 18, 6),
       ROUND(35.000000 + MOD(seq.n + a.account_seq, 11) * 6.500000 - CASE WHEN MOD(seq.n, 23) = 0 THEN 22.000000 ELSE 0 END, 6)
FROM seq
JOIN accounts a
WHERE a.account_id IS NOT NULL
ON DUPLICATE KEY UPDATE
    total_asset = VALUES(total_asset),
    available_amount = VALUES(available_amount),
    frozen_amount = VALUES(frozen_amount),
    market_value = VALUES(market_value),
    accumulated_income = VALUES(accumulated_income),
    daily_income = VALUES(daily_income);

UPDATE wealth_account wa
JOIN (
    SELECT account_id, total_asset, available_amount
    FROM wealth_account_asset
    WHERE asset_date = '2026-06-14'
) latest ON latest.account_id = wa.id
SET wa.total_asset = latest.total_asset,
    wa.available_cash = latest.available_amount,
    wa.updated_at = CURRENT_TIMESTAMP
WHERE wa.id IN (@wa1, @wa2, @wa3, @wa4);

DELETE FROM fee_detail
WHERE fee_no LIKE 'C2FEE2026%';

DELETE FROM client_message
WHERE message_key LIKE 'C2-ORDER-%'
   OR message_key LIKE 'C2-FEE-%';

DELETE FROM transaction_flow
WHERE flow_no LIKE 'C2TF2026%';

DELETE d
FROM delivery_order d
JOIN trade_order o ON o.id = d.order_id
WHERE o.order_no LIKE 'C2TO2026%';

DELETE i
FROM trade_order_item i
JOIN trade_order o ON o.id = i.order_id
WHERE o.order_no LIKE 'C2TO2026%';

DELETE FROM trade_order
WHERE order_no LIKE 'C2TO2026%';

INSERT INTO trade_order (
    order_no, task_id, product_id, wealth_account_id, order_type, source_type,
    status, reject_reason, submitted_at, created_at, updated_at
)
WITH RECURSIVE seq(n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 36
),
account_rows AS (
    SELECT @wa1 account_id, @p1 product_id, 1 account_seq UNION ALL
    SELECT @wa2, @p2, 2 UNION ALL
    SELECT @wa3, @p3, 3 UNION ALL
    SELECT @wa4, @p4, 4
)
SELECT CONCAT('C2TO2026', LPAD(seq.n, 4, '0')),
       NULL,
       a.product_id,
       a.account_id,
       CASE
           WHEN seq.n IN (1,2,3,4,5,6,7,8,9,10,11,12,31,35) THEN 'BUY'
           WHEN seq.n IN (13,14,15,16,17,18,19,20,32,36) THEN 'REDEEM'
           WHEN seq.n IN (21,22,23,24,25,26,27,33) THEN 'REBALANCE'
           ELSE 'ERROR_RETRY'
       END,
       'CLIENT_ORDER',
       CASE
           WHEN seq.n BETWEEN 1 AND 22 THEN 'CONFIRMED'
           WHEN seq.n IN (23,24,25,33) THEN 'PROCESSING'
           WHEN seq.n IN (26,27,28,35) THEN 'PARTIAL_CONFIRMED'
           WHEN seq.n IN (29,30,31,36) THEN 'FAILED'
           WHEN seq.n = 32 THEN 'REJECTED'
           ELSE 'CONFIRMED'
       END,
       CASE
           WHEN seq.n IN (29,30,31,36) THEN '基金公司确认失败，已进入差错处理流程。'
           WHEN seq.n = 32 THEN '客户风险等级与产品要求不匹配，本次申请已驳回。'
           ELSE NULL
       END,
       TIMESTAMP('2026-05-10 09:20:00') + INTERVAL seq.n DAY + INTERVAL MOD(seq.n, 7) HOUR,
       TIMESTAMP('2026-05-10 09:10:00') + INTERVAL seq.n DAY + INTERVAL MOD(seq.n, 7) HOUR,
       TIMESTAMP('2026-05-10 09:30:00') + INTERVAL seq.n DAY + INTERVAL MOD(seq.n, 7) HOUR
FROM seq
JOIN account_rows a ON a.account_seq = 1 + MOD(seq.n - 1, 4)
WHERE a.account_id IS NOT NULL AND a.product_id IS NOT NULL;

INSERT INTO trade_order_item (
    order_id, fund_id, direction, amount, share_amount, status, created_at, updated_at
)
SELECT o.id,
       h.fund_id,
       CASE
           WHEN o.order_type = 'REDEEM' THEN 'SELL'
           WHEN o.order_type = 'REBALANCE' AND h.rn IN (2, 4) THEN 'SELL'
           ELSE 'BUY'
       END,
       ROUND((4200.000000 + order_seq.n * 130 + h.rn * 280) * h.weight_ratio * 3, 6),
       ROUND(((4200.000000 + order_seq.n * 130 + h.rn * 280) * h.weight_ratio * 3) / GREATEST(f.latest_nav, 0.000001), 6),
       CASE
           WHEN o.status = 'CONFIRMED' THEN 'CONFIRMED'
           WHEN o.status = 'PARTIAL_CONFIRMED' AND h.rn <= 2 THEN 'CONFIRMED'
           WHEN o.status = 'PARTIAL_CONFIRMED' THEN 'FAILED'
           WHEN o.status = 'FAILED' THEN 'FAILED'
           WHEN o.status = 'REJECTED' THEN 'REJECTED'
           ELSE 'SUBMITTED'
       END,
       o.created_at,
       o.updated_at
FROM trade_order o
JOIN (
    SELECT id,
           CAST(SUBSTRING(order_no, 9) AS UNSIGNED) n
    FROM trade_order
    WHERE order_no LIKE 'C2TO2026%'
) order_seq ON order_seq.id = o.id
JOIN (
    SELECT product_id,
           fund_id,
           CASE WHEN target_weight > 1 THEN target_weight / 100 ELSE target_weight END AS weight_ratio,
           ROW_NUMBER() OVER (PARTITION BY product_id ORDER BY sort_no ASC, id ASC) rn
    FROM portfolio_holding
    WHERE product_id IN (@p1, @p2, @p3, @p4)
) h ON h.product_id = o.product_id AND h.rn <= 3
JOIN fund f ON f.id = h.fund_id
WHERE o.order_no LIKE 'C2TO2026%';

INSERT INTO delivery_order (
    delivery_no, order_id, order_item_id, wealth_account_id, fund_id,
    direction, confirmed_amount, confirmed_share, result, error_code,
    error_reason, confirmed_at, created_at
)
SELECT CONCAT('C2ST2026', LPAD(order_seq.n, 4, '0'), LPAD(item_seq.rn, 2, '0')),
       o.id,
       i.id,
       o.wealth_account_id,
       i.fund_id,
       i.direction,
       CASE
           WHEN o.status = 'CONFIRMED' THEN i.amount
           WHEN o.status = 'PARTIAL_CONFIRMED' AND item_seq.rn <= 2 THEN ROUND(i.amount * 0.920000, 6)
           ELSE NULL
       END,
       CASE
           WHEN o.status = 'CONFIRMED' THEN i.share_amount
           WHEN o.status = 'PARTIAL_CONFIRMED' AND item_seq.rn <= 2 THEN ROUND(i.share_amount * 0.920000, 6)
           ELSE NULL
       END,
       CASE
           WHEN o.status = 'CONFIRMED' THEN 'SUCCESS'
           WHEN o.status = 'PARTIAL_CONFIRMED' AND item_seq.rn <= 2 THEN 'PARTIAL_SUCCESS'
           WHEN o.status IN ('FAILED', 'PARTIAL_CONFIRMED') THEN 'FAILED'
           WHEN o.status = 'REJECTED' THEN 'CANCELLED'
           ELSE 'PENDING'
       END,
       CASE
           WHEN o.status IN ('FAILED', 'PARTIAL_CONFIRMED') AND item_seq.rn >= 3 THEN 'CONFIRM_FAILED'
           ELSE NULL
       END,
       CASE
           WHEN o.status IN ('FAILED', 'PARTIAL_CONFIRMED') AND item_seq.rn >= 3 THEN '基金公司确认失败，系统已记录差错原因。'
           ELSE NULL
       END,
       o.submitted_at + INTERVAL (5 + item_seq.rn) HOUR,
       o.submitted_at + INTERVAL (4 + item_seq.rn) HOUR
FROM trade_order o
JOIN (
    SELECT id,
           CAST(SUBSTRING(order_no, 9) AS UNSIGNED) n
    FROM trade_order
    WHERE order_no LIKE 'C2TO2026%'
) order_seq ON order_seq.id = o.id
JOIN (
    SELECT id, order_id, fund_id, direction, amount, share_amount,
           ROW_NUMBER() OVER (PARTITION BY order_id ORDER BY id ASC) rn
    FROM trade_order_item
) item_seq ON item_seq.order_id = o.id
JOIN trade_order_item i ON i.id = item_seq.id
WHERE o.order_no LIKE 'C2TO2026%';

UPDATE trade_order c2
JOIN trade_order origin ON origin.order_no = 'C2TO20260029'
SET c2.original_order_id = origin.id,
    c2.original_delivery_id = (
        SELECT d.id
        FROM delivery_order d
        WHERE d.order_id = origin.id
        ORDER BY d.id
        LIMIT 1
    ),
    c2.updated_at = CURRENT_TIMESTAMP
WHERE c2.order_type = 'ERROR_RETRY'
  AND c2.order_no LIKE 'C2TO2026%';

INSERT INTO fee_detail (
    fee_no, customer_id, account_id, product_id, order_id, trade_order_id, settlement_id,
    fee_type, fee_amount, fee_date, fee_rate, calculation_base, fee_description,
    charge_date, status, create_time, remark
)
WITH RECURSIVE seq(n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 48
),
orders AS (
    SELECT o.id order_id,
           o.product_id,
           o.wealth_account_id account_id,
           CAST(SUBSTRING(o.order_no, 9) AS UNSIGNED) order_seq
    FROM trade_order o
    WHERE o.order_no LIKE 'C2TO2026%'
),
settlements AS (
    SELECT d.id settlement_id,
           d.order_id,
           ROW_NUMBER() OVER (PARTITION BY d.order_id ORDER BY d.id ASC) rn
    FROM delivery_order d
    JOIN trade_order o ON o.id = d.order_id
    WHERE o.order_no LIKE 'C2TO2026%'
)
SELECT CONCAT('C2FEE2026', LPAD(seq.n, 4, '0')),
       @client_customer_id,
       o.account_id,
       o.product_id,
       o.order_id,
       o.order_id,
       s.settlement_id,
       CASE MOD(seq.n, 6)
           WHEN 0 THEN 'ADVISORY_FEE'
           WHEN 1 THEN 'SUBSCRIPTION_FEE'
           WHEN 2 THEN 'REDEMPTION_FEE'
           WHEN 3 THEN 'MANAGEMENT_FEE'
           WHEN 4 THEN 'TRANSACTION_FEE'
           ELSE 'PERFORMANCE_FEE'
       END,
       ROUND(8.000000 + seq.n * 1.170000 + MOD(seq.n, 5) * 0.650000, 6),
       DATE_ADD('2025-07-15', INTERVAL FLOOR((seq.n - 1) / 4) MONTH),
       CASE MOD(seq.n, 6)
           WHEN 0 THEN 0.000300
           WHEN 1 THEN 0.000120
           WHEN 2 THEN 0.000150
           WHEN 3 THEN 0.000180
           WHEN 4 THEN 0.000080
           ELSE 0.000100
       END,
       ROUND(32000.000000 + seq.n * 870.000000, 6),
       CASE MOD(seq.n, 6)
           WHEN 0 THEN '投顾服务费按产品规则和持有资产计算。'
           WHEN 1 THEN '申购费依据产品交易规则计算。'
           WHEN 2 THEN '赎回费依据产品交易规则计算。'
           WHEN 3 THEN '管理费按组合服务规则计提。'
           WHEN 4 THEN '交易费用来自基金级确认结果。'
           ELSE '业绩报酬按组合收益表现计提。'
       END,
       DATE_ADD('2025-07-15', INTERVAL FLOOR((seq.n - 1) / 4) MONTH),
       CASE WHEN seq.n IN (7, 19, 31, 43) THEN 'PENDING' ELSE 'CHARGED' END,
       TIMESTAMP(DATE_ADD('2025-07-15', INTERVAL FLOOR((seq.n - 1) / 4) MONTH), '16:00:00'),
       '客户费用明细'
FROM seq
JOIN orders o ON o.order_seq = 1 + MOD(seq.n - 1, 36)
LEFT JOIN settlements s ON s.order_id = o.order_id AND s.rn = 1 + MOD(seq.n, 3)
WHERE @client_customer_id IS NOT NULL;

INSERT INTO transaction_flow (
    account_id, customer_id, product_id, flow_no, flow_type, amount,
    before_amount, after_amount, status, flow_time, remark
)
SELECT o.wealth_account_id,
       @client_customer_id,
       o.product_id,
       CONCAT('C2TF2026', LPAD(order_seq.n, 4, '0')),
       CASE o.order_type
           WHEN 'BUY' THEN 'BUY_CONFIRM'
           WHEN 'REDEEM' THEN 'REDEEM_CONFIRM'
           WHEN 'REBALANCE' THEN 'REBALANCE_CONFIRM'
           ELSE 'ERROR_RETRY'
       END,
       CASE
           WHEN o.order_type = 'BUY' THEN -1 * (5600.000000 + order_seq.n * 120)
           WHEN o.order_type = 'REDEEM' THEN 3200.000000 + order_seq.n * 85
           ELSE 1800.000000 + order_seq.n * 45
       END,
       86000.000000 + order_seq.n * 230,
       86000.000000 + order_seq.n * 230 + CASE WHEN o.order_type = 'BUY' THEN -4200 ELSE 2600 END,
       CASE WHEN o.status IN ('FAILED', 'REJECTED') THEN 'FAILED' ELSE 'SUCCESS' END,
       o.submitted_at + INTERVAL 7 HOUR,
       CASE o.order_type
           WHEN 'BUY' THEN '买入委托确认流水'
           WHEN 'REDEEM' THEN '赎回委托确认流水'
           WHEN 'REBALANCE' THEN '调仓确认流水'
           ELSE '差错补单流水'
       END
FROM trade_order o
JOIN (
    SELECT id,
           CAST(SUBSTRING(order_no, 9) AS UNSIGNED) n
    FROM trade_order
    WHERE order_no LIKE 'C2TO2026%'
) order_seq ON order_seq.id = o.id
ON DUPLICATE KEY UPDATE
    amount = VALUES(amount),
    status = VALUES(status),
    flow_time = VALUES(flow_time),
    remark = VALUES(remark),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO client_message (
    customer_id, message_key, category, title, summary, content, priority,
    action_text, action_path, related_type, related_id, read_status, create_time
)
SELECT @client_customer_id,
       CONCAT('C2-ORDER-', o.order_no),
       'TRADE',
       CASE
           WHEN o.status = 'CONFIRMED' THEN CONCAT(
               CASE o.order_type
                   WHEN 'BUY' THEN '买入'
                   WHEN 'REDEEM' THEN '赎回'
                   WHEN 'REBALANCE' THEN '调仓'
                   ELSE '差错补单'
               END,
               '委托已确认'
           )
           WHEN o.status = 'PARTIAL_CONFIRMED' THEN '委托部分确认'
           WHEN o.status IN ('FAILED', 'REJECTED') THEN '委托处理异常'
           ELSE '委托处理中'
       END,
       CASE
           WHEN o.status = 'CONFIRMED' THEN CONCAT('您提交的“', p.product_name, '”委托已完成确认。')
           WHEN o.status = 'PARTIAL_CONFIRMED' THEN '您的部分基金交易已确认，其余交易仍在处理中。'
           WHEN o.status IN ('FAILED', 'REJECTED') THEN '本次委托存在未成功确认的交易，请查看委托详情。'
           ELSE '您的委托正在处理中，可查看最新进度。'
       END,
       CASE
           WHEN o.status = 'CONFIRMED' THEN CONCAT('您提交的“', p.product_name, '”委托已完成确认，可在持仓详情中查看。')
           WHEN o.status = 'PARTIAL_CONFIRMED' THEN '您的部分基金交易已确认，其余交易仍在处理中。'
           WHEN o.status IN ('FAILED', 'REJECTED') THEN '本次委托存在未成功确认的交易，请查看委托详情。'
           ELSE '您的委托正在处理中，可查看最新进度。'
       END,
       CASE WHEN o.status IN ('FAILED', 'REJECTED') THEN 'HIGH' ELSE 'MEDIUM' END,
       '查看委托',
       CONCAT('/client/orders/', o.id),
       'ORDER',
       o.id,
       'UNREAD',
       o.submitted_at
FROM trade_order o
JOIN portfolio_product p ON p.id = o.product_id
WHERE o.order_no LIKE 'C2TO2026%'
  AND o.order_no IN ('C2TO20260001', 'C2TO20260026', 'C2TO20260029', 'C2TO20260035')
ON DUPLICATE KEY UPDATE
    title = VALUES(title),
    summary = VALUES(summary),
    content = VALUES(content),
    action_path = VALUES(action_path),
    related_id = VALUES(related_id),
    update_time = CURRENT_TIMESTAMP;

INSERT INTO client_message (
    customer_id, message_key, category, title, summary, content, priority,
    action_text, action_path, related_type, related_id, read_status, create_time
)
SELECT @client_customer_id,
       CONCAT('C2-FEE-', fd.fee_no),
       'TRADE',
       '投顾服务费已扣收',
       '本月投顾服务费已完成扣收，可在费用明细中查看。',
       '本月投顾服务费已完成扣收，可在费用明细中查看。',
       'MEDIUM',
       '查看费用',
       '/client/fees',
       'FEE',
       fd.id,
       'UNREAD',
       TIMESTAMP(fd.charge_date, '17:00:00')
FROM fee_detail fd
WHERE fd.fee_no IN ('C2FEE20260001', 'C2FEE20260013', 'C2FEE20260025', 'C2FEE20260037')
ON DUPLICATE KEY UPDATE
    title = VALUES(title),
    summary = VALUES(summary),
    content = VALUES(content),
    action_path = VALUES(action_path),
    related_id = VALUES(related_id),
    update_time = CURRENT_TIMESTAMP;

DELETE FROM portfolio_product_disclosure
WHERE disclosure_no LIKE 'C2D2026%';

INSERT INTO portfolio_product_disclosure (
    product_id, disclosure_no, title, disclosure_type, summary, content,
    file_url, publish_time, effective_date, creator_name, status,
    visibility_scope, important_flag, risk_level, is_deleted
)
SELECT product_rows.product_id,
       CONCAT('C2D2026', LPAD(product_rows.seq, 3, '0')),
       CONCAT(p.product_name, product_rows.title_suffix),
       product_rows.disclosure_type,
       product_rows.summary_text,
       CONCAT('尊敬的投资者，', p.product_name, product_rows.summary_text, '请结合账户持仓、费用明细和风险等级审慎阅读。'),
       NULL,
       TIMESTAMP('2026-06-14 09:00:00') - INTERVAL product_rows.seq HOUR,
       DATE('2026-06-14'),
       '运营披露专员',
       'PUBLISHED',
       'PRODUCT_HOLDERS',
       CASE WHEN product_rows.disclosure_type = 'RISK_NOTICE' THEN 1 ELSE 0 END,
       p.risk_level,
       0
FROM (
    SELECT 1 seq, @p1 product_id, '最新产品公告' title_suffix, 'ANNOUNCEMENT' disclosure_type, '发布了最新产品公告。' summary_text UNION ALL
    SELECT 2, @p1, '风险提示', 'RISK_NOTICE', '提示市场波动和组合回撤风险。' UNION ALL
    SELECT 3, @p2, '月度报告披露', 'MONTHLY_REPORT', '披露月度收益、持仓和费用情况。' UNION ALL
    SELECT 4, @p2, '调仓通知', 'REBALANCE_NOTICE', '说明近期调仓方向和交易安排。' UNION ALL
    SELECT 5, @p3, '最新产品公告', 'ANNOUNCEMENT', '发布了最新产品公告。' UNION ALL
    SELECT 6, @p3, '风险提示', 'RISK_NOTICE', '提示市场波动和流动性风险。' UNION ALL
    SELECT 7, @p4, '季度报告披露', 'QUARTERLY_REPORT', '披露季度资产配置和风险指标。' UNION ALL
    SELECT 8, @p4, '风险提示', 'RISK_NOTICE', '提示集中度和净值波动风险。'
) product_rows
JOIN portfolio_product p ON p.id = product_rows.product_id
WHERE product_rows.product_id IS NOT NULL;
