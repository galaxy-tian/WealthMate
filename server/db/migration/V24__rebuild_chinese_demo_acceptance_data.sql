SET NAMES utf8mb4;

UPDATE sys_role
SET role_name = '系统管理员', remark = '后台管理与运营端管理员'
WHERE role_code = 'ADMIN';

INSERT INTO sys_role (role_code, role_name, status, remark)
VALUES ('CLIENT', '客户端普通用户', 1, '客户端验收演示角色')
ON DUPLICATE KEY UPDATE
    role_name = VALUES(role_name),
    status = VALUES(status),
    remark = VALUES(remark);

UPDATE sys_user
SET display_name = '系统管理员', status = 1
WHERE username = 'admin';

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

DELETE sur
FROM sys_user_role sur
JOIN sys_user u ON sur.user_id = u.id
JOIN sys_role r ON sur.role_id = r.id
WHERE (u.username = 'client_demo' AND r.role_code <> 'CLIENT')
   OR (u.username = 'admin' AND r.role_code = 'CLIENT');

INSERT INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id
FROM sys_user u
JOIN sys_role r ON r.role_code = 'CLIENT'
WHERE u.username = 'client_demo'
ON DUPLICATE KEY UPDATE user_id = VALUES(user_id);

INSERT INTO strategy (strategy_code, strategy_name, strategy_type, risk_level, description, status)
VALUES (
    'CSI300_ENHANCED_STRATEGY',
    '沪深300增强选基策略',
    'FUND_INDEX',
    'MEDIUM',
    'DEMO：围绕指数增强、红利、固收与均衡配置构建的演示选基策略，不代表真实投资建议。',
    'ACTIVE'
)
ON DUPLICATE KEY UPDATE
    strategy_name = VALUES(strategy_name),
    strategy_type = VALUES(strategy_type),
    risk_level = VALUES(risk_level),
    description = VALUES(description),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @demo_strategy_id = (
    SELECT id FROM strategy WHERE strategy_code = 'CSI300_ENHANCED_STRATEGY' LIMIT 1
);

INSERT INTO fund_company (company_code, company_name, company_short_name, status)
VALUES
    ('DEMO_COMPANY_HX', '华夏基金管理有限公司', '华夏基金', 1),
    ('DEMO_COMPANY_YFD', '易方达基金管理有限公司', '易方达基金', 1),
    ('DEMO_COMPANY_NF', '南方基金管理股份有限公司', '南方基金', 1),
    ('DEMO_COMPANY_BS', '博时基金管理有限公司', '博时基金', 1),
    ('DEMO_COMPANY_ZS', '招商基金管理有限公司', '招商基金', 1),
    ('DEMO_COMPANY_GF', '广发基金管理有限公司', '广发基金', 1),
    ('DEMO_COMPANY_FG', '富国基金管理有限公司', '富国基金', 1),
    ('DEMO_COMPANY_PH', '鹏华基金管理有限公司', '鹏华基金', 1),
    ('DEMO_COMPANY_HTF', '汇添富基金管理股份有限公司', '汇添富基金', 1),
    ('DEMO_COMPANY_GY', '工银瑞信基金管理有限公司', '工银瑞信基金', 1)
ON DUPLICATE KEY UPDATE
    company_name = VALUES(company_name),
    company_short_name = VALUES(company_short_name),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_manager (manager_code, manager_name, qualification_date, introduction, status)
VALUES
    ('DEMO_MANAGER_001', '李明远', '2016-01-01 00:00:00', 'DEMO：长期负责指数增强与量化策略研究。', 1),
    ('DEMO_MANAGER_002', '周若琳', '2017-03-01 00:00:00', 'DEMO：专注多资产配置与稳健收益组合管理。', 1),
    ('DEMO_MANAGER_003', '陈思源', '2015-06-01 00:00:00', 'DEMO：擅长权益行业轮动与成长风格配置。', 1),
    ('DEMO_MANAGER_004', '王嘉宁', '2018-09-01 00:00:00', 'DEMO：负责固收、短债与现金管理策略。', 1),
    ('DEMO_MANAGER_005', '赵一航', '2019-05-01 00:00:00', 'DEMO：负责海外资产与商品配置研究。', 1)
ON DUPLICATE KEY UPDATE
    manager_name = VALUES(manager_name),
    qualification_date = VALUES(qualification_date),
    introduction = VALUES(introduction),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund (
    fund_code, fund_name, fund_type, risk_level, company_id, inception_date, currency_type, latest_nav, status
) VALUES
    ('DEMO_FUND_001', '华夏沪深300指数增强A', 'INDEX', 3, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_HX'), '2021-01-04 00:00:00', 'CNY', 1.186000, 1),
    ('DEMO_FUND_002', '易方达蓝筹精选混合', 'MIXED', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_YFD'), '2021-02-08 00:00:00', 'CNY', 1.245000, 1),
    ('DEMO_FUND_003', '南方中证红利低波动ETF', 'INDEX', 3, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_NF'), '2021-03-12 00:00:00', 'CNY', 1.128000, 1),
    ('DEMO_FUND_004', '博时信用债稳健收益A', 'BOND', 2, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_BS'), '2021-04-16 00:00:00', 'CNY', 1.072000, 1),
    ('DEMO_FUND_005', '招商中证白酒指数A', 'INDEX', 5, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_ZS'), '2021-05-20 00:00:00', 'CNY', 1.318000, 1),
    ('DEMO_FUND_006', '广发纳斯达克100ETF联接', 'QDII', 5, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_GF'), '2021-06-24 00:00:00', 'CNY', 1.276000, 1),
    ('DEMO_FUND_007', '富国天惠成长混合A', 'MIXED', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_FG'), '2021-07-28 00:00:00', 'CNY', 1.224000, 1),
    ('DEMO_FUND_008', '鹏华丰禄债券A', 'BOND', 1, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_PH'), '2021-08-30 00:00:00', 'CNY', 1.041000, 1),
    ('DEMO_FUND_009', '汇添富消费行业混合', 'MIXED', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_HTF'), '2021-09-10 00:00:00', 'CNY', 1.196000, 1),
    ('DEMO_FUND_010', '工银瑞信核心价值混合A', 'MIXED', 3, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_GY'), '2021-10-15 00:00:00', 'CNY', 1.154000, 1),
    ('DEMO_FUND_011', '天弘余额宝货币A', 'MONEY', 1, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_YFD'), '2022-01-05 00:00:00', 'CNY', 1.000800, 1),
    ('DEMO_FUND_012', '嘉实沪深300ETF联接A', 'INDEX', 3, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_HX'), '2022-02-11 00:00:00', 'CNY', 1.109000, 1),
    ('DEMO_FUND_013', '景顺长城新兴成长混合A', 'MIXED', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_NF'), '2022-03-18 00:00:00', 'CNY', 1.238000, 1),
    ('DEMO_FUND_014', '银华中证央企红利ETF', 'INDEX', 3, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_ZS'), '2022-04-22 00:00:00', 'CNY', 1.086000, 1),
    ('DEMO_FUND_015', '中欧医疗健康混合A', 'STOCK', 5, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_HTF'), '2022-05-27 00:00:00', 'CNY', 1.168000, 1),
    ('DEMO_FUND_016', '华安黄金ETF联接A', 'COMMODITY', 3, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_GF'), '2022-06-30 00:00:00', 'CNY', 1.092000, 1),
    ('DEMO_FUND_017', '兴全合润混合A', 'MIXED', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_FG'), '2022-07-12 00:00:00', 'CNY', 1.215000, 1),
    ('DEMO_FUND_018', '平安短债债券A', 'BOND', 1, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_BS'), '2022-08-19 00:00:00', 'CNY', 1.026000, 1),
    ('DEMO_FUND_019', '交银趋势优先混合A', 'MIXED', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_GY'), '2022-09-23 00:00:00', 'CNY', 1.187000, 1),
    ('DEMO_FUND_020', '国泰中证全指证券公司ETF', 'INDEX', 5, (SELECT id FROM fund_company WHERE company_code = 'DEMO_COMPANY_HX'), '2022-10-28 00:00:00', 'CNY', 1.146000, 1)
ON DUPLICATE KEY UPDATE
    fund_name = VALUES(fund_name),
    fund_type = VALUES(fund_type),
    risk_level = VALUES(risk_level),
    company_id = VALUES(company_id),
    inception_date = VALUES(inception_date),
    latest_nav = VALUES(latest_nav),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM fund_manager_rel
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code LIKE 'DEMO\_FUND\_%');

INSERT INTO fund_manager_rel (fund_id, manager_id, start_date, end_date, current_flag)
SELECT f.id,
       CASE
           WHEN f.risk_level <= 2 THEN (SELECT id FROM fund_manager WHERE manager_code = 'DEMO_MANAGER_004')
           WHEN f.fund_type IN ('QDII', 'COMMODITY') THEN (SELECT id FROM fund_manager WHERE manager_code = 'DEMO_MANAGER_005')
           WHEN f.fund_type = 'INDEX' THEN (SELECT id FROM fund_manager WHERE manager_code = 'DEMO_MANAGER_001')
           WHEN f.risk_level >= 4 THEN (SELECT id FROM fund_manager WHERE manager_code = 'DEMO_MANAGER_003')
           ELSE (SELECT id FROM fund_manager WHERE manager_code = 'DEMO_MANAGER_002')
       END,
       DATE('2021-01-01'),
       NULL,
       1
FROM fund f
WHERE f.fund_code LIKE 'DEMO\_FUND\_%';

INSERT INTO fund_nav (fund_id, nav_date, nav, accumulated_nav, daily_growth_rate)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 179
)
SELECT f.id,
       DATE_SUB('2026-06-09', INTERVAL (179 - seq.n) DAY),
       ROUND(f.latest_nav * (0.900000 + seq.n * 0.000560 + (f.risk_level * 0.001500)), 6),
       ROUND(f.latest_nav * (0.900000 + seq.n * 0.000560 + (f.risk_level * 0.001500)), 6),
       ROUND((0.900000 + seq.n * 0.000560 + (f.risk_level * 0.001500) - (0.900000 + GREATEST(seq.n - 1, 0) * 0.000560 + (f.risk_level * 0.001500))) * 100, 4)
FROM fund f
JOIN seq
WHERE f.fund_code LIKE 'DEMO\_FUND\_%'
ON DUPLICATE KEY UPDATE
    nav = VALUES(nav),
    accumulated_nav = VALUES(accumulated_nav),
    daily_growth_rate = VALUES(daily_growth_rate),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_return (
    fund_id, return_date, return_1w, return_1m, return_3m, return_6m, return_1y, return_3y, return_since_inception
)
SELECT f.id,
       '2026-06-09',
       ROUND(0.0015 * f.risk_level, 6),
       ROUND(0.0060 + 0.0040 * f.risk_level, 6),
       ROUND(0.0150 + 0.0100 * f.risk_level, 6),
       ROUND(0.0280 + 0.0140 * f.risk_level, 6),
       ROUND(0.0520 + 0.0220 * f.risk_level, 6),
       ROUND(0.1200 + 0.0360 * f.risk_level, 6),
       ROUND(0.0900 + 0.0400 * f.risk_level, 6)
FROM fund f
WHERE f.fund_code LIKE 'DEMO\_FUND\_%'
ON DUPLICATE KEY UPDATE
    return_1w = VALUES(return_1w),
    return_1m = VALUES(return_1m),
    return_3m = VALUES(return_3m),
    return_6m = VALUES(return_6m),
    return_1y = VALUES(return_1y),
    return_3y = VALUES(return_3y),
    return_since_inception = VALUES(return_since_inception),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_risk_metric (
    fund_id, metric_date, volatility, max_drawdown, sharpe_ratio, standard_deviation, downside_deviation, beta
)
SELECT f.id,
       '2026-06-09',
       ROUND(0.0300 + 0.0250 * f.risk_level, 6),
       ROUND(0.0120 + 0.0180 * f.risk_level, 6),
       ROUND(1.6500 - 0.1200 * f.risk_level, 6),
       ROUND(0.0180 + 0.0200 * f.risk_level, 6),
       ROUND(0.0100 + 0.0120 * f.risk_level, 6),
       ROUND(0.3000 + 0.1400 * f.risk_level, 6)
FROM fund f
WHERE f.fund_code LIKE 'DEMO\_FUND\_%'
ON DUPLICATE KEY UPDATE
    volatility = VALUES(volatility),
    max_drawdown = VALUES(max_drawdown),
    sharpe_ratio = VALUES(sharpe_ratio),
    standard_deviation = VALUES(standard_deviation),
    downside_deviation = VALUES(downside_deviation),
    beta = VALUES(beta),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM fund_holding
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code LIKE 'DEMO\_FUND\_%');

INSERT INTO fund_holding (fund_id, report_date, holding_name, holding_code, holding_type, market_value, ratio)
SELECT f.id, '2026-06-09', h.holding_name, h.holding_code, h.holding_type, h.market_value, h.ratio
FROM fund f
JOIN (
    SELECT '贵州茅台' AS holding_name, '600519' AS holding_code, 'STOCK' AS holding_type, 18000000.000000 AS market_value, 0.080000 AS ratio UNION ALL
    SELECT '宁德时代', '300750', 'STOCK', 15000000.000000, 0.065000 UNION ALL
    SELECT '招商银行', '600036', 'STOCK', 13000000.000000, 0.055000 UNION ALL
    SELECT '国债活跃券', 'CGB-DEMO', 'BOND', 22000000.000000, 0.120000 UNION ALL
    SELECT '同业存单组合', 'CD-DEMO', 'BOND', 16000000.000000, 0.090000
) h
WHERE f.fund_code LIKE 'DEMO\_FUND\_%';

INSERT INTO fund_industry_allocation (fund_id, report_date, industry_name, ratio)
SELECT f.id, '2026-06-09', a.industry_name, a.ratio
FROM fund f
JOIN (
    SELECT '金融' AS industry_name, 0.180000 AS ratio UNION ALL
    SELECT '消费', 0.160000 UNION ALL
    SELECT '信息技术', 0.140000 UNION ALL
    SELECT '医药健康', 0.100000 UNION ALL
    SELECT '固定收益', 0.300000
) a
WHERE f.fund_code LIKE 'DEMO\_FUND\_%'
ON DUPLICATE KEY UPDATE
    ratio = VALUES(ratio),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO portfolio_product (
    product_code, product_name, strategy_id, risk_level, invest_period, product_type, description, status
) VALUES
    ('DEMO_PORT_001', '稳健增利精选组合', @demo_strategy_id, 'MEDIUM_LOW', 'MID', 'FOF', 'DEMO：以债券和低波红利为核心，适合追求稳健收益的演示客户。', 'LISTED'),
    ('DEMO_PORT_002', '均衡配置优选组合', @demo_strategy_id, 'MEDIUM', 'LONG', 'FOF', 'DEMO：均衡配置指数、红利、固收和消费主题资产，用于客户端验收展示。', 'LISTED'),
    ('DEMO_PORT_003', '成长进取科技组合', @demo_strategy_id, 'MEDIUM_HIGH', 'LONG', 'FOF', 'DEMO：侧重科技成长与权益资产，波动较高，仅用于演示。', 'LISTED'),
    ('DEMO_PORT_004', '低波动债券增强组合', @demo_strategy_id, 'LOW', 'MID', 'FOF', 'DEMO：以短债、信用债和货币资产为主，展示低风险配置路径。', 'LISTED'),
    ('DEMO_PORT_005', '红利价值长期组合', @demo_strategy_id, 'MEDIUM', 'LONG', 'FOF', 'DEMO：聚焦红利、价值和核心宽基资产，展示长期配置思路。', 'LISTED'),
    ('DEMO_PORT_006', '全球视野进取组合', @demo_strategy_id, 'HIGH', 'LONG', 'FOF', 'DEMO：覆盖海外、商品与高波动权益主题，风险较高，仅用于演示。', 'LISTED'),
    ('DEMO_STABLE_INCOME_PRODUCT', '稳健收益演示组合', @demo_strategy_id, 'LOW', 'MID', 'FOF', 'DEMO：旧演示组合中文化，保留兼容历史页面和测试数据。', 'LISTED'),
    ('DEMO_BALANCED_GROWTH_PRODUCT', '均衡成长演示组合', @demo_strategy_id, 'MEDIUM', 'LONG', 'FOF', 'DEMO：旧演示组合中文化，保留兼容历史页面和测试数据。', 'LISTED'),
    ('DEMO_ACTIVE_EQUITY_PRODUCT', '积极权益演示组合', @demo_strategy_id, 'HIGH', 'LONG', 'FOF', 'DEMO：旧演示组合中文化，保留兼容历史页面和测试数据。', 'LISTED')
ON DUPLICATE KEY UPDATE
    product_name = VALUES(product_name),
    strategy_id = VALUES(strategy_id),
    risk_level = VALUES(risk_level),
    invest_period = VALUES(invest_period),
    product_type = VALUES(product_type),
    description = VALUES(description),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM portfolio_holding
WHERE product_id IN (
    SELECT id FROM portfolio_product
    WHERE product_code IN (
        'DEMO_PORT_001','DEMO_PORT_002','DEMO_PORT_003','DEMO_PORT_004','DEMO_PORT_005','DEMO_PORT_006',
        'DEMO_STABLE_INCOME_PRODUCT','DEMO_BALANCED_GROWTH_PRODUCT','DEMO_ACTIVE_EQUITY_PRODUCT'
    )
);

INSERT INTO portfolio_holding (product_id, fund_id, target_weight, min_weight, max_weight, sort_no)
SELECT p.id, f.id, h.target_weight, GREATEST(h.target_weight - 0.100000, 0), LEAST(h.target_weight + 0.100000, 1), h.sort_no
FROM portfolio_product p
JOIN (
    SELECT 'DEMO_PORT_001' AS product_code, 'DEMO_FUND_004' AS fund_code, 0.350000 AS target_weight, 1 AS sort_no UNION ALL
    SELECT 'DEMO_PORT_001', 'DEMO_FUND_008', 0.300000, 2 UNION ALL
    SELECT 'DEMO_PORT_001', 'DEMO_FUND_003', 0.200000, 3 UNION ALL
    SELECT 'DEMO_PORT_001', 'DEMO_FUND_011', 0.150000, 4 UNION ALL
    SELECT 'DEMO_PORT_002', 'DEMO_FUND_001', 0.250000, 1 UNION ALL
    SELECT 'DEMO_PORT_002', 'DEMO_FUND_003', 0.250000, 2 UNION ALL
    SELECT 'DEMO_PORT_002', 'DEMO_FUND_010', 0.250000, 3 UNION ALL
    SELECT 'DEMO_PORT_002', 'DEMO_FUND_004', 0.250000, 4 UNION ALL
    SELECT 'DEMO_PORT_003', 'DEMO_FUND_002', 0.250000, 1 UNION ALL
    SELECT 'DEMO_PORT_003', 'DEMO_FUND_007', 0.250000, 2 UNION ALL
    SELECT 'DEMO_PORT_003', 'DEMO_FUND_013', 0.250000, 3 UNION ALL
    SELECT 'DEMO_PORT_003', 'DEMO_FUND_015', 0.250000, 4 UNION ALL
    SELECT 'DEMO_PORT_004', 'DEMO_FUND_008', 0.400000, 1 UNION ALL
    SELECT 'DEMO_PORT_004', 'DEMO_FUND_018', 0.300000, 2 UNION ALL
    SELECT 'DEMO_PORT_004', 'DEMO_FUND_011', 0.300000, 3 UNION ALL
    SELECT 'DEMO_PORT_005', 'DEMO_FUND_003', 0.300000, 1 UNION ALL
    SELECT 'DEMO_PORT_005', 'DEMO_FUND_014', 0.250000, 2 UNION ALL
    SELECT 'DEMO_PORT_005', 'DEMO_FUND_010', 0.250000, 3 UNION ALL
    SELECT 'DEMO_PORT_005', 'DEMO_FUND_019', 0.200000, 4 UNION ALL
    SELECT 'DEMO_PORT_006', 'DEMO_FUND_006', 0.350000, 1 UNION ALL
    SELECT 'DEMO_PORT_006', 'DEMO_FUND_016', 0.250000, 2 UNION ALL
    SELECT 'DEMO_PORT_006', 'DEMO_FUND_020', 0.250000, 3 UNION ALL
    SELECT 'DEMO_PORT_006', 'DEMO_FUND_005', 0.150000, 4 UNION ALL
    SELECT 'DEMO_STABLE_INCOME_PRODUCT', 'DEMO_FUND_004', 0.400000, 1 UNION ALL
    SELECT 'DEMO_STABLE_INCOME_PRODUCT', 'DEMO_FUND_008', 0.300000, 2 UNION ALL
    SELECT 'DEMO_STABLE_INCOME_PRODUCT', 'DEMO_FUND_018', 0.300000, 3 UNION ALL
    SELECT 'DEMO_BALANCED_GROWTH_PRODUCT', 'DEMO_FUND_001', 0.350000, 1 UNION ALL
    SELECT 'DEMO_BALANCED_GROWTH_PRODUCT', 'DEMO_FUND_003', 0.300000, 2 UNION ALL
    SELECT 'DEMO_BALANCED_GROWTH_PRODUCT', 'DEMO_FUND_010', 0.350000, 3 UNION ALL
    SELECT 'DEMO_ACTIVE_EQUITY_PRODUCT', 'DEMO_FUND_007', 0.350000, 1 UNION ALL
    SELECT 'DEMO_ACTIVE_EQUITY_PRODUCT', 'DEMO_FUND_013', 0.350000, 2 UNION ALL
    SELECT 'DEMO_ACTIVE_EQUITY_PRODUCT', 'DEMO_FUND_015', 0.300000, 3
) h ON h.product_code = p.product_code
JOIN fund f ON f.fund_code = h.fund_code;

INSERT INTO portfolio_product_rule (
    product_id, min_buy_amount, min_append_amount, min_redeem_amount, lock_period_days, fee_rule, redeem_rule, status
)
SELECT p.id,
       CASE WHEN p.risk_level = 'LOW' THEN 500.000000 ELSE 1000.000000 END,
       500.000000,
       500.000000,
       CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 30 ELSE 7 END,
       'DEMO：申购费率按组合风险分层展示，当前为验收演示口径。',
       'DEMO：赎回预计 T+2 至 T+3 确认，实际到账以业务规则为准。',
       'ACTIVE'
FROM portfolio_product p
WHERE p.product_code IN (
    'DEMO_PORT_001','DEMO_PORT_002','DEMO_PORT_003','DEMO_PORT_004','DEMO_PORT_005','DEMO_PORT_006',
    'DEMO_STABLE_INCOME_PRODUCT','DEMO_BALANCED_GROWTH_PRODUCT','DEMO_ACTIVE_EQUITY_PRODUCT'
)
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
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 119
)
SELECT p.id,
       DATE_SUB('2026-06-09', INTERVAL (119 - seq.n) DAY),
       ROUND(1.000000 + seq.n * 0.000850 - CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 0.018000 ELSE 0.006000 END * (MOD(seq.n, 17) = 0), 6),
       ROUND(0.000850 - CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') AND MOD(seq.n, 17) = 0 THEN 0.010000 ELSE 0 END, 6),
       ROUND(seq.n * 0.000850 - CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 0.018000 ELSE 0.006000 END * FLOOR(seq.n / 17), 6)
FROM portfolio_product p
JOIN seq
WHERE p.product_code IN (
    'DEMO_PORT_001','DEMO_PORT_002','DEMO_PORT_003','DEMO_PORT_004','DEMO_PORT_005','DEMO_PORT_006',
    'DEMO_STABLE_INCOME_PRODUCT','DEMO_BALANCED_GROWTH_PRODUCT','DEMO_ACTIVE_EQUITY_PRODUCT'
)
ON DUPLICATE KEY UPDATE
    nav = VALUES(nav),
    daily_return = VALUES(daily_return),
    cumulative_return = VALUES(cumulative_return);

DELETE FROM portfolio_product_disclosure
WHERE product_id IN (
    SELECT id FROM portfolio_product
    WHERE product_code IN (
        'DEMO_PORT_001','DEMO_PORT_002','DEMO_PORT_003','DEMO_PORT_004','DEMO_PORT_005','DEMO_PORT_006',
        'DEMO_STABLE_INCOME_PRODUCT','DEMO_BALANCED_GROWTH_PRODUCT','DEMO_ACTIVE_EQUITY_PRODUCT'
    )
)
AND (title LIKE 'DEMO\_%' OR content LIKE 'DEMO：%' OR content LIKE 'DEMO:%');

INSERT INTO portfolio_product_disclosure (product_id, title, disclosure_type, content, file_url, publish_time, status)
SELECT p.id, CONCAT('DEMO_', p.product_code, '_月度运作报告'), 'MONTHLY_REPORT',
       CONCAT('DEMO：', p.product_name, ' 月度运作报告，用于客户端验收展示，不构成投资建议。'),
       NULL, '2026-06-09 10:00:00', 'PUBLISHED'
FROM portfolio_product p
WHERE p.product_code IN (
    'DEMO_PORT_001','DEMO_PORT_002','DEMO_PORT_003','DEMO_PORT_004','DEMO_PORT_005','DEMO_PORT_006',
    'DEMO_STABLE_INCOME_PRODUCT','DEMO_BALANCED_GROWTH_PRODUCT','DEMO_ACTIVE_EQUITY_PRODUCT'
);

INSERT INTO portfolio_product_disclosure (product_id, title, disclosure_type, content, file_url, publish_time, status)
SELECT p.id, CONCAT('DEMO_', p.product_code, '_组合调仓说明'), 'ANNOUNCEMENT',
       CONCAT('DEMO：', p.product_name, ' 根据演示风险预算完成组合权重复核，数据仅用于系统验收。'),
       NULL, '2026-06-09 15:00:00', 'PUBLISHED'
FROM portfolio_product p
WHERE p.product_code IN (
    'DEMO_PORT_001','DEMO_PORT_002','DEMO_PORT_003','DEMO_PORT_004','DEMO_PORT_005','DEMO_PORT_006',
    'DEMO_STABLE_INCOME_PRODUCT','DEMO_BALANCED_GROWTH_PRODUCT','DEMO_ACTIVE_EQUITY_PRODUCT'
);

DELETE FROM product_approval
WHERE product_id IN (
    SELECT id FROM portfolio_product
    WHERE product_code IN ('DEMO_PORT_001','DEMO_PORT_002','DEMO_PORT_003','DEMO_PORT_004','DEMO_PORT_005','DEMO_PORT_006')
)
AND opinion LIKE 'DEMO%';

INSERT INTO product_approval (product_id, approval_type, status, submitter_id, approver_id, opinion, submitted_at, approved_at)
SELECT p.id, 'LISTING', 'APPROVED', NULL, NULL, 'DEMO：已完成演示组合上架审核。',
       '2026-06-09 09:00:00', '2026-06-09 09:30:00'
FROM portfolio_product p
WHERE p.product_code IN ('DEMO_PORT_001','DEMO_PORT_002','DEMO_PORT_003','DEMO_PORT_004','DEMO_PORT_005','DEMO_PORT_006');

INSERT INTO customer (
    customer_no, customer_name, mobile, email, gender, age, region, risk_level, status
) VALUES (
    'CUST_DEMO_CLIENT',
    '演示客户',
    '13900000021',
    'client_demo@example.com',
    'FEMALE',
    32,
    '上海',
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
SET @client_product_id = (SELECT id FROM portfolio_product WHERE product_code = 'DEMO_PORT_002' LIMIT 1);
SET @client_product_low_id = (SELECT id FROM portfolio_product WHERE product_code = 'DEMO_PORT_001' LIMIT 1);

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

DELETE FROM suitability_check
WHERE customer_id = @client_customer_id
  AND mismatch_reason LIKE 'DEMO%';

INSERT INTO suitability_check (
    customer_id, product_id, customer_risk_level, product_risk_level, check_result,
    mismatch_reason, confirm_required, customer_confirmed, checked_at
) VALUES
    (@client_customer_id, @client_product_id, 'MEDIUM', 'MEDIUM', 'PASS', 'DEMO：客户风险等级与均衡配置优选组合匹配。', 0, 1, '2026-06-09 11:05:00'),
    (@client_customer_id, @client_product_low_id, 'MEDIUM', 'MEDIUM_LOW', 'PASS', 'DEMO：客户风险等级覆盖稳健增利精选组合。', 0, 1, '2026-06-09 11:06:00');

INSERT INTO agreement_template (template_code, template_name, template_content, version, status)
VALUES (
    'DEMO_INVESTMENT_AGREEMENT',
    'DEMO 投顾组合服务协议',
    'DEMO：客户端验收使用的投顾组合服务协议模板，不代表真实合同文本。',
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
    @client_product_id,
    @demo_template_id,
    'SIGNED',
    '2026-06-09 11:10:00',
    'DEMO：演示客户已签署投顾组合服务协议。'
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
    @client_product_id,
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

DELETE FROM account_position WHERE wealth_account_id = @client_account_id;

INSERT INTO account_position (wealth_account_id, fund_id, share_amount, market_value, cost_amount)
SELECT @client_account_id, f.id, p.share_amount, p.market_value, p.cost_amount
FROM fund f
JOIN (
    SELECT 'DEMO_FUND_001' AS fund_code, 30000.000000 AS share_amount, 36500.000000 AS market_value, 35000.000000 AS cost_amount UNION ALL
    SELECT 'DEMO_FUND_003', 26000.000000, 31800.000000, 30000.000000 UNION ALL
    SELECT 'DEMO_FUND_004', 36000.000000, 38200.000000, 37000.000000 UNION ALL
    SELECT 'DEMO_FUND_010', 22000.000000, 26000.000000, 24500.000000
) p ON p.fund_code = f.fund_code;

INSERT INTO wealth_account_asset (
    account_id, asset_date, total_asset, available_amount, frozen_amount,
    market_value, accumulated_income, daily_income
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 29
)
SELECT @client_account_id,
       DATE_SUB('2026-06-09', INTERVAL (29 - seq.n) DAY),
       144000.000000 + seq.n * 290.000000 + MOD(seq.n, 5) * 95.000000,
       20000.000000,
       0.000000,
       124000.000000 + seq.n * 290.000000 + MOD(seq.n, 5) * 95.000000,
       2500.000000 + seq.n * 215.000000 + MOD(seq.n, 4) * 35.000000,
       120.000000 + MOD(seq.n, 6) * 45.000000
FROM seq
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
  AND income_type IN ('DAILY', 'DIVIDEND');

INSERT INTO income_detail (
    account_id, product_id, fund_id, income_date, income_type, income_amount, accumulated_income
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 29
)
SELECT @client_account_id,
       @client_product_id,
       NULL,
       DATE_SUB('2026-06-09', INTERVAL (29 - seq.n) DAY),
       'DAILY',
       120.000000 + MOD(seq.n, 6) * 45.000000,
       2500.000000 + seq.n * 215.000000 + MOD(seq.n, 4) * 35.000000
FROM seq;

INSERT INTO income_detail (
    account_id, product_id, fund_id, income_date, income_type, income_amount, accumulated_income
) VALUES (
    @client_account_id, @client_product_id, NULL, '2026-06-09', 'DIVIDEND', 320.500000, 8820.000000
);

DELETE FROM fee_detail
WHERE account_id = @client_account_id
  AND remark = 'DEMO：演示客户费用明细';

INSERT INTO fee_detail (
    account_id, product_id, fee_type, fee_amount, fee_date, fee_rate, remark
) VALUES
    (@client_account_id, @client_product_id, 'SERVICE_FEE', 18.600000, '2026-06-05', 0.000300, 'DEMO：演示客户费用明细'),
    (@client_account_id, @client_product_id, 'TRADE_FEE', 12.800000, '2026-06-07', 0.000200, 'DEMO：演示客户费用明细'),
    (@client_account_id, @client_product_id, 'SERVICE_FEE', 20.500000, '2026-06-09', 0.000300, 'DEMO：演示客户费用明细');

INSERT INTO transaction_flow (
    account_id, customer_id, product_id, flow_no, flow_type, amount,
    before_amount, after_amount, status, flow_time, remark
) VALUES
    (@client_account_id, @client_customer_id, @client_product_id, 'DEMO_FLOW_CLIENT_001', 'OPEN_ACCOUNT', 150000.000000, 0.000000, 150000.000000, 'SUCCESS', '2026-06-01 09:30:00', 'DEMO：演示客户开户入金'),
    (@client_account_id, @client_customer_id, @client_product_id, 'DEMO_FLOW_CLIENT_002', 'BUY_APPLY', -50000.000000, 150000.000000, 100000.000000, 'SUCCESS', '2026-06-02 10:15:00', 'DEMO：买入均衡配置优选组合'),
    (@client_account_id, @client_customer_id, @client_product_low_id, 'DEMO_FLOW_CLIENT_003', 'BUY_APPLY', -30000.000000, 100000.000000, 70000.000000, 'SUCCESS', '2026-06-03 10:10:00', 'DEMO：买入稳健增利精选组合'),
    (@client_account_id, @client_customer_id, @client_product_id, 'DEMO_FLOW_CLIENT_004', 'BUY_CONFIRM', -50000.000000, 70000.000000, 70000.000000, 'SUCCESS', '2026-06-04 14:20:00', 'DEMO：买入确认完成'),
    (@client_account_id, @client_customer_id, @client_product_low_id, 'DEMO_FLOW_CLIENT_005', 'BUY_CONFIRM', -30000.000000, 70000.000000, 70000.000000, 'SUCCESS', '2026-06-05 14:20:00', 'DEMO：稳健组合买入确认完成'),
    (@client_account_id, @client_customer_id, @client_product_id, 'DEMO_FLOW_CLIENT_006', 'DIVIDEND', 320.500000, 70000.000000, 70320.500000, 'SUCCESS', '2026-06-06 09:20:00', 'DEMO：红利到账'),
    (@client_account_id, @client_customer_id, @client_product_id, 'DEMO_FLOW_CLIENT_007', 'FEE', -18.600000, 70320.500000, 70301.900000, 'SUCCESS', '2026-06-07 15:30:00', 'DEMO：投顾服务费扣收'),
    (@client_account_id, @client_customer_id, @client_product_id, 'DEMO_FLOW_CLIENT_008', 'REDEEM_APPLY', 5000.000000, 70301.900000, 75301.900000, 'SUCCESS', '2026-06-08 15:00:00', 'DEMO：部分赎回申请'),
    (@client_account_id, @client_customer_id, @client_product_id, 'DEMO_FLOW_CLIENT_009', 'REDEEM_CONFIRM', 5000.000000, 75301.900000, 75301.900000, 'SUCCESS', '2026-06-09 11:00:00', 'DEMO：部分赎回确认'),
    (@client_account_id, @client_customer_id, @client_product_id, 'DEMO_FLOW_CLIENT_010', 'DIVIDEND', 185.200000, 75301.900000, 75487.100000, 'SUCCESS', '2026-06-09 14:20:00', 'DEMO：组合现金分红到账')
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
    ('DEMO_ORDER_CLIENT_BUY_001', NULL, @client_product_id, @client_account_id, 'BUY', 'CONFIRMED', NULL, '2026-06-02 10:15:00'),
    ('DEMO_ORDER_CLIENT_BUY_002', NULL, @client_product_low_id, @client_account_id, 'BUY', 'CONFIRMED', NULL, '2026-06-03 10:10:00'),
    ('DEMO_ORDER_CLIENT_REDEEM_001', NULL, @client_product_id, @client_account_id, 'REDEEM', 'CONFIRMED', NULL, '2026-06-08 15:00:00'),
    ('DEMO_ORDER_CLIENT_REBALANCE_001', NULL, @client_product_id, @client_account_id, 'REBALANCE', 'SUCCESS', NULL, '2026-06-09 09:00:00'),
    ('DEMO_ORDER_CLIENT_DIVIDEND_001', NULL, @client_product_id, @client_account_id, 'DIVIDEND', 'SUCCESS', NULL, '2026-06-09 14:20:00'),
    ('DEMO_ORDER_CLIENT_FEE_001', NULL, @client_product_id, @client_account_id, 'FEE', 'SUCCESS', NULL, '2026-06-09 15:30:00')
ON DUPLICATE KEY UPDATE
    product_id = VALUES(product_id),
    wealth_account_id = VALUES(wealth_account_id),
    order_type = VALUES(order_type),
    status = VALUES(status),
    reject_reason = VALUES(reject_reason),
    submitted_at = VALUES(submitted_at),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM delivery_order
WHERE delivery_no LIKE 'DEMO\_DELIVERY\_CLIENT\_%';

DELETE FROM trade_order_item
WHERE order_id IN (
    SELECT id FROM trade_order
    WHERE order_no LIKE 'DEMO\_ORDER\_CLIENT\_%'
);

INSERT INTO trade_order_item (
    order_id, fund_id, direction, amount, share_amount, status
)
SELECT o.id, f.id, i.direction, i.amount, i.share_amount, i.status
FROM trade_order o
JOIN (
    SELECT 'DEMO_ORDER_CLIENT_BUY_001' AS order_no, 'DEMO_FUND_001' AS fund_code, 'BUY' AS direction, 18000.000000 AS amount, 15177.000000 AS share_amount, 'CONFIRMED' AS status UNION ALL
    SELECT 'DEMO_ORDER_CLIENT_BUY_001', 'DEMO_FUND_003', 'BUY', 16000.000000, 14184.000000, 'CONFIRMED' UNION ALL
    SELECT 'DEMO_ORDER_CLIENT_BUY_001', 'DEMO_FUND_004', 'BUY', 16000.000000, 14925.000000, 'CONFIRMED' UNION ALL
    SELECT 'DEMO_ORDER_CLIENT_BUY_002', 'DEMO_FUND_004', 'BUY', 12000.000000, 11194.000000, 'CONFIRMED' UNION ALL
    SELECT 'DEMO_ORDER_CLIENT_BUY_002', 'DEMO_FUND_008', 'BUY', 10000.000000, 9606.000000, 'CONFIRMED' UNION ALL
    SELECT 'DEMO_ORDER_CLIENT_REDEEM_001', 'DEMO_FUND_003', 'SELL', 5000.000000, 4432.000000, 'CONFIRMED' UNION ALL
    SELECT 'DEMO_ORDER_CLIENT_REBALANCE_001', 'DEMO_FUND_010', 'BUY', 10000.000000, 8666.000000, 'SUCCESS'
) i ON i.order_no = o.order_no
JOIN fund f ON f.fund_code = i.fund_code;

INSERT INTO delivery_order (
    delivery_no, order_id, order_item_id, wealth_account_id, fund_id, direction,
    confirmed_amount, confirmed_share, result, error_code, error_reason, confirmed_at
)
SELECT CONCAT('DEMO_DELIVERY_CLIENT_', LPAD(ROW_NUMBER() OVER (ORDER BY i.id), 3, '0')),
       i.order_id,
       i.id,
       @client_account_id,
       i.fund_id,
       i.direction,
       i.amount,
       i.share_amount,
       'SUCCESS',
       NULL,
       NULL,
       '2026-06-09 16:00:00'
FROM trade_order_item i
JOIN trade_order o ON o.id = i.order_id
WHERE o.order_no LIKE 'DEMO\_ORDER\_CLIENT\_%'
  AND o.status IN ('CONFIRMED', 'SUCCESS');
