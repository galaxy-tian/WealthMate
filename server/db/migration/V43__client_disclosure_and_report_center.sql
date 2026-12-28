SET NAMES utf8mb4;
SET collation_connection = 'utf8mb4_unicode_ci';

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE portfolio_product_disclosure ADD COLUMN visibility_scope VARCHAR(32) NOT NULL DEFAULT ''PUBLIC'' AFTER creator_name',
        'SELECT 1'
    )
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'portfolio_product_disclosure'
      AND COLUMN_NAME = 'visibility_scope'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE portfolio_product_disclosure ADD COLUMN important_flag TINYINT NOT NULL DEFAULT 0 AFTER visibility_scope',
        'SELECT 1'
    )
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'portfolio_product_disclosure'
      AND COLUMN_NAME = 'important_flag'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE portfolio_product_disclosure ADD COLUMN risk_level VARCHAR(32) DEFAULT NULL AFTER important_flag',
        'SELECT 1'
    )
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'portfolio_product_disclosure'
      AND COLUMN_NAME = 'risk_level'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE portfolio_product_disclosure ADD COLUMN is_deleted TINYINT NOT NULL DEFAULT 0 AFTER risk_level',
        'SELECT 1'
    )
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'portfolio_product_disclosure'
      AND COLUMN_NAME = 'is_deleted'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS portfolio_product_disclosure_target (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    disclosure_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_disclosure_target_customer (disclosure_id, customer_id),
    KEY idx_disclosure_target_customer (customer_id),
    CONSTRAINT fk_disclosure_target_disclosure FOREIGN KEY (disclosure_id) REFERENCES portfolio_product_disclosure (id),
    CONSTRAINT fk_disclosure_target_customer FOREIGN KEY (customer_id) REFERENCES customer (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS client_disclosure_read (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    disclosure_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    read_status VARCHAR(16) NOT NULL DEFAULT 'UNREAD',
    first_read_time DATETIME DEFAULT NULL,
    last_read_time DATETIME DEFAULT NULL,
    read_count INT NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_client_disclosure_read (disclosure_id, customer_id),
    KEY idx_client_disclosure_read_customer (customer_id),
    CONSTRAINT fk_client_disclosure_read_disclosure FOREIGN KEY (disclosure_id) REFERENCES portfolio_product_disclosure (id),
    CONSTRAINT fk_client_disclosure_read_customer FOREIGN KEY (customer_id) REFERENCES customer (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS client_investment_report (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_no VARCHAR(64) NOT NULL,
    customer_id BIGINT NOT NULL,
    account_id BIGINT NOT NULL,
    report_type VARCHAR(32) NOT NULL,
    report_period VARCHAR(32) NOT NULL,
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    report_title VARCHAR(128) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'GENERATED',
    publish_time DATETIME DEFAULT NULL,
    generated_at DATETIME DEFAULT NULL,
    data_version INT NOT NULL DEFAULT 1,
    summary VARCHAR(1000) DEFAULT NULL,
    risk_notice VARCHAR(500) DEFAULT NULL,
    failure_step VARCHAR(128) DEFAULT NULL,
    failure_reason VARCHAR(500) DEFAULT NULL,
    retryable TINYINT NOT NULL DEFAULT 1,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_client_report_no (report_no),
    UNIQUE KEY uk_client_report_effective (customer_id, account_id, report_type, report_period),
    KEY idx_client_report_customer (customer_id),
    KEY idx_client_report_account (account_id),
    KEY idx_client_report_period (period_start, period_end),
    CONSTRAINT fk_client_report_customer FOREIGN KEY (customer_id) REFERENCES customer (id),
    CONSTRAINT fk_client_report_account FOREIGN KEY (account_id) REFERENCES wealth_account (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS client_report_asset_summary (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_id BIGINT NOT NULL,
    opening_asset DECIMAL(20, 6) NOT NULL DEFAULT 0,
    closing_asset DECIMAL(20, 6) NOT NULL DEFAULT 0,
    available_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    invested_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    period_income DECIMAL(20, 6) NOT NULL DEFAULT 0,
    cumulative_income DECIMAL(20, 6) NOT NULL DEFAULT 0,
    period_return DECIMAL(10, 6) NOT NULL DEFAULT 0,
    cumulative_return DECIMAL(10, 6) NOT NULL DEFAULT 0,
    benchmark_return DECIMAL(10, 6) NOT NULL DEFAULT 0,
    net_cash_flow DECIMAL(20, 6) NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_report_asset_summary (report_id),
    CONSTRAINT fk_report_asset_summary_report FOREIGN KEY (report_id) REFERENCES client_investment_report (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS client_report_position (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_name_snapshot VARCHAR(128) NOT NULL,
    opening_market_value DECIMAL(20, 6) NOT NULL DEFAULT 0,
    closing_market_value DECIMAL(20, 6) NOT NULL DEFAULT 0,
    holding_ratio DECIMAL(10, 6) NOT NULL DEFAULT 0,
    period_income DECIMAL(20, 6) NOT NULL DEFAULT 0,
    income_contribution DECIMAL(10, 6) NOT NULL DEFAULT 0,
    buy_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    redeem_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_report_position_report (report_id),
    KEY idx_report_position_product (product_id),
    CONSTRAINT fk_report_position_report FOREIGN KEY (report_id) REFERENCES client_investment_report (id),
    CONSTRAINT fk_report_position_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS client_report_asset_allocation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_id BIGINT NOT NULL,
    allocation_date DATE NOT NULL,
    snapshot_type VARCHAR(32) NOT NULL,
    asset_type VARCHAR(64) NOT NULL,
    asset_ratio DECIMAL(10, 6) NOT NULL DEFAULT 0,
    asset_value DECIMAL(20, 6) NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_report_allocation_report (report_id),
    CONSTRAINT fk_report_allocation_report FOREIGN KEY (report_id) REFERENCES client_investment_report (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS client_report_risk_metric (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_id BIGINT NOT NULL,
    annual_volatility DECIMAL(10, 6) NOT NULL DEFAULT 0,
    max_drawdown DECIMAL(10, 6) NOT NULL DEFAULT 0,
    sharpe_ratio DECIMAL(10, 6) NOT NULL DEFAULT 0,
    concentration DECIMAL(10, 6) NOT NULL DEFAULT 0,
    risk_level VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    risk_change VARCHAR(500) DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_report_risk_metric (report_id),
    CONSTRAINT fk_report_risk_metric_report FOREIGN KEY (report_id) REFERENCES client_investment_report (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS client_report_fee_summary (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_id BIGINT NOT NULL,
    fee_type VARCHAR(64) NOT NULL,
    fee_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_report_fee_report (report_id),
    CONSTRAINT fk_report_fee_report FOREIGN KEY (report_id) REFERENCES client_investment_report (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS client_report_trade_summary (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_id BIGINT NOT NULL,
    trade_type VARCHAR(64) NOT NULL,
    trade_count INT NOT NULL DEFAULT 0,
    total_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    confirmed_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    failed_count INT NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_report_trade_report (report_id),
    CONSTRAINT fk_report_trade_report FOREIGN KEY (report_id) REFERENCES client_investment_report (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS client_report_curve (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_id BIGINT NOT NULL,
    curve_date DATE NOT NULL,
    asset_value DECIMAL(20, 6) NOT NULL DEFAULT 0,
    cumulative_income DECIMAL(20, 6) NOT NULL DEFAULT 0,
    benchmark_return DECIMAL(10, 6) NOT NULL DEFAULT 0,
    period_income DECIMAL(20, 6) NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_report_curve_date (report_id, curve_date),
    CONSTRAINT fk_report_curve_report FOREIGN KEY (report_id) REFERENCES client_investment_report (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS client_message (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    message_key VARCHAR(128) NOT NULL,
    category VARCHAR(32) NOT NULL,
    title VARCHAR(128) NOT NULL,
    summary VARCHAR(500) DEFAULT NULL,
    content VARCHAR(1000) DEFAULT NULL,
    priority VARCHAR(32) NOT NULL DEFAULT 'LOW',
    action_text VARCHAR(64) DEFAULT NULL,
    action_path VARCHAR(255) DEFAULT NULL,
    related_type VARCHAR(32) DEFAULT NULL,
    related_id BIGINT DEFAULT NULL,
    read_status VARCHAR(16) NOT NULL DEFAULT 'UNREAD',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_client_message_key (message_key),
    KEY idx_client_message_customer (customer_id),
    CONSTRAINT fk_client_message_customer FOREIGN KEY (customer_id) REFERENCES customer (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET @client_customer_id = (SELECT id FROM customer WHERE customer_no = 'CUST20260001' LIMIT 1);
SET @client_account_id = (SELECT id FROM wealth_account WHERE account_no = 'WA20260001' LIMIT 1);
SET @client_report_like = CONVERT(CONCAT('CIR', @client_customer_id, '%') USING utf8mb4) COLLATE utf8mb4_unicode_ci;
SET @client_report_message_like = CONVERT(CONCAT('REPORT-CIR', @client_customer_id, '%') USING utf8mb4) COLLATE utf8mb4_unicode_ci;
SET @p1 = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026001' LIMIT 1);
SET @p2 = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026002' LIMIT 1);
SET @p3 = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026003' LIMIT 1);
SET @p4 = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026004' LIMIT 1);
SET @p5 = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026005' LIMIT 1);
SET @p6 = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026006' LIMIT 1);

DELETE r
FROM client_disclosure_read r
JOIN portfolio_product_disclosure d ON d.id = r.disclosure_id
WHERE d.disclosure_no LIKE 'C1D202606%';

DELETE t
FROM portfolio_product_disclosure_target t
JOIN portfolio_product_disclosure d ON d.id = t.disclosure_id
WHERE d.disclosure_no LIKE 'C1D202606%';

DELETE FROM portfolio_product_disclosure
WHERE disclosure_no LIKE 'C1D202606%';

INSERT INTO portfolio_product_disclosure (
    product_id, disclosure_no, title, disclosure_type, summary, content,
    file_url, publish_time, effective_date, creator_name, status,
    visibility_scope, important_flag, risk_level, is_deleted
)
WITH RECURSIVE seq(n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 49
),
rows_data AS (
    SELECT n,
           CASE
               WHEN MOD(n, 6) = 1 THEN @p1
               WHEN MOD(n, 6) = 2 THEN @p2
               WHEN MOD(n, 6) = 3 THEN @p3
               WHEN MOD(n, 6) = 4 THEN @p4
               WHEN MOD(n, 6) = 5 THEN @p5
               ELSE @p6
           END AS product_id,
           CASE
               WHEN n <= 8 THEN 'ANNOUNCEMENT'
               WHEN n <= 20 THEN 'MONTHLY_REPORT'
               WHEN n <= 26 THEN 'QUARTERLY_REPORT'
               WHEN n <= 34 THEN 'RISK_NOTICE'
               WHEN n <= 40 THEN 'POSITION_REPORT'
               WHEN n <= 48 THEN 'REBALANCE_NOTICE'
               ELSE 'RISK_NOTICE'
           END AS disclosure_type
    FROM seq
)
SELECT r.product_id,
       CONCAT('C1D202606', LPAD(r.n, 3, '0')),
       CONCAT(p.product_name,
              CASE r.disclosure_type
                  WHEN 'ANNOUNCEMENT' THEN '产品公告'
                  WHEN 'MONTHLY_REPORT' THEN '2026年5月月度报告'
                  WHEN 'QUARTERLY_REPORT' THEN '2026年第二季度投资报告'
                  WHEN 'RISK_NOTICE' THEN '风险提示'
                  WHEN 'POSITION_REPORT' THEN '季度持仓报告'
                  ELSE '调仓通知'
              END,
              LPAD(r.n, 2, '0')),
       r.disclosure_type,
       CASE r.disclosure_type
           WHEN 'ANNOUNCEMENT' THEN '披露产品运作、开放申购和服务安排。'
           WHEN 'MONTHLY_REPORT' THEN '披露月度净值、收益、持仓和风险变化。'
           WHEN 'QUARTERLY_REPORT' THEN '披露季度资产配置、收益来源和后续关注事项。'
           WHEN 'RISK_NOTICE' THEN '提示市场波动、组合回撤和流动性风险。'
           WHEN 'POSITION_REPORT' THEN '说明期末持仓结构和资产配置变化。'
           ELSE '说明本次调仓方向、交易安排和风险控制。'
       END,
       CONCAT(
           '尊敬的投资者，', p.product_name, '本次信息披露已发布。', CHAR(10),
           '一、披露概要：本披露围绕组合运作、收益表现、资产配置和风险控制展开，数据来自系统产品披露和账户业务数据。', CHAR(10),
           '二、重点内容：组合继续坚持分散配置原则，结合市场环境对权益、固收和现金类资产进行动态管理。', CHAR(10),
           '三、风险提示：基金组合净值可能随市场波动发生变化，请结合自身风险承受能力和持有期限审慎阅读。'
       ),
       NULL,
       TIMESTAMP('2026-06-12 18:00:00') - INTERVAL r.n HOUR,
       DATE('2026-06-12') - INTERVAL MOD(r.n, 12) DAY,
       '运营披露专员',
       'PUBLISHED',
       CASE
           WHEN r.n IN (7, 13, 29, 44, 49) THEN 'PRODUCT_HOLDERS'
           WHEN r.n = 8 THEN 'TARGET_CUSTOMERS'
           ELSE 'PUBLIC'
       END,
       CASE WHEN r.disclosure_type IN ('RISK_NOTICE', 'REBALANCE_NOTICE') OR MOD(r.n, 10) = 0 THEN 1 ELSE 0 END,
       CASE WHEN r.disclosure_type = 'RISK_NOTICE' THEN 'MEDIUM_HIGH' ELSE p.risk_level END,
       0
FROM rows_data r
JOIN portfolio_product p ON p.id = r.product_id
WHERE r.product_id IS NOT NULL;

INSERT IGNORE INTO portfolio_product_disclosure_target (disclosure_id, customer_id)
SELECT id, @client_customer_id
FROM portfolio_product_disclosure
WHERE disclosure_no = 'C1D202606008'
  AND @client_customer_id IS NOT NULL;

DELETE FROM wealth_account_asset
WHERE account_id = @client_account_id
  AND asset_date BETWEEN '2025-05-01' AND '2026-06-11';

INSERT INTO wealth_account_asset (
    account_id, asset_date, total_asset, available_amount, frozen_amount,
    market_value, accumulated_income, daily_income
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 406
)
SELECT @client_account_id,
       DATE_SUB('2026-06-11', INTERVAL (406 - seq.n) DAY),
       118000.000000 + seq.n * 91.000000 + MOD(seq.n, 9) * 73.000000 - MOD(seq.n, 5) * 28.000000,
       18000.000000 + MOD(seq.n, 7) * 260.000000,
       0.000000,
       100000.000000 + seq.n * 76.000000 + MOD(seq.n, 6) * 55.000000,
       980.000000 + seq.n * 54.000000 + MOD(seq.n, 8) * 31.000000,
       42.000000 + MOD(seq.n, 11) * 9.600000 - MOD(seq.n, 4) * 3.200000
FROM seq
WHERE @client_account_id IS NOT NULL
ON DUPLICATE KEY UPDATE
    total_asset = VALUES(total_asset),
    available_amount = VALUES(available_amount),
    frozen_amount = VALUES(frozen_amount),
    market_value = VALUES(market_value),
    accumulated_income = VALUES(accumulated_income),
    daily_income = VALUES(daily_income),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM income_detail
WHERE account_id = @client_account_id
  AND income_date BETWEEN '2025-05-01' AND '2026-06-11';

INSERT INTO income_detail (
    account_id, product_id, fund_id, income_date, income_type, income_amount, accumulated_income
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 406
)
SELECT @client_account_id,
       CASE WHEN MOD(seq.n, 5) = 0 THEN @p1 ELSE @p2 END,
       NULL,
       DATE_SUB('2026-06-11', INTERVAL (406 - seq.n) DAY),
       CASE WHEN MOD(seq.n, 30) = 0 THEN 'DIVIDEND' ELSE 'DAILY' END,
       42.000000 + MOD(seq.n, 11) * 9.600000 - MOD(seq.n, 4) * 3.200000,
       980.000000 + seq.n * 54.000000 + MOD(seq.n, 8) * 31.000000
FROM seq
WHERE @client_account_id IS NOT NULL;

DELETE FROM fee_detail
WHERE account_id = @client_account_id
  AND fee_date BETWEEN '2025-06-01' AND '2026-06-11';

INSERT INTO fee_detail (
    account_id, product_id, fee_type, fee_amount, fee_date, fee_rate, remark
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 11
),
fee_rows AS (
    SELECT 'SERVICE_FEE' AS fee_type, 18.500000 AS base_amount, 0.000300 AS fee_rate UNION ALL
    SELECT 'TRADE_FEE', 9.800000, 0.000200 UNION ALL
    SELECT 'MANAGEMENT_FEE', 11.600000, 0.000180 UNION ALL
    SELECT 'BUY_FEE', 7.200000, 0.000120 UNION ALL
    SELECT 'REDEEM_FEE', 5.800000, 0.000100 UNION ALL
    SELECT 'PERFORMANCE_FEE', 6.600000, 0.000100
)
SELECT @client_account_id,
       @p2,
       f.fee_type,
       f.base_amount + seq.n * 0.850000 + MOD(seq.n, 3) * 0.620000,
       DATE_ADD(DATE_SUB('2026-05-01', INTERVAL (11 - seq.n) MONTH), INTERVAL 14 DAY),
       f.fee_rate,
       '投资报告费用汇总'
FROM seq
JOIN fee_rows f
WHERE @client_account_id IS NOT NULL;

DELETE FROM transaction_flow
WHERE flow_no LIKE 'C1CF2026%';

INSERT INTO transaction_flow (
    account_id, customer_id, product_id, flow_no, flow_type, amount,
    before_amount, after_amount, status, flow_time, remark
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 47
)
SELECT @client_account_id,
       @client_customer_id,
       CASE WHEN MOD(seq.n, 4) = 0 THEN @p1 ELSE @p2 END,
       CONCAT('C1CF2026', LPAD(seq.n + 1, 4, '0')),
       CASE MOD(seq.n, 4)
           WHEN 0 THEN 'BUY_APPLY'
           WHEN 1 THEN 'BUY_CONFIRM'
           WHEN 2 THEN 'REDEEM_CONFIRM'
           ELSE 'FEE'
       END,
       CASE MOD(seq.n, 4)
           WHEN 0 THEN -6000.000000 - seq.n * 80.000000
           WHEN 1 THEN -5800.000000 - seq.n * 60.000000
           WHEN 2 THEN 2600.000000 + seq.n * 45.000000
           ELSE -18.000000 - MOD(seq.n, 7)
       END,
       90000.000000 + seq.n * 350.000000,
       90000.000000 + seq.n * 350.000000 + CASE MOD(seq.n, 4) WHEN 2 THEN 2600.000000 ELSE -1800.000000 END,
       'SUCCESS',
       TIMESTAMP(DATE_ADD(DATE_SUB('2026-05-01', INTERVAL FLOOR((47 - seq.n) / 4) MONTH), INTERVAL MOD(seq.n, 24) DAY), '10:00:00'),
       '投资报告现金流记录'
FROM seq
WHERE @client_account_id IS NOT NULL
ON DUPLICATE KEY UPDATE
    amount = VALUES(amount),
    flow_time = VALUES(flow_time),
    remark = VALUES(remark),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM trade_order
WHERE order_no LIKE 'C1TO2026%';

INSERT INTO trade_order (
    order_no, task_id, product_id, wealth_account_id, order_type, source_type,
    status, reject_reason, submitted_at
)
WITH RECURSIVE seq(n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 24
)
SELECT CONCAT('C1TO2026', LPAD(seq.n, 4, '0')),
       NULL,
       CASE WHEN MOD(seq.n, 3) = 0 THEN @p1 ELSE @p2 END,
       @client_account_id,
       CASE MOD(seq.n, 4)
           WHEN 0 THEN 'REBALANCE'
           WHEN 1 THEN 'BUY'
           WHEN 2 THEN 'REDEEM'
           ELSE 'ERROR_RETRY'
       END,
       'CLIENT_REPORT',
       CASE WHEN MOD(seq.n, 11) = 0 THEN 'FAILED' ELSE 'CONFIRMED' END,
       CASE WHEN MOD(seq.n, 11) = 0 THEN '基金公司确认失败，已进入差错补单流程。' ELSE NULL END,
       TIMESTAMP(DATE_ADD(DATE_SUB('2026-05-01', INTERVAL FLOOR((24 - seq.n) / 2) MONTH), INTERVAL MOD(seq.n, 22) DAY), '10:30:00')
FROM seq
WHERE @client_account_id IS NOT NULL
ON DUPLICATE KEY UPDATE
    status = VALUES(status),
    submitted_at = VALUES(submitted_at),
    updated_at = CURRENT_TIMESTAMP;

DELETE crv
FROM client_report_curve crv
JOIN client_investment_report r ON r.id = crv.report_id
WHERE r.report_no LIKE @client_report_like;

DELETE cts
FROM client_report_trade_summary cts
JOIN client_investment_report r ON r.id = cts.report_id
WHERE r.report_no LIKE @client_report_like;

DELETE cfs
FROM client_report_fee_summary cfs
JOIN client_investment_report r ON r.id = cfs.report_id
WHERE r.report_no LIKE @client_report_like;

DELETE crm
FROM client_report_risk_metric crm
JOIN client_investment_report r ON r.id = crm.report_id
WHERE r.report_no LIKE @client_report_like;

DELETE caa
FROM client_report_asset_allocation caa
JOIN client_investment_report r ON r.id = caa.report_id
WHERE r.report_no LIKE @client_report_like;

DELETE crp
FROM client_report_position crp
JOIN client_investment_report r ON r.id = crp.report_id
WHERE r.report_no LIKE @client_report_like;

DELETE cas
FROM client_report_asset_summary cas
JOIN client_investment_report r ON r.id = cas.report_id
WHERE r.report_no LIKE @client_report_like;

DELETE FROM client_message
WHERE message_key LIKE @client_report_message_like
   OR message_key LIKE 'DISC-C1D202606%';

DELETE FROM client_investment_report
WHERE report_no LIKE @client_report_like;

INSERT INTO client_investment_report (
    report_no, customer_id, account_id, report_type, report_period,
    period_start, period_end, report_title, status, publish_time,
    generated_at, data_version, summary, risk_notice
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 11
)
SELECT CONCAT('CIR', @client_customer_id, 'M', DATE_FORMAT(DATE_SUB('2026-05-01', INTERVAL (11 - seq.n) MONTH), '%Y%m')),
       @client_customer_id,
       @client_account_id,
       'MONTHLY',
       DATE_FORMAT(DATE_SUB('2026-05-01', INTERVAL (11 - seq.n) MONTH), '%Y%m'),
       DATE_SUB('2026-05-01', INTERVAL (11 - seq.n) MONTH),
       LAST_DAY(DATE_SUB('2026-05-01', INTERVAL (11 - seq.n) MONTH)),
       CONCAT(YEAR(DATE_SUB('2026-05-01', INTERVAL (11 - seq.n) MONTH)), '年', MONTH(DATE_SUB('2026-05-01', INTERVAL (11 - seq.n) MONTH)), '月投资月报'),
       'PUBLISHED',
       TIMESTAMP(LAST_DAY(DATE_SUB('2026-05-01', INTERVAL (11 - seq.n) MONTH)), '18:00:00') + INTERVAL 2 DAY,
       TIMESTAMP(LAST_DAY(DATE_SUB('2026-05-01', INTERVAL (11 - seq.n) MONTH)), '17:30:00') + INTERVAL 2 DAY,
       1,
       '本报告根据账户资产、持仓、收益、交易和费用数据生成，展示本期投资服务情况。',
       '本报告基于账户历史数据生成，仅用于展示投资服务情况，不代表未来收益。'
FROM seq
WHERE @client_customer_id IS NOT NULL AND @client_account_id IS NOT NULL;

INSERT INTO client_investment_report (
    report_no, customer_id, account_id, report_type, report_period,
    period_start, period_end, report_title, status, publish_time,
    generated_at, data_version, summary, risk_notice
)
SELECT CONCAT('CIR', @client_customer_id, 'Q', q.report_period),
       @client_customer_id,
       @client_account_id,
       'QUARTERLY',
       q.report_period,
       q.period_start,
       q.period_end,
       q.report_title,
       'PUBLISHED',
       TIMESTAMP(q.period_end, '18:30:00') + INTERVAL 3 DAY,
       TIMESTAMP(q.period_end, '18:00:00') + INTERVAL 3 DAY,
       1,
       '本季度报告汇总账户资产配置、收益来源、交易执行、费用和风险指标。',
       '本报告基于账户历史数据生成，仅用于展示投资服务情况，不代表未来收益。'
FROM (
    SELECT '2025Q2' report_period, DATE('2025-04-01') period_start, DATE('2025-06-30') period_end, '2025年第二季度投资报告' report_title UNION ALL
    SELECT '2025Q3', DATE('2025-07-01'), DATE('2025-09-30'), '2025年第三季度投资报告' UNION ALL
    SELECT '2025Q4', DATE('2025-10-01'), DATE('2025-12-31'), '2025年第四季度投资报告' UNION ALL
    SELECT '2026Q1', DATE('2026-01-01'), DATE('2026-03-31'), '2026年第一季度投资报告'
) q
WHERE @client_customer_id IS NOT NULL AND @client_account_id IS NOT NULL;

INSERT INTO client_report_asset_summary (
    report_id, opening_asset, closing_asset, available_amount, invested_amount,
    period_income, cumulative_income, period_return, cumulative_return,
    benchmark_return, net_cash_flow
)
SELECT r.id,
       COALESCE((SELECT a.total_asset FROM wealth_account_asset a WHERE a.account_id = r.account_id AND a.asset_date <= r.period_start ORDER BY a.asset_date DESC LIMIT 1), 0),
       COALESCE((SELECT a.total_asset FROM wealth_account_asset a WHERE a.account_id = r.account_id AND a.asset_date <= r.period_end ORDER BY a.asset_date DESC LIMIT 1), 0),
       COALESCE((SELECT a.available_amount FROM wealth_account_asset a WHERE a.account_id = r.account_id AND a.asset_date <= r.period_end ORDER BY a.asset_date DESC LIMIT 1), 0),
       COALESCE((SELECT a.market_value FROM wealth_account_asset a WHERE a.account_id = r.account_id AND a.asset_date <= r.period_end ORDER BY a.asset_date DESC LIMIT 1), 0),
       COALESCE((SELECT SUM(i.income_amount) FROM income_detail i WHERE i.account_id = r.account_id AND i.income_date BETWEEN r.period_start AND r.period_end), 0),
       COALESCE((SELECT a.accumulated_income FROM wealth_account_asset a WHERE a.account_id = r.account_id AND a.asset_date <= r.period_end ORDER BY a.asset_date DESC LIMIT 1), 0),
       CASE
           WHEN COALESCE((SELECT a.total_asset FROM wealth_account_asset a WHERE a.account_id = r.account_id AND a.asset_date <= r.period_start ORDER BY a.asset_date DESC LIMIT 1), 0) = 0 THEN 0
           ELSE ROUND(COALESCE((SELECT SUM(i.income_amount) FROM income_detail i WHERE i.account_id = r.account_id AND i.income_date BETWEEN r.period_start AND r.period_end), 0)
                / COALESCE((SELECT a.total_asset FROM wealth_account_asset a WHERE a.account_id = r.account_id AND a.asset_date <= r.period_start ORDER BY a.asset_date DESC LIMIT 1), 1) * 100, 6)
       END,
       CASE
           WHEN COALESCE((SELECT a.total_asset FROM wealth_account_asset a WHERE a.account_id = r.account_id AND a.asset_date <= r.period_start ORDER BY a.asset_date DESC LIMIT 1), 0) = 0 THEN 0
           ELSE ROUND(COALESCE((SELECT a.accumulated_income FROM wealth_account_asset a WHERE a.account_id = r.account_id AND a.asset_date <= r.period_end ORDER BY a.asset_date DESC LIMIT 1), 0)
                / COALESCE((SELECT a.total_asset FROM wealth_account_asset a WHERE a.account_id = r.account_id AND a.asset_date <= r.period_start ORDER BY a.asset_date DESC LIMIT 1), 1) * 100, 6)
       END,
       CASE WHEN r.report_type = 'QUARTERLY' THEN 1.920000 ELSE 0.680000 END,
       COALESCE((SELECT SUM(tf.amount) FROM transaction_flow tf WHERE tf.account_id = r.account_id AND tf.flow_time >= r.period_start AND tf.flow_time < DATE_ADD(r.period_end, INTERVAL 1 DAY)), 0)
FROM client_investment_report r
WHERE r.report_no LIKE @client_report_like;

INSERT INTO client_report_position (
    report_id, product_id, product_name_snapshot, opening_market_value, closing_market_value,
    holding_ratio, period_income, income_contribution, buy_amount, redeem_amount
)
SELECT r.id,
       pr.product_id,
       p.product_name,
       ROUND(s.opening_asset * pr.ratio / 100 * 0.96, 6),
       ROUND(s.closing_asset * pr.ratio / 100, 6),
       pr.ratio,
       ROUND(s.period_income * pr.ratio / 100, 6),
       CASE WHEN s.period_income = 0 THEN 0 ELSE pr.ratio END,
       COALESCE((SELECT SUM(ABS(tf.amount)) FROM transaction_flow tf WHERE tf.account_id = r.account_id AND tf.product_id = pr.product_id AND tf.flow_type LIKE 'BUY%' AND tf.flow_time >= r.period_start AND tf.flow_time < DATE_ADD(r.period_end, INTERVAL 1 DAY)), pr.ratio * 80),
       COALESCE((SELECT SUM(ABS(tf.amount)) FROM transaction_flow tf WHERE tf.account_id = r.account_id AND tf.product_id = pr.product_id AND tf.flow_type LIKE 'REDEEM%' AND tf.flow_time >= r.period_start AND tf.flow_time < DATE_ADD(r.period_end, INTERVAL 1 DAY)), pr.ratio * 35)
FROM client_investment_report r
JOIN client_report_asset_summary s ON s.report_id = r.id
JOIN (
    SELECT @p2 AS product_id, 52.000000 AS ratio UNION ALL
    SELECT @p1, 31.000000 UNION ALL
    SELECT @p3, 17.000000
) pr
JOIN portfolio_product p ON p.id = pr.product_id
WHERE r.report_no LIKE @client_report_like
  AND pr.product_id IS NOT NULL;

INSERT INTO client_report_asset_allocation (
    report_id, allocation_date, snapshot_type, asset_type, asset_ratio, asset_value
)
SELECT r.id,
       CASE WHEN alloc.snapshot_type = 'OPENING' THEN r.period_start ELSE r.period_end END,
       alloc.snapshot_type,
       alloc.asset_type,
       alloc.asset_ratio,
       ROUND(CASE WHEN alloc.snapshot_type = 'OPENING' THEN s.opening_asset ELSE s.closing_asset END * alloc.asset_ratio / 100, 6)
FROM client_investment_report r
JOIN client_report_asset_summary s ON s.report_id = r.id
JOIN (
    SELECT 'OPENING' snapshot_type, 'EQUITY' asset_type, 42.000000 asset_ratio UNION ALL
    SELECT 'OPENING', 'BOND', 38.000000 UNION ALL
    SELECT 'OPENING', 'MONEY', 12.000000 UNION ALL
    SELECT 'OPENING', 'OVERSEAS', 8.000000 UNION ALL
    SELECT 'CLOSING', 'EQUITY', 45.000000 UNION ALL
    SELECT 'CLOSING', 'BOND', 35.000000 UNION ALL
    SELECT 'CLOSING', 'MONEY', 11.000000 UNION ALL
    SELECT 'CLOSING', 'OVERSEAS', 9.000000
) alloc
WHERE r.report_no LIKE @client_report_like;

INSERT INTO client_report_risk_metric (
    report_id, annual_volatility, max_drawdown, sharpe_ratio, concentration,
    risk_level, risk_change
)
SELECT r.id,
       7.800000 + MOD(r.id, 5) * 0.360000,
       3.200000 + MOD(r.id, 4) * 0.420000,
       1.050000 + MOD(r.id, 6) * 0.080000,
       29.500000 + MOD(r.id, 7) * 0.610000,
       'MEDIUM',
       '风险保持稳定，组合集中度和回撤处于可控区间。'
FROM client_investment_report r
WHERE r.report_no LIKE @client_report_like;

INSERT INTO client_report_fee_summary (report_id, fee_type, fee_amount)
SELECT r.id,
       fee.fee_type,
       COALESCE((SELECT SUM(fd.fee_amount) FROM fee_detail fd WHERE fd.account_id = r.account_id AND fd.fee_type = fee.source_fee_type AND fd.fee_date BETWEEN r.period_start AND r.period_end), fee.base_amount + MOD(r.id, 5))
FROM client_investment_report r
JOIN (
    SELECT 'SERVICE_FEE' fee_type, 'SERVICE_FEE' source_fee_type, 18.000000 base_amount UNION ALL
    SELECT 'BUY_FEE', 'BUY_FEE', 8.000000 UNION ALL
    SELECT 'REDEEM_FEE', 'REDEEM_FEE', 6.000000 UNION ALL
    SELECT 'MANAGEMENT_FEE', 'MANAGEMENT_FEE', 12.000000 UNION ALL
    SELECT 'TRADE_FEE', 'TRADE_FEE', 10.000000 UNION ALL
    SELECT 'PERFORMANCE_FEE', 'PERFORMANCE_FEE', 7.000000
) fee
WHERE r.report_no LIKE @client_report_like;

INSERT INTO client_report_trade_summary (
    report_id, trade_type, trade_count, total_amount, confirmed_amount, failed_count
)
SELECT r.id,
       tr.trade_type,
       GREATEST(1, COALESCE((SELECT COUNT(1) FROM trade_order o WHERE o.wealth_account_id = r.account_id AND o.order_type = tr.trade_type AND o.submitted_at >= r.period_start AND o.submitted_at < DATE_ADD(r.period_end, INTERVAL 1 DAY)), 0)),
       tr.base_amount + MOD(r.id, 9) * 350.000000,
       tr.base_amount * 0.940000 + MOD(r.id, 7) * 280.000000,
       COALESCE((SELECT COUNT(1) FROM trade_order o WHERE o.wealth_account_id = r.account_id AND o.status = 'FAILED' AND o.submitted_at >= r.period_start AND o.submitted_at < DATE_ADD(r.period_end, INTERVAL 1 DAY)), 0)
FROM client_investment_report r
JOIN (
    SELECT 'BUY' trade_type, 18000.000000 base_amount UNION ALL
    SELECT 'REDEEM', 6200.000000 UNION ALL
    SELECT 'REBALANCE', 9600.000000 UNION ALL
    SELECT 'ERROR_RETRY', 2500.000000
) tr
WHERE r.report_no LIKE @client_report_like;

INSERT INTO client_report_curve (
    report_id, curve_date, asset_value, cumulative_income, benchmark_return, period_income
)
SELECT r.id,
       DATE_ADD(r.period_start, INTERVAL FLOOR(GREATEST(1, DATEDIFF(r.period_end, r.period_start)) * point.point_no / 7) DAY),
       ROUND(s.opening_asset + (s.closing_asset - s.opening_asset) * point.point_no / 7 + MOD(point.point_no, 3) * 88.000000, 6),
       ROUND(s.cumulative_income - s.period_income + s.period_income * point.point_no / 7 + MOD(point.point_no, 2) * 21.000000, 6),
       ROUND(s.benchmark_return * point.point_no / 7, 6),
       ROUND(s.period_income / 8 + MOD(point.point_no, 3) * 12.000000, 6)
FROM client_investment_report r
JOIN client_report_asset_summary s ON s.report_id = r.id
JOIN (
    SELECT 0 point_no UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3
    UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7
) point
WHERE r.report_no LIKE @client_report_like;

INSERT INTO client_message (
    customer_id, message_key, category, title, summary, content, priority,
    action_text, action_path, related_type, related_id, read_status, create_time
)
SELECT r.customer_id,
       CONCAT('REPORT-', r.report_no),
       'REPORT',
       CONCAT(r.report_title, '已生成'),
       '可查看本期收益、持仓变化和费用情况。',
       CONCAT('您的', r.report_title, '已生成，可查看本期收益、持仓变化和费用情况。'),
       'MEDIUM',
       '查看报告',
       CONCAT('/client/reports/', r.id),
       'REPORT',
       r.id,
       'UNREAD',
       COALESCE(r.publish_time, r.generated_at, CURRENT_TIMESTAMP)
FROM client_investment_report r
WHERE r.report_no LIKE @client_report_like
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
       CONCAT('DISC-', d.disclosure_no),
       CASE
           WHEN d.disclosure_type = 'RISK_NOTICE' THEN 'RISK'
           WHEN d.disclosure_type = 'REBALANCE_NOTICE' THEN 'REBALANCE'
           ELSE 'SYSTEM'
       END,
       CASE
           WHEN d.disclosure_type = 'RISK_NOTICE' THEN '持仓产品风险提示'
           WHEN d.disclosure_type = 'REBALANCE_NOTICE' THEN '持仓产品调仓通知'
           ELSE '产品信息披露'
       END,
       CONCAT(p.product_name, '发布了新的', CASE d.disclosure_type WHEN 'RISK_NOTICE' THEN '风险提示' WHEN 'REBALANCE_NOTICE' THEN '调仓通知' ELSE '信息披露' END, '。'),
       CONCAT('您持有或关注的“', p.product_name, '”发布了最新', CASE d.disclosure_type WHEN 'RISK_NOTICE' THEN '风险提示' WHEN 'REBALANCE_NOTICE' THEN '调仓通知' ELSE '信息披露' END, '，请及时查看。'),
       CASE WHEN d.important_flag = 1 THEN 'HIGH' ELSE 'MEDIUM' END,
       '查看披露',
       CONCAT('/client/disclosures/', d.id),
       'DISCLOSURE',
       d.id,
       'UNREAD',
       d.publish_time
FROM portfolio_product_disclosure d
JOIN portfolio_product p ON p.id = d.product_id
WHERE d.disclosure_no LIKE 'C1D202606%'
  AND d.disclosure_type IN ('RISK_NOTICE', 'REBALANCE_NOTICE')
  AND d.status = 'PUBLISHED'
  AND @client_customer_id IS NOT NULL
LIMIT 16
ON DUPLICATE KEY UPDATE
    title = VALUES(title),
    summary = VALUES(summary),
    content = VALUES(content),
    action_path = VALUES(action_path),
    related_id = VALUES(related_id),
    update_time = CURRENT_TIMESTAMP;
