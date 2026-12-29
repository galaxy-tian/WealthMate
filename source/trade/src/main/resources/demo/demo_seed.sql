-- Minimal acceptance data for the customer portfolio purchase closed loop.
-- Run after Flyway V15 has been applied.

INSERT INTO fund_company (
    company_code,
    company_name,
    company_short_name,
    establish_date,
    manage_scale,
    description,
    status
) VALUES
    ('ACCEPT_FC_001', 'Acceptance Fund Management Co Ltd', 'Accept Fund', '2010-01-01 00:00:00', 12800000000.00, 'Minimal acceptance fund company', 1),
    ('ACCEPT_FC_002', 'Stable Asset Management Co Ltd', 'Stable Asset', '2012-06-18 00:00:00', 8600000000.00, 'Supplementary acceptance fund company', 1)
ON DUPLICATE KEY UPDATE
    company_name = VALUES(company_name),
    company_short_name = VALUES(company_short_name),
    establish_date = VALUES(establish_date),
    manage_scale = VALUES(manage_scale),
    description = VALUES(description),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_manager (
    manager_code,
    manager_name,
    education,
    profile,
    qualification_date,
    introduction,
    status
) VALUES
    ('ACCEPT_FM_001', 'Manager Alpha', 'MSc Financial Engineering', 'Index enhanced and factor research', '2015-01-01 00:00:00', 'Responsible for index enhanced products', 1),
    ('ACCEPT_FM_002', 'Manager Beta', 'MSc Economics', 'Fixed income and low volatility allocation', '2016-06-01 00:00:00', 'Responsible for stable income products', 1)
ON DUPLICATE KEY UPDATE
    manager_name = VALUES(manager_name),
    education = VALUES(education),
    profile = VALUES(profile),
    qualification_date = VALUES(qualification_date),
    introduction = VALUES(introduction),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @company_1 = (SELECT id FROM fund_company WHERE company_code = 'ACCEPT_FC_001' LIMIT 1);
SET @company_2 = (SELECT id FROM fund_company WHERE company_code = 'ACCEPT_FC_002' LIMIT 1);
SET @manager_1 = (SELECT id FROM fund_manager WHERE manager_code = 'ACCEPT_FM_001' LIMIT 1);
SET @manager_2 = (SELECT id FROM fund_manager WHERE manager_code = 'ACCEPT_FM_002' LIMIT 1);

INSERT INTO fund (
    fund_code,
    fund_name,
    fund_type,
    risk_level,
    company_id,
    inception_date,
    currency_type,
    latest_nav,
    status
) VALUES
    ('ACPT001', 'Acceptance CSI300 Enhanced Fund A', 'INDEX_ENHANCED', 3, @company_1, '2018-01-01 00:00:00', 'CNY', 1.250000, 1),
    ('ACPT002', 'Acceptance CSI500 Enhanced Fund A', 'INDEX_ENHANCED', 3, @company_1, '2019-03-15 00:00:00', 'CNY', 1.080000, 1),
    ('ACPT003', 'Acceptance Stable Bond Fund A', 'BOND', 2, @company_2, '2020-05-20 00:00:00', 'CNY', 1.030000, 1),
    ('ACPT004', 'Acceptance Balanced Allocation Fund A', 'FOF', 3, @company_2, '2021-09-10 00:00:00', 'CNY', 1.120000, 1)
ON DUPLICATE KEY UPDATE
    fund_name = VALUES(fund_name),
    fund_type = VALUES(fund_type),
    risk_level = VALUES(risk_level),
    company_id = VALUES(company_id),
    inception_date = VALUES(inception_date),
    currency_type = VALUES(currency_type),
    latest_nav = VALUES(latest_nav),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @fund_1 = (SELECT id FROM fund WHERE fund_code = 'ACPT001' LIMIT 1);
SET @fund_2 = (SELECT id FROM fund WHERE fund_code = 'ACPT002' LIMIT 1);
SET @fund_3 = (SELECT id FROM fund WHERE fund_code = 'ACPT003' LIMIT 1);
SET @fund_4 = (SELECT id FROM fund WHERE fund_code = 'ACPT004' LIMIT 1);

INSERT INTO fund_manager_rel (
    fund_id,
    manager_id,
    start_date,
    current_flag
) VALUES
    (@fund_1, @manager_1, '2022-01-01 00:00:00', 1),
    (@fund_2, @manager_1, '2022-01-01 00:00:00', 1),
    (@fund_3, @manager_2, '2022-01-01 00:00:00', 1),
    (@fund_4, @manager_2, '2022-01-01 00:00:00', 1)
ON DUPLICATE KEY UPDATE
    current_flag = VALUES(current_flag),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_nav (
    fund_id,
    nav_date,
    nav,
    accumulated_nav,
    daily_growth_rate
) VALUES
    (@fund_1, '2026-06-05 00:00:00', 1.250000, 1.450000, 0.1200),
    (@fund_2, '2026-06-05 00:00:00', 1.080000, 1.180000, 0.0800),
    (@fund_3, '2026-06-05 00:00:00', 1.030000, 1.090000, 0.0200),
    (@fund_4, '2026-06-05 00:00:00', 1.120000, 1.200000, 0.0600)
ON DUPLICATE KEY UPDATE
    nav = VALUES(nav),
    accumulated_nav = VALUES(accumulated_nav),
    daily_growth_rate = VALUES(daily_growth_rate),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO strategy (
    strategy_code,
    strategy_name,
    strategy_type,
    risk_level,
    description,
    status
) VALUES
    ('ACCEPT_MIN_BUY_STRATEGY', 'Acceptance Minimal Purchase Strategy', 'FUND_INDEX', 'MEDIUM', 'For minimal customer purchase acceptance flow', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    strategy_name = VALUES(strategy_name),
    strategy_type = VALUES(strategy_type),
    risk_level = VALUES(risk_level),
    description = VALUES(description),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @strategy_id = (SELECT id FROM strategy WHERE strategy_code = 'ACCEPT_MIN_BUY_STRATEGY' LIMIT 1);

INSERT INTO strategy_holding (
    strategy_id,
    fund_id,
    target_weight,
    sort_no
) VALUES
    (@strategy_id, @fund_1, 0.400000, 1),
    (@strategy_id, @fund_2, 0.350000, 2),
    (@strategy_id, @fund_3, 0.250000, 3)
ON DUPLICATE KEY UPDATE
    target_weight = VALUES(target_weight),
    sort_no = VALUES(sort_no),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO portfolio_product (
    product_code,
    product_name,
    strategy_id,
    risk_level,
    invest_period,
    product_type,
    description,
    status
) VALUES
    ('ACCEPT_MIN_BUY_PRODUCT', 'Acceptance Minimal Purchase Portfolio', @strategy_id, 'MEDIUM', 'MID', 'FUND_INDEX', 'For minimal customer purchase acceptance flow', 'LISTED')
ON DUPLICATE KEY UPDATE
    product_name = VALUES(product_name),
    strategy_id = VALUES(strategy_id),
    risk_level = VALUES(risk_level),
    invest_period = VALUES(invest_period),
    product_type = VALUES(product_type),
    description = VALUES(description),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @product_id = (SELECT id FROM portfolio_product WHERE product_code = 'ACCEPT_MIN_BUY_PRODUCT' LIMIT 1);

INSERT INTO portfolio_holding (
    product_id,
    fund_id,
    target_weight,
    min_weight,
    max_weight,
    sort_no
) VALUES
    (@product_id, @fund_1, 0.400000, 0.300000, 0.500000, 1),
    (@product_id, @fund_2, 0.350000, 0.250000, 0.450000, 2),
    (@product_id, @fund_3, 0.250000, 0.150000, 0.350000, 3)
ON DUPLICATE KEY UPDATE
    target_weight = VALUES(target_weight),
    min_weight = VALUES(min_weight),
    max_weight = VALUES(max_weight),
    sort_no = VALUES(sort_no),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO portfolio_product_rule (
    product_id,
    min_buy_amount,
    min_append_amount,
    min_redeem_amount,
    lock_period_days,
    fee_rule,
    redeem_rule,
    status
) VALUES
    (@product_id, 1000.000000, 100.000000, 100.000000, 0, '0.001', 'Minimum redemption amount 100. No lock period for acceptance.', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    min_buy_amount = VALUES(min_buy_amount),
    min_append_amount = VALUES(min_append_amount),
    min_redeem_amount = VALUES(min_redeem_amount),
    lock_period_days = VALUES(lock_period_days),
    fee_rule = VALUES(fee_rule),
    redeem_rule = VALUES(redeem_rule),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO customer_kyc_question (
    question_code,
    question_text,
    question_type,
    sort_no,
    status
) VALUES
    ('ACCEPT_RISK_Q_001', 'Which risk tolerance level best describes you?', 'SINGLE', 1, 'ACTIVE')
ON DUPLICATE KEY UPDATE
    question_text = VALUES(question_text),
    question_type = VALUES(question_type),
    sort_no = VALUES(sort_no),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @kyc_question_id = (SELECT id FROM customer_kyc_question WHERE question_code = 'ACCEPT_RISK_Q_001' LIMIT 1);

INSERT INTO customer_kyc_option (
    question_id,
    option_code,
    option_text,
    score,
    sort_no,
    status
) VALUES
    (@kyc_question_id, 'LOW', 'Low risk tolerance', 20.00, 1, 'ACTIVE'),
    (@kyc_question_id, 'MEDIUM', 'Medium risk tolerance', 50.00, 2, 'ACTIVE'),
    (@kyc_question_id, 'HIGH', 'High risk tolerance', 80.00, 3, 'ACTIVE')
ON DUPLICATE KEY UPDATE
    option_text = VALUES(option_text),
    score = VALUES(score),
    sort_no = VALUES(sort_no),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO agreement_template (
    template_code,
    template_name,
    template_content,
    version,
    status
) VALUES
    ('ACCEPT_AGREEMENT_TEMPLATE', 'Acceptance Advisory Agreement Template', 'Template for minimal customer portfolio purchase acceptance flow.', '1.0', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    template_name = VALUES(template_name),
    template_content = VALUES(template_content),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SELECT @product_id AS product_id,
       @strategy_id AS strategy_id,
       @kyc_question_id AS kyc_question_id,
       (SELECT id FROM agreement_template WHERE template_code = 'ACCEPT_AGREEMENT_TEMPLATE' AND version = '1.0' LIMIT 1) AS template_id;
