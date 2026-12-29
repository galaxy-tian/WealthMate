ALTER TABLE strategy
    ADD COLUMN investment_objective VARCHAR(255) DEFAULT NULL AFTER risk_level,
    ADD COLUMN investment_horizon VARCHAR(64) DEFAULT NULL AFTER investment_objective,
    ADD COLUMN target_return DECIMAL(10, 6) DEFAULT NULL AFTER investment_horizon,
    ADD COLUMN max_drawdown_limit DECIMAL(10, 6) DEFAULT NULL AFTER target_return,
    ADD COLUMN applicable_customer VARCHAR(255) DEFAULT NULL AFTER max_drawdown_limit,
    ADD COLUMN version INT NOT NULL DEFAULT 1 AFTER status,
    ADD COLUMN creator_id BIGINT DEFAULT NULL AFTER version,
    ADD COLUMN creator_name VARCHAR(64) DEFAULT NULL AFTER creator_id;

ALTER TABLE strategy_asset_allocation
    ADD COLUMN lower_limit DECIMAL(10, 6) DEFAULT NULL AFTER target_ratio,
    ADD COLUMN upper_limit DECIMAL(10, 6) DEFAULT NULL AFTER lower_limit,
    ADD COLUMN sort_no INT NOT NULL DEFAULT 0 AFTER upper_limit;

ALTER TABLE strategy_holding
    ADD COLUMN lower_limit DECIMAL(10, 6) DEFAULT NULL AFTER target_weight,
    ADD COLUMN upper_limit DECIMAL(10, 6) DEFAULT NULL AFTER lower_limit,
    ADD COLUMN role_type VARCHAR(32) NOT NULL DEFAULT 'CORE' AFTER upper_limit,
    ADD COLUMN selection_reason VARCHAR(500) DEFAULT NULL AFTER role_type,
    ADD COLUMN factor_score DECIMAL(20, 6) DEFAULT NULL AFTER selection_reason;

CREATE TABLE IF NOT EXISTS strategy_performance (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    strategy_id BIGINT NOT NULL,
    performance_date DATE NOT NULL,
    nav_value DECIMAL(20, 6) NOT NULL,
    daily_return DECIMAL(20, 6) DEFAULT NULL,
    cumulative_return DECIMAL(20, 6) DEFAULT NULL,
    benchmark_nav DECIMAL(20, 6) DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_strategy_performance (strategy_id, performance_date),
    KEY idx_strategy_performance_date (performance_date),
    CONSTRAINT fk_strategy_performance_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS strategy_risk_metric (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    strategy_id BIGINT NOT NULL,
    calculation_date DATE NOT NULL,
    annual_return DECIMAL(20, 6) DEFAULT NULL,
    annual_volatility DECIMAL(20, 6) DEFAULT NULL,
    max_drawdown DECIMAL(20, 6) DEFAULT NULL,
    sharpe_ratio DECIMAL(20, 6) DEFAULT NULL,
    sortino_ratio DECIMAL(20, 6) DEFAULT NULL,
    calmar_ratio DECIMAL(20, 6) DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_strategy_risk_metric (strategy_id, calculation_date),
    CONSTRAINT fk_strategy_risk_metric_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET @first_strategy_id = (SELECT id FROM strategy ORDER BY id LIMIT 1);
UPDATE strategy
SET strategy_code = 'ST2026001',
    strategy_name = '稳健增利资产配置策略',
    strategy_type = 'ASSET_ALLOCATION',
    risk_level = 'MEDIUM_LOW',
    investment_objective = '追求中低波动下的长期稳健增值',
    investment_horizon = '一年以上',
    target_return = 0.058000,
    max_drawdown_limit = 0.080000,
    applicable_customer = '稳健型及以上客户',
    description = '以固收和权益资产均衡配置为核心，兼顾流动性和回撤控制。',
    status = 'ACTIVE',
    version = 1,
    creator_name = '系统管理员'
WHERE id = @first_strategy_id;

SET @second_strategy_id = (SELECT id FROM strategy WHERE id <> @first_strategy_id ORDER BY id LIMIT 1);
UPDATE strategy
SET strategy_code = 'ST2026006',
    strategy_name = '优选基金稳健FOF策略',
    strategy_type = 'FOF',
    risk_level = 'MEDIUM_LOW',
    investment_objective = '通过优选基金组合获得稳健收益',
    investment_horizon = '一年以上',
    target_return = 0.062000,
    max_drawdown_limit = 0.090000,
    applicable_customer = '稳健型及以上客户',
    description = '从基金研究结果中筛选低波动、稳定收益基金构建FOF组合。',
    status = 'ACTIVE',
    version = 1,
    creator_name = '系统管理员'
WHERE id = @second_strategy_id;

INSERT INTO strategy (
    strategy_code, strategy_name, strategy_type, risk_level, investment_objective, investment_horizon,
    target_return, max_drawdown_limit, applicable_customer, description, status, version, creator_name
) VALUES
('ST2026001', '稳健增利资产配置策略', 'ASSET_ALLOCATION', 'MEDIUM_LOW', '追求中低波动下的长期稳健增值', '一年以上', 0.058000, 0.080000, '稳健型及以上客户', '以固收和权益资产均衡配置为核心，兼顾流动性和回撤控制。', 'ACTIVE', 1, '系统管理员'),
('ST2026002', '核心资产均衡配置策略', 'ASSET_ALLOCATION', 'MEDIUM', '构建跨资产均衡配置组合', '一年以上', 0.072000, 0.120000, '平衡型及以上客户', '围绕权益、固收和货币资产进行长期均衡配置。', 'ACTIVE', 1, '系统管理员'),
('ST2026003', '成长进取多资产策略', 'ASSET_ALLOCATION', 'MEDIUM_HIGH', '提高权益和海外资产弹性收益', '三年以上', 0.098000, 0.180000, '成长型及以上客户', '提高成长资产配置比例，同时保留固收资产稳定组合波动。', 'ACTIVE', 1, '系统管理员'),
('ST2026004', '低波动固收增强策略', 'ASSET_ALLOCATION', 'LOW', '在低波动约束下获取固定收益增强', '六个月以上', 0.042000, 0.040000, '保守型及以上客户', '以固收类基金为核心，配置少量权益和货币资产增强收益。', 'ACTIVE', 1, '系统管理员'),
('ST2026005', '养老目标稳健配置策略', 'ASSET_ALLOCATION', 'MEDIUM_LOW', '面向养老目标的长期稳健配置', '三年以上', 0.060000, 0.090000, '稳健型及以上客户', '以长期资金配置为目标，强调分散、流动性和回撤控制。', 'ACTIVE', 1, '系统管理员'),
('ST2026006', '优选基金稳健FOF策略', 'FOF', 'MEDIUM_LOW', '通过优选基金组合获得稳健收益', '一年以上', 0.062000, 0.090000, '稳健型及以上客户', '从基金研究结果中筛选低波动、稳定收益基金构建FOF组合。', 'ACTIVE', 1, '系统管理员'),
('ST2026007', '核心基金均衡FOF策略', 'FOF', 'MEDIUM', '以核心基金组合追求均衡收益', '一年以上', 0.075000, 0.130000, '平衡型及以上客户', '精选多类型核心基金形成风险分散的FOF策略。', 'ACTIVE', 1, '系统管理员'),
('ST2026008', '成长精选FOF策略', 'FOF', 'MEDIUM_HIGH', '精选成长风格基金追求较高收益', '三年以上', 0.105000, 0.200000, '成长型及以上客户', '聚焦成长风格和高综合评分基金，同时进行行业与基金公司分散。', 'ACTIVE', 1, '系统管理员'),
('ST2026009', '红利价值FOF策略', 'FOF', 'MEDIUM', '布局红利和价值风格基金', '一年以上', 0.078000, 0.140000, '平衡型及以上客户', '偏重红利、价值和质量风格基金，追求较稳定的权益收益。', 'ACTIVE', 1, '系统管理员'),
('ST2026010', '全球配置FOF策略', 'FOF', 'HIGH', '通过全球资产配置提高组合弹性', '三年以上', 0.120000, 0.240000, '进取型客户', '覆盖权益、海外和商品等多元资产，适合高风险承受能力客户。', 'ACTIVE', 1, '系统管理员')
ON DUPLICATE KEY UPDATE
    strategy_name = VALUES(strategy_name),
    strategy_type = VALUES(strategy_type),
    risk_level = VALUES(risk_level),
    investment_objective = VALUES(investment_objective),
    investment_horizon = VALUES(investment_horizon),
    target_return = VALUES(target_return),
    max_drawdown_limit = VALUES(max_drawdown_limit),
    applicable_customer = VALUES(applicable_customer),
    description = VALUES(description),
    status = VALUES(status),
    version = VALUES(version),
    creator_name = VALUES(creator_name),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO strategy_asset_allocation (
    strategy_id, asset_type, target_ratio, lower_limit, upper_limit, sort_no
)
SELECT s.id, a.asset_type, a.target_ratio, a.lower_limit, a.upper_limit, a.sort_no
FROM strategy s
JOIN (
    SELECT 'ST2026001' strategy_code, 'EQUITY' asset_type, 0.350000 target_ratio, 0.250000 lower_limit, 0.450000 upper_limit, 1 sort_no UNION ALL
    SELECT 'ST2026001', 'FIXED_INCOME', 0.400000, 0.300000, 0.500000, 2 UNION ALL
    SELECT 'ST2026001', 'MONEY_MARKET', 0.100000, 0.050000, 0.180000, 3 UNION ALL
    SELECT 'ST2026001', 'COMMODITY', 0.050000, 0.000000, 0.100000, 4 UNION ALL
    SELECT 'ST2026001', 'OVERSEAS', 0.100000, 0.000000, 0.180000, 5 UNION ALL
    SELECT 'ST2026002', 'EQUITY', 0.450000, 0.350000, 0.550000, 1 UNION ALL
    SELECT 'ST2026002', 'FIXED_INCOME', 0.300000, 0.200000, 0.400000, 2 UNION ALL
    SELECT 'ST2026002', 'MONEY_MARKET', 0.100000, 0.050000, 0.180000, 3 UNION ALL
    SELECT 'ST2026002', 'COMMODITY', 0.050000, 0.000000, 0.100000, 4 UNION ALL
    SELECT 'ST2026002', 'OVERSEAS', 0.100000, 0.000000, 0.180000, 5 UNION ALL
    SELECT 'ST2026003', 'EQUITY', 0.600000, 0.450000, 0.700000, 1 UNION ALL
    SELECT 'ST2026003', 'FIXED_INCOME', 0.180000, 0.100000, 0.300000, 2 UNION ALL
    SELECT 'ST2026003', 'MONEY_MARKET', 0.070000, 0.050000, 0.120000, 3 UNION ALL
    SELECT 'ST2026003', 'COMMODITY', 0.050000, 0.000000, 0.100000, 4 UNION ALL
    SELECT 'ST2026003', 'OVERSEAS', 0.100000, 0.050000, 0.180000, 5 UNION ALL
    SELECT 'ST2026004', 'EQUITY', 0.150000, 0.050000, 0.250000, 1 UNION ALL
    SELECT 'ST2026004', 'FIXED_INCOME', 0.650000, 0.550000, 0.780000, 2 UNION ALL
    SELECT 'ST2026004', 'MONEY_MARKET', 0.150000, 0.080000, 0.250000, 3 UNION ALL
    SELECT 'ST2026004', 'COMMODITY', 0.050000, 0.000000, 0.080000, 4 UNION ALL
    SELECT 'ST2026005', 'EQUITY', 0.300000, 0.200000, 0.420000, 1 UNION ALL
    SELECT 'ST2026005', 'FIXED_INCOME', 0.450000, 0.350000, 0.580000, 2 UNION ALL
    SELECT 'ST2026005', 'MONEY_MARKET', 0.120000, 0.060000, 0.200000, 3 UNION ALL
    SELECT 'ST2026005', 'OVERSEAS', 0.080000, 0.000000, 0.150000, 4 UNION ALL
    SELECT 'ST2026005', 'COMMODITY', 0.050000, 0.000000, 0.100000, 5 UNION ALL
    SELECT 'ST2026006', 'EQUITY', 0.320000, 0.220000, 0.420000, 1 UNION ALL
    SELECT 'ST2026006', 'FIXED_INCOME', 0.430000, 0.320000, 0.550000, 2 UNION ALL
    SELECT 'ST2026006', 'MONEY_MARKET', 0.100000, 0.050000, 0.180000, 3 UNION ALL
    SELECT 'ST2026006', 'OVERSEAS', 0.100000, 0.000000, 0.180000, 4 UNION ALL
    SELECT 'ST2026006', 'COMMODITY', 0.050000, 0.000000, 0.100000, 5 UNION ALL
    SELECT 'ST2026007', 'EQUITY', 0.450000, 0.320000, 0.580000, 1 UNION ALL
    SELECT 'ST2026007', 'FIXED_INCOME', 0.300000, 0.200000, 0.420000, 2 UNION ALL
    SELECT 'ST2026007', 'MONEY_MARKET', 0.100000, 0.050000, 0.180000, 3 UNION ALL
    SELECT 'ST2026007', 'OVERSEAS', 0.100000, 0.000000, 0.180000, 4 UNION ALL
    SELECT 'ST2026007', 'COMMODITY', 0.050000, 0.000000, 0.100000, 5 UNION ALL
    SELECT 'ST2026008', 'EQUITY', 0.620000, 0.480000, 0.720000, 1 UNION ALL
    SELECT 'ST2026008', 'FIXED_INCOME', 0.150000, 0.080000, 0.250000, 2 UNION ALL
    SELECT 'ST2026008', 'MONEY_MARKET', 0.080000, 0.050000, 0.120000, 3 UNION ALL
    SELECT 'ST2026008', 'OVERSEAS', 0.100000, 0.030000, 0.180000, 4 UNION ALL
    SELECT 'ST2026008', 'COMMODITY', 0.050000, 0.000000, 0.100000, 5 UNION ALL
    SELECT 'ST2026009', 'EQUITY', 0.500000, 0.350000, 0.620000, 1 UNION ALL
    SELECT 'ST2026009', 'FIXED_INCOME', 0.250000, 0.180000, 0.380000, 2 UNION ALL
    SELECT 'ST2026009', 'MONEY_MARKET', 0.100000, 0.050000, 0.180000, 3 UNION ALL
    SELECT 'ST2026009', 'OVERSEAS', 0.080000, 0.000000, 0.150000, 4 UNION ALL
    SELECT 'ST2026009', 'COMMODITY', 0.070000, 0.000000, 0.120000, 5 UNION ALL
    SELECT 'ST2026010', 'EQUITY', 0.500000, 0.350000, 0.650000, 1 UNION ALL
    SELECT 'ST2026010', 'FIXED_INCOME', 0.150000, 0.050000, 0.280000, 2 UNION ALL
    SELECT 'ST2026010', 'MONEY_MARKET', 0.050000, 0.030000, 0.100000, 3 UNION ALL
    SELECT 'ST2026010', 'OVERSEAS', 0.250000, 0.120000, 0.350000, 4 UNION ALL
    SELECT 'ST2026010', 'COMMODITY', 0.050000, 0.000000, 0.120000, 5
) a ON a.strategy_code = s.strategy_code
WHERE 1 = 1
ON DUPLICATE KEY UPDATE
    target_ratio = VALUES(target_ratio),
    lower_limit = VALUES(lower_limit),
    upper_limit = VALUES(upper_limit),
    sort_no = VALUES(sort_no),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO strategy_holding (
    strategy_id, fund_id, target_weight, lower_limit, upper_limit, role_type, selection_reason, factor_score, sort_no
)
SELECT s.id,
       f.id,
       p.target_weight,
       GREATEST(p.target_weight - 0.050000, 0.010000),
       LEAST(p.target_weight + 0.080000, 0.300000),
       p.role_type,
       CONCAT('综合因子评分靠前，风格与策略目标匹配，适合作为', CASE p.role_type WHEN 'CORE' THEN '核心配置' WHEN 'SATELLITE' THEN '卫星配置' WHEN 'DEFENSIVE' THEN '防御配置' ELSE '流动性配置' END),
       72 + MOD(f.id * 7 + st.seq * 3, 24),
       p.pos
FROM (
    SELECT 'ST2026001' strategy_code, 1 seq UNION ALL
    SELECT 'ST2026002', 2 UNION ALL SELECT 'ST2026003', 3 UNION ALL SELECT 'ST2026004', 4 UNION ALL SELECT 'ST2026005', 5 UNION ALL
    SELECT 'ST2026006', 6 UNION ALL SELECT 'ST2026007', 7 UNION ALL SELECT 'ST2026008', 8 UNION ALL SELECT 'ST2026009', 9 UNION ALL SELECT 'ST2026010', 10
) st
JOIN strategy s ON s.strategy_code = st.strategy_code
JOIN (
    SELECT 1 pos, 0.240000 target_weight, 'CORE' role_type UNION ALL
    SELECT 2, 0.220000, 'CORE' UNION ALL
    SELECT 3, 0.200000, 'SATELLITE' UNION ALL
    SELECT 4, 0.180000, 'DEFENSIVE' UNION ALL
    SELECT 5, 0.160000, 'LIQUIDITY'
) p
JOIN (
    SELECT id, ROW_NUMBER() OVER (ORDER BY id) AS rn
    FROM fund
    WHERE fund_name IS NOT NULL
      AND fund_name <> ''
      AND LOWER(fund_name) NOT LIKE '%demo%'
      AND LOWER(fund_name) NOT LIKE '%test%'
      AND LOWER(fund_name) NOT LIKE '%playwright%'
) f ON f.rn = MOD((st.seq - 1) * 5 + p.pos - 1, 50) + 1
WHERE 1 = 1
ON DUPLICATE KEY UPDATE
    target_weight = VALUES(target_weight),
    lower_limit = VALUES(lower_limit),
    upper_limit = VALUES(upper_limit),
    role_type = VALUES(role_type),
    selection_reason = VALUES(selection_reason),
    factor_score = VALUES(factor_score),
    sort_no = VALUES(sort_no),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO strategy_performance (
    strategy_id, performance_date, nav_value, daily_return, cumulative_return, benchmark_nav
)
SELECT s.id,
       DATE_SUB(CURDATE(), INTERVAL (179 - n.n) DAY),
       ROUND(1 + s.target_return * n.n / 252 + (MOD(n.n + st.seq, 9) - 4) * 0.0005, 6),
       ROUND(0.0002 + MOD(n.n + st.seq, 7) * 0.00008, 6),
       ROUND(s.target_return * n.n / 252 + (MOD(n.n + st.seq, 9) - 4) * 0.0005, 6),
       ROUND(1 + s.target_return * 0.72 * n.n / 252, 6)
FROM (
    SELECT 'ST2026001' strategy_code, 1 seq UNION ALL
    SELECT 'ST2026002', 2 UNION ALL SELECT 'ST2026003', 3 UNION ALL SELECT 'ST2026004', 4 UNION ALL SELECT 'ST2026005', 5 UNION ALL
    SELECT 'ST2026006', 6 UNION ALL SELECT 'ST2026007', 7 UNION ALL SELECT 'ST2026008', 8 UNION ALL SELECT 'ST2026009', 9 UNION ALL SELECT 'ST2026010', 10
) st
JOIN strategy s ON s.strategy_code = st.strategy_code
JOIN (
    SELECT ones.n + tens.n * 10 + hundreds.n * 100 AS n
    FROM (SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) ones
    CROSS JOIN (SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) tens
    CROSS JOIN (SELECT 0 n UNION ALL SELECT 1) hundreds
    WHERE ones.n + tens.n * 10 + hundreds.n * 100 < 180
) n
WHERE 1 = 1
ON DUPLICATE KEY UPDATE
    nav_value = VALUES(nav_value),
    daily_return = VALUES(daily_return),
    cumulative_return = VALUES(cumulative_return),
    benchmark_nav = VALUES(benchmark_nav);

INSERT INTO strategy_risk_metric (
    strategy_id, calculation_date, annual_return, annual_volatility, max_drawdown, sharpe_ratio, sortino_ratio, calmar_ratio
)
SELECT s.id,
       CURDATE(),
       s.target_return,
       CASE s.risk_level WHEN 'LOW' THEN 0.045000 WHEN 'MEDIUM_LOW' THEN 0.080000 WHEN 'MEDIUM' THEN 0.120000 WHEN 'MEDIUM_HIGH' THEN 0.180000 ELSE 0.240000 END,
       -s.max_drawdown_limit,
       CASE s.risk_level WHEN 'LOW' THEN 1.180000 WHEN 'MEDIUM_LOW' THEN 1.260000 WHEN 'MEDIUM' THEN 1.320000 WHEN 'MEDIUM_HIGH' THEN 1.160000 ELSE 1.020000 END,
       CASE s.risk_level WHEN 'LOW' THEN 1.520000 WHEN 'MEDIUM_LOW' THEN 1.680000 WHEN 'MEDIUM' THEN 1.740000 WHEN 'MEDIUM_HIGH' THEN 1.430000 ELSE 1.210000 END,
       CASE s.risk_level WHEN 'LOW' THEN 1.050000 WHEN 'MEDIUM_LOW' THEN 0.860000 WHEN 'MEDIUM' THEN 0.720000 WHEN 'MEDIUM_HIGH' THEN 0.540000 ELSE 0.500000 END
FROM strategy s
WHERE s.strategy_code BETWEEN 'ST2026001' AND 'ST2026010'
ON DUPLICATE KEY UPDATE
    annual_return = VALUES(annual_return),
    annual_volatility = VALUES(annual_volatility),
    max_drawdown = VALUES(max_drawdown),
    sharpe_ratio = VALUES(sharpe_ratio),
    sortino_ratio = VALUES(sortino_ratio),
    calmar_ratio = VALUES(calmar_ratio);
