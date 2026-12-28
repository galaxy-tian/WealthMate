INSERT INTO sys_role (role_code, role_name, status, remark)
VALUES ('CLIENT', '客户端普通用户', 1, 'DEMO client role for acceptance review')
ON DUPLICATE KEY UPDATE
    role_name = VALUES(role_name),
    status = VALUES(status),
    remark = VALUES(remark);

INSERT INTO sys_user (username, password_hash, display_name, phone, email, status)
VALUES (
    'client_demo',
    '5b9af6660c393d148419bed2a8bc5fb8e182dd33b300c95b53e02625b86b9dd5',
    '演示客户',
    '13900000021',
    'client_demo@example.com',
    1
)
ON DUPLICATE KEY UPDATE
    password_hash = VALUES(password_hash),
    display_name = VALUES(display_name),
    phone = VALUES(phone),
    email = VALUES(email),
    status = VALUES(status);

INSERT INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id
FROM sys_user u
JOIN sys_role r ON r.role_code = 'CLIENT'
WHERE u.username = 'client_demo'
ON DUPLICATE KEY UPDATE user_id = VALUES(user_id);

INSERT INTO fund_company (company_code, company_name, company_short_name, status)
VALUES ('DEMO_CLIENT_FUND_COMPANY', 'DEMO Client Fund Management Co.', 'DEMO Client Fund', 1)
ON DUPLICATE KEY UPDATE
    company_name = VALUES(company_name),
    company_short_name = VALUES(company_short_name),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @demo_client_company_id = (
    SELECT id FROM fund_company WHERE company_code = 'DEMO_CLIENT_FUND_COMPANY' LIMIT 1
);

INSERT INTO fund_manager (manager_code, manager_name, qualification_date, introduction, status)
VALUES ('DEMO_CLIENT_FUND_MANAGER', 'DEMO Manager', '2018-01-01 00:00:00', 'DEMO seeded manager for acceptance review.', 1)
ON DUPLICATE KEY UPDATE
    manager_name = VALUES(manager_name),
    qualification_date = VALUES(qualification_date),
    introduction = VALUES(introduction),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @demo_client_manager_id = (
    SELECT id FROM fund_manager WHERE manager_code = 'DEMO_CLIENT_FUND_MANAGER' LIMIT 1
);

INSERT INTO fund (
    fund_code, fund_name, fund_type, risk_level, company_id, inception_date, currency_type, latest_nav, status
) VALUES
    ('DEMO_FUND_001', 'DEMO Cash Plus Fund A', 'MONEY', 1, @demo_client_company_id, '2021-01-04 00:00:00', 'CNY', 1.018600, 1),
    ('DEMO_FUND_002', 'DEMO Short Bond Fund A', 'BOND', 2, @demo_client_company_id, '2021-02-08 00:00:00', 'CNY', 1.045200, 1),
    ('DEMO_FUND_003', 'DEMO Core Bond Fund A', 'BOND', 2, @demo_client_company_id, '2021-03-12 00:00:00', 'CNY', 1.082400, 1),
    ('DEMO_FUND_004', 'DEMO Balanced Allocation Fund A', 'MIXED', 3, @demo_client_company_id, '2021-04-16 00:00:00', 'CNY', 1.126800, 1),
    ('DEMO_FUND_005', 'DEMO Dividend Balanced Fund A', 'MIXED', 3, @demo_client_company_id, '2021-05-20 00:00:00', 'CNY', 1.158900, 1),
    ('DEMO_FUND_006', 'DEMO CSI 300 Enhanced Fund A', 'INDEX', 3, @demo_client_company_id, '2021-06-24 00:00:00', 'CNY', 1.214500, 1),
    ('DEMO_FUND_007', 'DEMO Quality Growth Fund A', 'EQUITY', 4, @demo_client_company_id, '2021-07-28 00:00:00', 'CNY', 1.286300, 1),
    ('DEMO_FUND_008', 'DEMO Innovation Equity Fund A', 'EQUITY', 4, @demo_client_company_id, '2021-08-30 00:00:00', 'CNY', 1.335700, 1),
    ('DEMO_FUND_009', 'DEMO Low Volatility Fund A', 'MIXED', 2, @demo_client_company_id, '2021-09-10 00:00:00', 'CNY', 1.094100, 1),
    ('DEMO_FUND_010', 'DEMO Global Asset Fund A', 'FOF', 3, @demo_client_company_id, '2021-10-15 00:00:00', 'CNY', 1.173200, 1),
    ('DEMO_FUND_011', 'DEMO Stable Income Fund C', 'BOND', 1, @demo_client_company_id, '2022-01-05 00:00:00', 'CNY', 1.026500, 1),
    ('DEMO_FUND_012', 'DEMO Treasury Bond Fund A', 'BOND', 1, @demo_client_company_id, '2022-02-11 00:00:00', 'CNY', 1.031800, 1),
    ('DEMO_FUND_013', 'DEMO Consumption Equity Fund A', 'EQUITY', 4, @demo_client_company_id, '2022-03-18 00:00:00', 'CNY', 1.247900, 1),
    ('DEMO_FUND_014', 'DEMO Healthcare Equity Fund A', 'EQUITY', 4, @demo_client_company_id, '2022-04-22 00:00:00', 'CNY', 1.198600, 1),
    ('DEMO_FUND_015', 'DEMO Technology Index Fund A', 'INDEX', 4, @demo_client_company_id, '2022-05-27 00:00:00', 'CNY', 1.302100, 1),
    ('DEMO_FUND_016', 'DEMO ESG Mixed Fund A', 'MIXED', 3, @demo_client_company_id, '2022-06-30 00:00:00', 'CNY', 1.136400, 1),
    ('DEMO_FUND_017', 'DEMO Quant Select Fund A', 'EQUITY', 4, @demo_client_company_id, '2022-07-12 00:00:00', 'CNY', 1.221700, 1),
    ('DEMO_FUND_018', 'DEMO Absolute Return Fund A', 'MIXED', 3, @demo_client_company_id, '2022-08-19 00:00:00', 'CNY', 1.109800, 1),
    ('DEMO_FUND_019', 'DEMO Credit Bond Fund A', 'BOND', 2, @demo_client_company_id, '2022-09-23 00:00:00', 'CNY', 1.057600, 1),
    ('DEMO_FUND_020', 'DEMO Market Neutral Fund A', 'MIXED', 2, @demo_client_company_id, '2022-10-28 00:00:00', 'CNY', 1.066900, 1)
ON DUPLICATE KEY UPDATE
    fund_name = VALUES(fund_name),
    fund_type = VALUES(fund_type),
    risk_level = VALUES(risk_level),
    company_id = VALUES(company_id),
    latest_nav = VALUES(latest_nav),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_manager_rel (fund_id, manager_id, start_date, end_date, current_flag)
SELECT f.id, @demo_client_manager_id, '2021-01-01 00:00:00', NULL, 1
FROM fund f
WHERE f.fund_code LIKE 'DEMO_FUND_%'
ON DUPLICATE KEY UPDATE end_date = NULL, current_flag = 1, updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_nav (fund_id, nav_date, nav, accumulated_nav, daily_growth_rate)
SELECT f.id, d.nav_date, ROUND(f.latest_nav * d.factor, 6), ROUND(f.latest_nav * d.factor, 6), d.growth
FROM fund f
JOIN (
    SELECT '2026-06-03 00:00:00' AS nav_date, 0.982000 AS factor, 0.1200 AS growth UNION ALL
    SELECT '2026-06-04 00:00:00', 0.989000, 0.2400 UNION ALL
    SELECT '2026-06-05 00:00:00', 0.995000, 0.1800 UNION ALL
    SELECT '2026-06-08 00:00:00', 1.002000, 0.2600 UNION ALL
    SELECT '2026-06-09 00:00:00', 1.000000, -0.0800
) d
WHERE f.fund_code IN (
    'DEMO_FUND_001', 'DEMO_FUND_002', 'DEMO_FUND_003', 'DEMO_FUND_004', 'DEMO_FUND_005',
    'DEMO_FUND_006', 'DEMO_FUND_007', 'DEMO_FUND_008', 'DEMO_FUND_009', 'DEMO_FUND_010'
)
ON DUPLICATE KEY UPDATE
    nav = VALUES(nav),
    accumulated_nav = VALUES(accumulated_nav),
    daily_growth_rate = VALUES(daily_growth_rate),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_return (
    fund_id, return_date, return_1w, return_1m, return_3m, return_6m, return_1y, return_3y, return_since_inception
)
SELECT f.id, '2026-06-09', 0.006000, 0.018000, 0.042000, 0.071000, 0.118000, 0.235000, 0.286000
FROM fund f
WHERE f.fund_code IN ('DEMO_FUND_001', 'DEMO_FUND_002', 'DEMO_FUND_003', 'DEMO_FUND_004', 'DEMO_FUND_005')
ON DUPLICATE KEY UPDATE
    return_1w = VALUES(return_1w),
    return_1m = VALUES(return_1m),
    return_3m = VALUES(return_3m),
    return_6m = VALUES(return_6m),
    return_1y = VALUES(return_1y),
    return_3y = VALUES(return_3y),
    return_since_inception = VALUES(return_since_inception);

INSERT INTO fund_risk_metric (
    fund_id, metric_date, volatility, max_drawdown, sharpe_ratio, standard_deviation, downside_deviation, beta
)
SELECT f.id, '2026-06-09', 0.088000, 0.046000, 1.320000, 0.072000, 0.038000, 0.860000
FROM fund f
WHERE f.fund_code IN ('DEMO_FUND_001', 'DEMO_FUND_002', 'DEMO_FUND_003', 'DEMO_FUND_004', 'DEMO_FUND_005')
ON DUPLICATE KEY UPDATE
    volatility = VALUES(volatility),
    max_drawdown = VALUES(max_drawdown),
    sharpe_ratio = VALUES(sharpe_ratio),
    standard_deviation = VALUES(standard_deviation),
    downside_deviation = VALUES(downside_deviation),
    beta = VALUES(beta);

SET @demo_strategy_id = (
    SELECT id FROM strategy WHERE strategy_code = 'CSI300_ENHANCED_STRATEGY' LIMIT 1
);

INSERT INTO portfolio_product (
    product_code, product_name, strategy_id, risk_level, invest_period, product_type, description, status
) VALUES
    ('DEMO_STABLE_INCOME_PRODUCT', 'DEMO Stable Income Portfolio', @demo_strategy_id, 'LOW', 'MID', 'FOF', 'DEMO seeded listed portfolio product.', 'LISTED'),
    ('DEMO_BALANCED_GROWTH_PRODUCT', 'DEMO Balanced Growth Portfolio', @demo_strategy_id, 'MEDIUM', 'LONG', 'ASSET_ALLOC', 'DEMO seeded listed portfolio product.', 'LISTED'),
    ('DEMO_ACTIVE_EQUITY_PRODUCT', 'DEMO Active Equity Portfolio', @demo_strategy_id, 'HIGH', 'LONG', 'FUND_INDEX', 'DEMO seeded listed portfolio product.', 'LISTED')
ON DUPLICATE KEY UPDATE
    product_name = VALUES(product_name),
    strategy_id = VALUES(strategy_id),
    risk_level = VALUES(risk_level),
    invest_period = VALUES(invest_period),
    product_type = VALUES(product_type),
    description = VALUES(description),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @product_stable_id = (SELECT id FROM portfolio_product WHERE product_code = 'DEMO_STABLE_INCOME_PRODUCT' LIMIT 1);
SET @product_balanced_id = (SELECT id FROM portfolio_product WHERE product_code = 'DEMO_BALANCED_GROWTH_PRODUCT' LIMIT 1);
SET @product_active_id = (SELECT id FROM portfolio_product WHERE product_code = 'DEMO_ACTIVE_EQUITY_PRODUCT' LIMIT 1);
SET @product_csi_id = (SELECT id FROM portfolio_product WHERE product_code = 'CSI300_ENHANCED_PRODUCT' LIMIT 1);

INSERT INTO portfolio_holding (product_id, fund_id, target_weight, min_weight, max_weight, sort_no)
SELECT @product_stable_id, f.id, w.target_weight, w.min_weight, w.max_weight, w.sort_no
FROM fund f
JOIN (
    SELECT 'DEMO_FUND_001' AS fund_code, 0.500000 AS target_weight, 0.300000 AS min_weight, 0.700000 AS max_weight, 1 AS sort_no UNION ALL
    SELECT 'DEMO_FUND_002', 0.300000, 0.100000, 0.500000, 2 UNION ALL
    SELECT 'DEMO_FUND_003', 0.200000, 0.000000, 0.400000, 3
) w ON w.fund_code = f.fund_code
ON DUPLICATE KEY UPDATE
    target_weight = VALUES(target_weight),
    min_weight = VALUES(min_weight),
    max_weight = VALUES(max_weight),
    sort_no = VALUES(sort_no),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO portfolio_holding (product_id, fund_id, target_weight, min_weight, max_weight, sort_no)
SELECT @product_balanced_id, f.id, w.target_weight, w.min_weight, w.max_weight, w.sort_no
FROM fund f
JOIN (
    SELECT 'DEMO_FUND_004' AS fund_code, 0.350000 AS target_weight, 0.200000 AS min_weight, 0.500000 AS max_weight, 1 AS sort_no UNION ALL
    SELECT 'DEMO_FUND_005', 0.300000, 0.150000, 0.450000, 2 UNION ALL
    SELECT 'DEMO_FUND_006', 0.350000, 0.200000, 0.500000, 3
) w ON w.fund_code = f.fund_code
ON DUPLICATE KEY UPDATE
    target_weight = VALUES(target_weight),
    min_weight = VALUES(min_weight),
    max_weight = VALUES(max_weight),
    sort_no = VALUES(sort_no),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO portfolio_holding (product_id, fund_id, target_weight, min_weight, max_weight, sort_no)
SELECT @product_active_id, f.id, w.target_weight, w.min_weight, w.max_weight, w.sort_no
FROM fund f
JOIN (
    SELECT 'DEMO_FUND_007' AS fund_code, 0.400000 AS target_weight, 0.200000 AS min_weight, 0.600000 AS max_weight, 1 AS sort_no UNION ALL
    SELECT 'DEMO_FUND_008', 0.350000, 0.150000, 0.550000, 2 UNION ALL
    SELECT 'DEMO_FUND_015', 0.250000, 0.100000, 0.400000, 3
) w ON w.fund_code = f.fund_code
ON DUPLICATE KEY UPDATE
    target_weight = VALUES(target_weight),
    min_weight = VALUES(min_weight),
    max_weight = VALUES(max_weight),
    sort_no = VALUES(sort_no),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO portfolio_product_rule (
    product_id, min_buy_amount, min_append_amount, min_redeem_amount, lock_period_days, fee_rule, redeem_rule, status
) VALUES
    (@product_stable_id, 1000.000000, 500.000000, 500.000000, 7, 'DEMO subscription fee 0.10%', 'DEMO T+2 redemption', 'ACTIVE'),
    (@product_balanced_id, 2000.000000, 1000.000000, 1000.000000, 14, 'DEMO subscription fee 0.30%', 'DEMO T+3 redemption', 'ACTIVE'),
    (@product_active_id, 3000.000000, 1000.000000, 1000.000000, 30, 'DEMO subscription fee 0.50%', 'DEMO T+3 redemption', 'ACTIVE'),
    (@product_csi_id, 1000.000000, 500.000000, 500.000000, 7, 'DEMO subscription fee 0.20%', 'DEMO T+2 redemption', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    min_buy_amount = VALUES(min_buy_amount),
    min_append_amount = VALUES(min_append_amount),
    min_redeem_amount = VALUES(min_redeem_amount),
    lock_period_days = VALUES(lock_period_days),
    fee_rule = VALUES(fee_rule),
    redeem_rule = VALUES(redeem_rule),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO product_performance (product_id, performance_date, nav, daily_return, cumulative_return)
SELECT p.id, d.performance_date, d.nav, d.daily_return, d.cumulative_return
FROM portfolio_product p
JOIN (
    SELECT '2026-06-03' AS performance_date, 1.000000 AS nav, 0.000000 AS daily_return, 0.000000 AS cumulative_return UNION ALL
    SELECT '2026-06-04', 1.004000, 0.004000, 0.004000 UNION ALL
    SELECT '2026-06-05', 1.007500, 0.003486, 0.007500 UNION ALL
    SELECT '2026-06-08', 1.011800, 0.004268, 0.011800 UNION ALL
    SELECT '2026-06-09', 1.014600, 0.002767, 0.014600
) d
WHERE p.product_code IN (
    'DEMO_STABLE_INCOME_PRODUCT',
    'DEMO_BALANCED_GROWTH_PRODUCT',
    'DEMO_ACTIVE_EQUITY_PRODUCT'
)
ON DUPLICATE KEY UPDATE
    nav = VALUES(nav),
    daily_return = VALUES(daily_return),
    cumulative_return = VALUES(cumulative_return);

INSERT INTO portfolio_product_disclosure (product_id, title, disclosure_type, content, file_url, publish_time, status)
SELECT p.id, CONCAT('DEMO_', p.product_code, '_DISCLOSURE'), 'MONTHLY_REPORT',
       'DEMO disclosure record for client acceptance review. Not investment advice.',
       NULL, '2026-06-09 10:00:00', 'PUBLISHED'
FROM portfolio_product p
WHERE p.product_code IN (
    'DEMO_STABLE_INCOME_PRODUCT',
    'DEMO_BALANCED_GROWTH_PRODUCT',
    'DEMO_ACTIVE_EQUITY_PRODUCT',
    'CSI300_ENHANCED_PRODUCT'
)
AND NOT EXISTS (
    SELECT 1 FROM portfolio_product_disclosure d
    WHERE d.product_id = p.id AND d.title = CONCAT('DEMO_', p.product_code, '_DISCLOSURE')
);

INSERT INTO product_approval (
    product_id, approval_type, status, submitter_id, approver_id, opinion, submitted_at, approved_at
)
SELECT p.id, 'LISTING', 'APPROVED', NULL, NULL, 'DEMO_APPROVED_FOR_CLIENT_REVIEW',
       '2026-06-09 09:00:00', '2026-06-09 09:30:00'
FROM portfolio_product p
WHERE p.product_code IN (
    'DEMO_STABLE_INCOME_PRODUCT',
    'DEMO_BALANCED_GROWTH_PRODUCT',
    'DEMO_ACTIVE_EQUITY_PRODUCT'
)
AND NOT EXISTS (
    SELECT 1 FROM product_approval a
    WHERE a.product_id = p.id AND a.opinion = 'DEMO_APPROVED_FOR_CLIENT_REVIEW'
);

INSERT INTO customer (
    customer_no, customer_name, mobile, email, gender, age, region, risk_level, status
) VALUES (
    'CUST_DEMO_CLIENT',
    '演示客户',
    '13900000021',
    'client_demo@example.com',
    'FEMALE',
    30,
    'Shanghai',
    'MEDIUM',
    'ACTIVE'
)
ON DUPLICATE KEY UPDATE
    customer_name = VALUES(customer_name),
    mobile = VALUES(mobile),
    email = VALUES(email),
    gender = VALUES(gender),
    age = VALUES(age),
    region = VALUES(region),
    risk_level = VALUES(risk_level),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @client_customer_id = (SELECT id FROM customer WHERE customer_no = 'CUST_DEMO_CLIENT' LIMIT 1);

INSERT INTO customer_risk_assessment (
    customer_id, batch_no, total_score, risk_level, assess_time, expire_time, status
) VALUES (
    @client_customer_id,
    'DEMO_CLIENT_RISK_202606',
    68.000000,
    'MEDIUM',
    '2026-06-09 11:00:00',
    '2027-06-09 11:00:00',
    'VALID'
)
ON DUPLICATE KEY UPDATE
    customer_id = VALUES(customer_id),
    total_score = VALUES(total_score),
    risk_level = VALUES(risk_level),
    assess_time = VALUES(assess_time),
    expire_time = VALUES(expire_time),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO suitability_check (
    customer_id, product_id, customer_risk_level, product_risk_level, check_result,
    mismatch_reason, confirm_required, customer_confirmed, checked_at
)
SELECT @client_customer_id, @product_balanced_id, 'MEDIUM', 'MEDIUM', 'PASS',
       'DEMO suitability pass for client acceptance review', 0, 1, '2026-06-09 11:05:00'
WHERE NOT EXISTS (
    SELECT 1 FROM suitability_check
    WHERE customer_id = @client_customer_id
      AND product_id = @product_balanced_id
      AND mismatch_reason = 'DEMO suitability pass for client acceptance review'
);

INSERT INTO agreement_template (template_code, template_name, template_content, version, status)
VALUES (
    'DEMO_INVESTMENT_AGREEMENT',
    'DEMO Investment Agreement',
    'DEMO agreement template for client acceptance review. Not investment advice.',
    'v1',
    'ACTIVE'
)
ON DUPLICATE KEY UPDATE
    template_name = VALUES(template_name),
    template_content = VALUES(template_content),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @demo_template_id = (
    SELECT id FROM agreement_template
    WHERE template_code = 'DEMO_INVESTMENT_AGREEMENT' AND version = 'v1'
    LIMIT 1
);

INSERT INTO investment_agreement (
    agreement_no, customer_id, product_id, template_id, status, signed_at, remark
) VALUES (
    'DEMO_AGR_CLIENT_001',
    @client_customer_id,
    @product_balanced_id,
    @demo_template_id,
    'SIGNED',
    '2026-06-09 11:10:00',
    'DEMO signed agreement for client acceptance review'
)
ON DUPLICATE KEY UPDATE
    customer_id = VALUES(customer_id),
    product_id = VALUES(product_id),
    template_id = VALUES(template_id),
    status = VALUES(status),
    signed_at = VALUES(signed_at),
    remark = VALUES(remark),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO wealth_account (
    customer_id, account_no, customer_no, customer_name, product_id, status,
    available_cash, frozen_amount, total_asset
) VALUES (
    @client_customer_id,
    'WA_DEMO_CLIENT_001',
    'CUST_DEMO_CLIENT',
    '演示客户',
    @product_balanced_id,
    'ACTIVE',
    20000.000000,
    0.000000,
    152500.000000
)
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

SET @client_account_id = (SELECT id FROM wealth_account WHERE account_no = 'WA_DEMO_CLIENT_001' LIMIT 1);

UPDATE wealth_account
SET customer_id = @client_customer_id, customer_name = '演示客户'
WHERE account_no = 'WA_DEMO_001' AND customer_id IS NULL;

INSERT INTO account_position (wealth_account_id, fund_id, share_amount, market_value, cost_amount)
SELECT @client_account_id, f.id, p.share_amount, p.market_value, p.cost_amount
FROM fund f
JOIN (
    SELECT 'DEMO_FUND_004' AS fund_code, 32000.000000 AS share_amount, 52000.000000 AS market_value, 50000.000000 AS cost_amount UNION ALL
    SELECT 'DEMO_FUND_005', 28000.000000, 45500.000000, 43000.000000 UNION ALL
    SELECT 'DEMO_FUND_006', 24000.000000, 35000.000000, 33000.000000
) p ON p.fund_code = f.fund_code
ON DUPLICATE KEY UPDATE
    share_amount = VALUES(share_amount),
    market_value = VALUES(market_value),
    cost_amount = VALUES(cost_amount),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO wealth_account_asset (
    account_id, asset_date, total_asset, available_amount, frozen_amount,
    market_value, accumulated_income, daily_income
) VALUES
    (@client_account_id, '2026-06-03', 146200.000000, 20000.000000, 0.000000, 126200.000000, 2200.000000, 180.000000),
    (@client_account_id, '2026-06-04', 147050.000000, 20000.000000, 0.000000, 127050.000000, 3050.000000, 850.000000),
    (@client_account_id, '2026-06-05', 148300.000000, 20000.000000, 0.000000, 128300.000000, 4300.000000, 1250.000000),
    (@client_account_id, '2026-06-06', 149100.000000, 20000.000000, 0.000000, 129100.000000, 5100.000000, 800.000000),
    (@client_account_id, '2026-06-07', 150200.000000, 20000.000000, 0.000000, 130200.000000, 6200.000000, 1100.000000),
    (@client_account_id, '2026-06-08', 151450.000000, 20000.000000, 0.000000, 131450.000000, 7450.000000, 1250.000000),
    (@client_account_id, '2026-06-09', 152500.000000, 20000.000000, 0.000000, 132500.000000, 8500.000000, 1050.000000)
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
  AND income_type IN ('DEMO_DAILY', 'DEMO_DIVIDEND');

INSERT INTO income_detail (
    account_id, product_id, fund_id, income_date, income_type, income_amount, accumulated_income
) VALUES
    (@client_account_id, @product_balanced_id, NULL, '2026-06-05', 'DEMO_DAILY', 1250.000000, 4300.000000),
    (@client_account_id, @product_balanced_id, NULL, '2026-06-06', 'DEMO_DAILY', 800.000000, 5100.000000),
    (@client_account_id, @product_balanced_id, NULL, '2026-06-07', 'DEMO_DAILY', 1100.000000, 6200.000000),
    (@client_account_id, @product_balanced_id, NULL, '2026-06-08', 'DEMO_DAILY', 1250.000000, 7450.000000),
    (@client_account_id, @product_balanced_id, NULL, '2026-06-09', 'DEMO_DAILY', 1050.000000, 8500.000000),
    (@client_account_id, @product_balanced_id, NULL, '2026-06-09', 'DEMO_DIVIDEND', 320.000000, 8820.000000);

DELETE FROM fee_detail
WHERE account_id = @client_account_id
  AND remark = 'DEMO_CLIENT_FEE';

INSERT INTO fee_detail (
    account_id, product_id, fee_type, fee_amount, fee_date, fee_rate, remark
) VALUES (
    @client_account_id,
    @product_balanced_id,
    'SERVICE_FEE',
    38.000000,
    '2026-06-09',
    0.000300,
    'DEMO_CLIENT_FEE'
);

INSERT INTO transaction_flow (
    account_id, customer_id, product_id, flow_no, flow_type, amount,
    before_amount, after_amount, status, flow_time, remark
) VALUES
    (@client_account_id, @client_customer_id, @product_balanced_id, 'DEMO_FLOW_CLIENT_001', 'OPEN_ACCOUNT', 150000.000000, 0.000000, 150000.000000, 'SUCCESS', '2026-06-03 09:30:00', 'DEMO open account funding'),
    (@client_account_id, @client_customer_id, @product_balanced_id, 'DEMO_FLOW_CLIENT_002', 'BUY_APPLY', -80000.000000, 150000.000000, 70000.000000, 'SUCCESS', '2026-06-04 10:15:00', 'DEMO buy application'),
    (@client_account_id, @client_customer_id, @product_balanced_id, 'DEMO_FLOW_CLIENT_003', 'DIVIDEND', 320.000000, 70000.000000, 70320.000000, 'SUCCESS', '2026-06-09 14:20:00', 'DEMO dividend credited'),
    (@client_account_id, @client_customer_id, @product_balanced_id, 'DEMO_FLOW_CLIENT_004', 'REDEEM_APPLY', 5000.000000, 70320.000000, 75320.000000, 'SUCCESS', '2026-06-09 15:00:00', 'DEMO partial redemption')
ON DUPLICATE KEY UPDATE
    account_id = VALUES(account_id),
    customer_id = VALUES(customer_id),
    product_id = VALUES(product_id),
    flow_type = VALUES(flow_type),
    amount = VALUES(amount),
    before_amount = VALUES(before_amount),
    after_amount = VALUES(after_amount),
    status = VALUES(status),
    flow_time = VALUES(flow_time),
    remark = VALUES(remark),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO trade_order (
    order_no, task_id, product_id, wealth_account_id, order_type, status, reject_reason, submitted_at
) VALUES
    ('DEMO_ORDER_CLIENT_BUY_001', NULL, @product_balanced_id, @client_account_id, 'BUY', 'CONFIRMED', NULL, '2026-06-04 10:15:00'),
    ('DEMO_ORDER_CLIENT_BUY_002', NULL, @product_balanced_id, @client_account_id, 'BUY', 'SUBMITTED', NULL, '2026-06-08 11:10:00'),
    ('DEMO_ORDER_CLIENT_REDEEM_001', NULL, @product_balanced_id, @client_account_id, 'REDEEM', 'CONFIRMED', NULL, '2026-06-09 15:00:00')
ON DUPLICATE KEY UPDATE
    product_id = VALUES(product_id),
    wealth_account_id = VALUES(wealth_account_id),
    order_type = VALUES(order_type),
    status = VALUES(status),
    reject_reason = VALUES(reject_reason),
    submitted_at = VALUES(submitted_at),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM trade_order_item
WHERE order_id IN (
    SELECT id FROM trade_order
    WHERE order_no IN ('DEMO_ORDER_CLIENT_BUY_001', 'DEMO_ORDER_CLIENT_BUY_002', 'DEMO_ORDER_CLIENT_REDEEM_001')
);

INSERT INTO trade_order_item (
    order_id, fund_id, direction, amount, share_amount, status
)
SELECT o.id, f.id, i.direction, i.amount, i.share_amount, i.status
FROM trade_order o
JOIN (
    SELECT 'DEMO_ORDER_CLIENT_BUY_001' AS order_no, 'DEMO_FUND_004' AS fund_code, 'BUY' AS direction, 30000.000000 AS amount, 18500.000000 AS share_amount, 'CONFIRMED' AS status UNION ALL
    SELECT 'DEMO_ORDER_CLIENT_BUY_001', 'DEMO_FUND_005', 'BUY', 25000.000000, 15400.000000, 'CONFIRMED' UNION ALL
    SELECT 'DEMO_ORDER_CLIENT_BUY_001', 'DEMO_FUND_006', 'BUY', 25000.000000, 13700.000000, 'CONFIRMED' UNION ALL
    SELECT 'DEMO_ORDER_CLIENT_BUY_002', 'DEMO_FUND_004', 'BUY', 10000.000000, 6200.000000, 'CREATED' UNION ALL
    SELECT 'DEMO_ORDER_CLIENT_REDEEM_001', 'DEMO_FUND_005', 'SELL', 5000.000000, 3100.000000, 'CONFIRMED'
) i ON i.order_no = o.order_no
JOIN fund f ON f.fund_code = i.fund_code;
