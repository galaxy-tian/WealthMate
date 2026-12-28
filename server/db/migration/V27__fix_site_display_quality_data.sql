SET NAMES utf8mb4;

UPDATE sys_user
SET display_name = '张明远',
    phone = '13800006826',
    email = 'zhangmingyuan@example.com',
    status = 1
WHERE username = 'client_demo';

UPDATE portfolio_product
SET status = 'SUSPENDED',
    updated_at = CURRENT_TIMESTAMP
WHERE product_name REGEXP '(E2E|TEST|Playwright|portfolio product|smoke test|random|Noperm|ErrorRetry)'
   OR product_code REGEXP '^(E2E|TEST|DEMO)_';

UPDATE fund
SET status = 0,
    updated_at = CURRENT_TIMESTAMP
WHERE fund_name REGEXP '(E2E|TEST|Playwright|portfolio product|smoke test|random|Noperm|ErrorRetry)'
   OR fund_code REGEXP '^(E2E|TEST|DEMO)_';

UPDATE customer
SET status = 'INACTIVE',
    updated_at = CURRENT_TIMESTAMP
WHERE customer_no REGEXP '^(E2E|TEST|DEMO)_'
   OR customer_name REGEXP '(E2E|TEST|Playwright|portfolio product|smoke test|random|Noperm|ErrorRetry)'
   OR LOWER(email) LIKE '%example.test%';

UPDATE agreement_template
SET template_name = REPLACE(REPLACE(REPLACE(template_name, 'DEMO ', ''), 'E2E ', ''), 'TEST ', ''),
    template_content = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(template_content, 'DEMO：', ''), 'DEMO:', ''), 'E2E', ''), 'TEST', ''), 'Playwright', ''),
    updated_at = CURRENT_TIMESTAMP
WHERE template_name REGEXP '(DEMO|E2E|TEST|Playwright)'
   OR template_content REGEXP '(DEMO|E2E|TEST|Playwright)';

UPDATE portfolio_product_disclosure
SET title = REPLACE(REPLACE(REPLACE(REPLACE(title, 'DEMO_', ''), 'E2E_', ''), 'TEST_', ''), 'portfolio product', '组合产品'),
    content = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(content, 'DEMO：', ''), 'DEMO:', ''), 'E2E', ''), 'TEST', ''), 'Playwright', ''), 'portfolio product', '组合产品'),
    updated_at = CURRENT_TIMESTAMP
WHERE title REGEXP '(DEMO|E2E|TEST|Playwright|portfolio product|smoke test)'
   OR content REGEXP '(DEMO|E2E|TEST|Playwright|portfolio product|smoke test)';

UPDATE product_approval
SET opinion = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(opinion, 'DEMO：', ''), 'DEMO:', ''), 'E2E', ''), 'TEST', ''), 'Playwright', '')
WHERE opinion REGEXP '(DEMO|E2E|TEST|Playwright)';

DELETE FROM fund_nav
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-5][0-9]$')
  AND nav_date BETWEEN '2025-12-13' AND '2026-06-10';

INSERT INTO fund_nav (fund_id, nav_date, nav, accumulated_nav, daily_growth_rate)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 179
)
SELECT f.id,
       DATE_SUB('2026-06-10', INTERVAL (179 - seq.n) DAY),
       ROUND(f.latest_nav * (0.904000 + seq.n * 0.000540 + f.risk_level * 0.001200 + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 11) * 0.000180), 6),
       ROUND(f.latest_nav * (0.908000 + seq.n * 0.000590 + f.risk_level * 0.001250 + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 7) * 0.000220), 6),
       ROUND(0.0350 + MOD(seq.n + CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 9) * 0.0100 - CASE WHEN MOD(seq.n, 29) = 0 THEN 0.0900 ELSE 0 END, 4)
FROM fund f
JOIN seq
WHERE f.fund_code REGEXP '^F0000[0-5][0-9]$'
ON DUPLICATE KEY UPDATE
    nav = VALUES(nav),
    accumulated_nav = VALUES(accumulated_nav),
    daily_growth_rate = VALUES(daily_growth_rate),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM fund_return
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-5][0-9]$')
  AND return_date = '2026-06-10';

INSERT INTO fund_return (
    fund_id, return_date, return_1w, return_1m, return_3m, return_6m, return_1y, return_3y, return_since_inception
)
SELECT f.id,
       '2026-06-10',
       ROUND(0.0020 + 0.0012 * f.risk_level, 6),
       ROUND(0.0075 + 0.0040 * f.risk_level, 6),
       ROUND(0.0180 + 0.0090 * f.risk_level, 6),
       ROUND(0.0350 + 0.0120 * f.risk_level, 6),
       ROUND(0.0600 + 0.0200 * f.risk_level, 6),
       ROUND(0.1300 + 0.0320 * f.risk_level, 6),
       ROUND(0.1000 + 0.0350 * f.risk_level, 6)
FROM fund f
WHERE f.fund_code REGEXP '^F0000[0-5][0-9]$'
ON DUPLICATE KEY UPDATE
    return_1w = VALUES(return_1w),
    return_1m = VALUES(return_1m),
    return_3m = VALUES(return_3m),
    return_6m = VALUES(return_6m),
    return_1y = VALUES(return_1y),
    return_3y = VALUES(return_3y),
    return_since_inception = VALUES(return_since_inception),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM fund_risk_metric
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-5][0-9]$')
  AND metric_date = '2026-06-10';

INSERT INTO fund_risk_metric (
    fund_id, metric_date, volatility, max_drawdown, sharpe_ratio, standard_deviation, downside_deviation, beta
)
SELECT f.id,
       '2026-06-10',
       ROUND(0.0260 + 0.0210 * f.risk_level, 6),
       ROUND(0.0120 + 0.0150 * f.risk_level, 6),
       ROUND(1.7200 - 0.1050 * f.risk_level, 6),
       ROUND(0.0180 + 0.0170 * f.risk_level, 6),
       ROUND(0.0100 + 0.0100 * f.risk_level, 6),
       ROUND(0.2800 + 0.1300 * f.risk_level, 6)
FROM fund f
WHERE f.fund_code REGEXP '^F0000[0-5][0-9]$'
ON DUPLICATE KEY UPDATE
    volatility = VALUES(volatility),
    max_drawdown = VALUES(max_drawdown),
    sharpe_ratio = VALUES(sharpe_ratio),
    standard_deviation = VALUES(standard_deviation),
    downside_deviation = VALUES(downside_deviation),
    beta = VALUES(beta),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM fund_holding
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-5][0-9]$')
  AND report_date = '2026-06-10';

INSERT INTO fund_holding (fund_id, report_date, holding_name, holding_code, holding_type, market_value, ratio)
SELECT f.id, '2026-06-10', h.holding_name, h.holding_code, h.holding_type, h.market_value, h.ratio
FROM fund f
JOIN (
    SELECT '贵州茅台' holding_name, '600519' holding_code, 'STOCK' holding_type, 18000000.000000 market_value, 0.080000 ratio UNION ALL
    SELECT '宁德时代', '300750', 'STOCK', 15500000.000000, 0.067000 UNION ALL
    SELECT '招商银行', '600036', 'STOCK', 13600000.000000, 0.056000 UNION ALL
    SELECT '中国平安', '601318', 'STOCK', 11800000.000000, 0.049000 UNION ALL
    SELECT '国债活跃券', 'CGB2026', 'BOND', 22000000.000000, 0.120000 UNION ALL
    SELECT '政策性金融债', 'PFB2026', 'BOND', 16500000.000000, 0.092000
) h
WHERE f.fund_code REGEXP '^F0000[0-5][0-9]$';

DELETE FROM fund_industry_allocation
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-5][0-9]$')
  AND report_date = '2026-06-10';

INSERT INTO fund_industry_allocation (fund_id, report_date, industry_name, ratio)
SELECT f.id, '2026-06-10', a.industry_name, a.ratio
FROM fund f
JOIN (
    SELECT '金融' industry_name, 0.180000 ratio UNION ALL
    SELECT '消费', 0.160000 UNION ALL
    SELECT '信息技术', 0.140000 UNION ALL
    SELECT '医药健康', 0.100000 UNION ALL
    SELECT '固定收益', 0.300000 UNION ALL
    SELECT '现金及其他', 0.120000
) a
WHERE f.fund_code REGEXP '^F0000[0-5][0-9]$'
ON DUPLICATE KEY UPDATE
    ratio = VALUES(ratio),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM product_performance
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code LIKE 'RA2026%')
  AND performance_date BETWEEN '2025-12-13' AND '2026-06-10';

INSERT INTO product_performance (product_id, performance_date, nav, daily_return, cumulative_return)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 179
)
SELECT p.id,
       DATE_SUB('2026-06-10', INTERVAL (179 - seq.n) DAY),
       ROUND(1.000000 + seq.n * 0.000620
           + MOD(CAST(SUBSTRING(p.product_code, 3) AS UNSIGNED), 7) * 0.000500
           - CASE WHEN MOD(seq.n, 31) = 0 THEN 0.006000 ELSE 0 END
           - CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') AND MOD(seq.n, 23) = 0 THEN 0.010000 ELSE 0 END, 6),
       ROUND(0.000620
           - CASE WHEN MOD(seq.n, 31) = 0 THEN 0.003200 ELSE 0 END
           - CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') AND MOD(seq.n, 23) = 0 THEN 0.004800 ELSE 0 END, 6),
       ROUND(seq.n * 0.000620
           + MOD(CAST(SUBSTRING(p.product_code, 3) AS UNSIGNED), 7) * 0.000500
           - FLOOR(seq.n / 31) * 0.006000
           - CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN FLOOR(seq.n / 23) * 0.010000 ELSE 0 END, 6)
FROM portfolio_product p
JOIN seq
WHERE p.product_code LIKE 'RA2026%'
ON DUPLICATE KEY UPDATE
    nav = VALUES(nav),
    daily_return = VALUES(daily_return),
    cumulative_return = VALUES(cumulative_return);

DELETE FROM portfolio_product_disclosure
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code LIKE 'RA2026%');

INSERT INTO portfolio_product_disclosure (product_id, title, disclosure_type, content, file_url, publish_time, status)
SELECT p.id,
       CONCAT(p.product_name, '月度运作报告'),
       'MONTHLY_REPORT',
       CONCAT(p.product_name, '本月组合保持既定风险预算，成分基金权重处于目标区间，整体运行平稳。'),
       NULL,
       '2026-06-10 10:00:00',
       'PUBLISHED'
FROM portfolio_product p
WHERE p.product_code LIKE 'RA2026%';

INSERT INTO portfolio_product_disclosure (product_id, title, disclosure_type, content, file_url, publish_time, status)
SELECT p.id,
       CONCAT(p.product_name, '组合调仓说明'),
       'ANNOUNCEMENT',
       CONCAT(p.product_name, '根据市场波动和风险预算完成权重复核，当前配置继续符合产品策略。'),
       NULL,
       '2026-06-10 15:00:00',
       'PUBLISHED'
FROM portfolio_product p
WHERE p.product_code LIKE 'RA2026%';

SET @client_customer_id = (SELECT id FROM customer WHERE customer_no = 'CUST20260001' LIMIT 1);
SET @client_product_id = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026002' LIMIT 1);
SET @client_product_low_id = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026001' LIMIT 1);
SET @client_account_id = (SELECT id FROM wealth_account WHERE account_no = 'WA20260001' LIMIT 1);

DELETE FROM wealth_account_asset WHERE account_id = @client_account_id;

INSERT INTO wealth_account_asset (
    account_id, asset_date, total_asset, available_amount, frozen_amount,
    market_value, accumulated_income, daily_income
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 89
)
SELECT @client_account_id,
       DATE_SUB('2026-06-10', INTERVAL (89 - seq.n) DAY),
       138500.000000 + seq.n * 165.000000 + MOD(seq.n, 5) * 88.000000,
       56690.800000,
       0.000000,
       118500.000000 + seq.n * 165.000000 + MOD(seq.n, 5) * 88.000000,
       1600.000000 + seq.n * 105.000000 + MOD(seq.n, 4) * 32.000000,
       38.500000 + MOD(seq.n, 6) * 11.800000
FROM seq;

DELETE FROM income_detail WHERE account_id = @client_account_id;

INSERT INTO income_detail (
    account_id, product_id, fund_id, income_date, income_type, income_amount, accumulated_income
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 89
)
SELECT @client_account_id,
       CASE WHEN MOD(seq.n, 4) = 0 THEN @client_product_low_id ELSE @client_product_id END,
       CASE
           WHEN MOD(seq.n, 4) = 0 THEN (SELECT id FROM fund WHERE fund_code = 'F000004' LIMIT 1)
           WHEN MOD(seq.n, 4) = 1 THEN (SELECT id FROM fund WHERE fund_code = 'F000001' LIMIT 1)
           WHEN MOD(seq.n, 4) = 2 THEN (SELECT id FROM fund WHERE fund_code = 'F000003' LIMIT 1)
           ELSE (SELECT id FROM fund WHERE fund_code = 'F000010' LIMIT 1)
       END,
       DATE_SUB('2026-06-10', INTERVAL (89 - seq.n) DAY),
       CASE
           WHEN MOD(seq.n, 20) = 0 THEN 'DIVIDEND'
           WHEN MOD(seq.n, 15) = 0 THEN 'INTEREST'
           ELSE 'DAILY'
       END,
       38.500000 + MOD(seq.n, 6) * 11.800000,
       1600.000000 + seq.n * 105.000000 + MOD(seq.n, 4) * 32.000000
FROM seq;
