ALTER TABLE portfolio_product
    MODIFY COLUMN strategy_id BIGINT NULL;

ALTER TABLE portfolio_product
    ADD COLUMN strategy_version INT DEFAULT NULL AFTER strategy_id,
    ADD COLUMN target_return DECIMAL(10, 6) DEFAULT NULL AFTER risk_level,
    ADD COLUMN investment_horizon VARCHAR(64) DEFAULT NULL AFTER target_return,
    ADD COLUMN min_holding_days INT DEFAULT NULL AFTER investment_horizon,
    ADD COLUMN suitable_customer VARCHAR(255) DEFAULT NULL AFTER min_holding_days,
    ADD COLUMN product_tags VARCHAR(255) DEFAULT NULL AFTER suitable_customer,
    ADD COLUMN product_summary VARCHAR(500) DEFAULT NULL AFTER product_tags,
    ADD COLUMN version INT NOT NULL DEFAULT 1 AFTER status,
    ADD COLUMN current_scale DECIMAL(20, 6) DEFAULT NULL AFTER version,
    ADD COLUMN scale_limit DECIMAL(20, 6) DEFAULT NULL AFTER current_scale,
    ADD COLUMN creator_id BIGINT DEFAULT NULL AFTER scale_limit,
    ADD COLUMN creator_name VARCHAR(64) DEFAULT NULL AFTER creator_id,
    ADD COLUMN listed_time DATETIME DEFAULT NULL AFTER updated_at,
    ADD COLUMN terminated_time DATETIME DEFAULT NULL AFTER listed_time;

ALTER TABLE portfolio_product_rule
    ADD COLUMN min_redeem_share DECIMAL(20, 6) DEFAULT NULL AFTER min_redeem_amount,
    ADD COLUMN min_additional_amount DECIMAL(20, 6) DEFAULT NULL AFTER min_append_amount,
    ADD COLUMN buy_fee_rate DECIMAL(10, 6) DEFAULT NULL AFTER min_redeem_share,
    ADD COLUMN redeem_fee_rate DECIMAL(10, 6) DEFAULT NULL AFTER buy_fee_rate,
    ADD COLUMN advisory_fee_rate DECIMAL(10, 6) DEFAULT NULL AFTER redeem_fee_rate,
    ADD COLUMN management_fee_rate DECIMAL(10, 6) DEFAULT NULL AFTER advisory_fee_rate,
    ADD COLUMN performance_fee_rule VARCHAR(500) DEFAULT NULL AFTER management_fee_rate,
    ADD COLUMN settlement_days INT DEFAULT NULL AFTER performance_fee_rule,
    ADD COLUMN buy_confirm_days INT DEFAULT NULL AFTER settlement_days,
    ADD COLUMN redeem_confirm_days INT DEFAULT NULL AFTER buy_confirm_days,
    ADD COLUMN allow_partial_redeem TINYINT NOT NULL DEFAULT 1 AFTER redeem_confirm_days,
    ADD COLUMN allow_full_redeem TINYINT NOT NULL DEFAULT 1 AFTER allow_partial_redeem;

ALTER TABLE product_approval
    ADD COLUMN product_version INT DEFAULT 1 AFTER product_id,
    ADD COLUMN audit_no VARCHAR(64) DEFAULT NULL AFTER product_version,
    ADD COLUMN submitter_name VARCHAR(64) DEFAULT NULL AFTER submitter_id,
    ADD COLUMN auditor_id BIGINT DEFAULT NULL AFTER approver_id,
    ADD COLUMN auditor_name VARCHAR(64) DEFAULT NULL AFTER auditor_id,
    ADD COLUMN audit_result VARCHAR(64) DEFAULT NULL AFTER opinion,
    ADD UNIQUE KEY uk_product_approval_audit_no (audit_no);

ALTER TABLE portfolio_product_disclosure
    ADD COLUMN disclosure_no VARCHAR(64) DEFAULT NULL AFTER product_id,
    ADD COLUMN summary VARCHAR(500) DEFAULT NULL AFTER disclosure_type,
    ADD COLUMN effective_date DATE DEFAULT NULL AFTER publish_time,
    ADD COLUMN creator_name VARCHAR(64) DEFAULT NULL AFTER effective_date;

CREATE TABLE IF NOT EXISTS portfolio_product_asset_allocation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    asset_type VARCHAR(64) NOT NULL,
    target_ratio DECIMAL(10, 6) NOT NULL DEFAULT 0,
    lower_limit DECIMAL(10, 6) DEFAULT NULL,
    upper_limit DECIMAL(10, 6) DEFAULT NULL,
    sort_no INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_product_asset_allocation (product_id, asset_type),
    CONSTRAINT fk_product_asset_allocation_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS portfolio_product_version (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    version INT NOT NULL DEFAULT 1,
    strategy_snapshot JSON DEFAULT NULL,
    product_snapshot JSON DEFAULT NULL,
    fund_snapshot JSON DEFAULT NULL,
    rule_snapshot JSON DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_by VARCHAR(64) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_product_version_snapshot (product_id, version, status),
    CONSTRAINT fk_product_version_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS portfolio_product_risk_metric (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    calculation_date DATE NOT NULL,
    annual_return DECIMAL(10, 6) DEFAULT NULL,
    annual_volatility DECIMAL(10, 6) DEFAULT NULL,
    max_drawdown DECIMAL(10, 6) DEFAULT NULL,
    sharpe_ratio DECIMAL(10, 6) DEFAULT NULL,
    sortino_ratio DECIMAL(10, 6) DEFAULT NULL,
    calmar_ratio DECIMAL(10, 6) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_product_risk_metric (product_id, calculation_date),
    CONSTRAINT fk_product_risk_metric_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO portfolio_product (
    product_code, product_name, strategy_id, strategy_version, risk_level, target_return,
    investment_horizon, min_holding_days, suitable_customer, product_tags, product_summary,
    invest_period, product_type, description, status, version, current_scale, scale_limit,
    creator_name, listed_time
)
SELECT seed.product_code,
       seed.product_name,
       s.id,
       s.version,
       seed.risk_level,
       seed.target_return,
       seed.investment_horizon,
       seed.min_holding_days,
       seed.suitable_customer,
       seed.product_tags,
       seed.product_summary,
       seed.invest_period,
       seed.product_type,
       seed.description,
       seed.status,
       seed.version,
       seed.current_scale,
       seed.scale_limit,
       '产品运营部',
       CASE WHEN seed.status = 'LISTED' THEN TIMESTAMP('2026-06-01 09:30:00') ELSE NULL END
FROM (
    SELECT 'RA2026001' product_code, '稳健增利精选组合' product_name, 'ST2026001' strategy_code, 'MEDIUM_LOW' risk_level, 0.058000 target_return, '一年以上' investment_horizon, 7 min_holding_days, '稳健型及以上客户' suitable_customer, '稳健增利,低波动,长期配置' product_tags, '以固收和低波动权益资产为核心的稳健组合。' product_summary, 'MID' invest_period, 'STRATEGY_PRODUCT' product_type, '适合追求稳健收益和较低回撤的客户。' description, 'LISTED' status, 1 version, 128500000.000000 current_scale, 300000000.000000 scale_limit UNION ALL
    SELECT 'RA2026002', '核心资产均衡组合', 'ST2026002', 'MEDIUM', 0.072000, '一年以上', 14, '平衡型及以上客户', '核心资产,均衡配置,多资产', '权益、固收和现金类资产均衡配置。', 'LONG', 'ASSET_ALLOCATION_PRODUCT', '围绕核心宽基、红利和债券资产构建长期配置。', 'LISTED', 1, 165300000.000000, 360000000.000000 UNION ALL
    SELECT 'RA2026003', '成长进取科技组合', 'ST2026003', 'MEDIUM_HIGH', 0.098000, '三年以上', 30, '成长型及以上客户', '科技成长,进取配置,高弹性', '提升科技成长资产占比并控制组合回撤。', 'LONG', 'STRATEGY_PRODUCT', '适合具备较高风险承受能力的长期客户。', 'LISTED', 1, 98500000.000000, 250000000.000000 UNION ALL
    SELECT 'RA2026004', '低波动债券增强组合', 'ST2026004', 'LOW', 0.042000, '六个月以上', 7, '保守型及以上客户', '低波动,固收增强,现金管理', '以债券基金和货币基金构建低波动配置。', 'MID', 'ASSET_ALLOCATION_PRODUCT', '追求较低波动下的稳健票息和增强收益。', 'LISTED', 1, 142000000.000000, 320000000.000000 UNION ALL
    SELECT 'RA2026005', '红利价值长期组合', 'ST2026009', 'MEDIUM', 0.078000, '一年以上', 30, '平衡型及以上客户', '红利价值,长期配置,质量风格', '偏重红利、价值和质量风格基金。', 'LONG', 'FOF_PRODUCT', '适合希望长期分享企业分红和价值回归的客户。', 'LISTED', 1, 116800000.000000, 260000000.000000 UNION ALL
    SELECT 'RA2026006', '全球视野进取组合', 'ST2026010', 'HIGH', 0.120000, '三年以上', 60, '进取型客户', '全球配置,海外资产,进取', '覆盖海外权益、商品和多元资产。', 'LONG', 'FOF_PRODUCT', '适合愿意承担较高波动并追求全球资产弹性的客户。', 'LISTED', 1, 72400000.000000, 200000000.000000 UNION ALL
    SELECT 'RA2026007', '养老目标稳健组合', 'ST2026005', 'MEDIUM_LOW', 0.060000, '三年以上', 30, '稳健型及以上客户', '养老目标,稳健配置,长期持有', '围绕长期养老目标进行多资产稳健配置。', 'LONG', 'ASSET_ALLOCATION_PRODUCT', '强调分散、流动性和回撤控制。', 'LISTED', 1, 189400000.000000, 400000000.000000 UNION ALL
    SELECT 'RA2026008', '多资产稳健增值组合', 'ST2026006', 'MEDIUM', 0.062000, '一年以上', 14, '平衡型及以上客户', '多资产,稳健增值,精选基金', '精选多类资产基金形成稳健增值组合。', 'LONG', 'FOF_PRODUCT', '兼顾收益弹性和回撤预算。', 'LISTED', 1, 134600000.000000, 300000000.000000 UNION ALL
    SELECT 'RA2026009', '科技创新优选组合', 'ST2026008', 'MEDIUM_HIGH', 0.105000, '三年以上', 45, '成长型及以上客户', '科技创新,成长精选,行业分散', '关注科技创新和高端制造主题。', 'LONG', 'FOF_PRODUCT', '适合长期成长配置并能接受阶段波动的客户。', 'LISTED', 1, 86200000.000000, 230000000.000000 UNION ALL
    SELECT 'RA2026010', '现金管理增强组合', 'ST2026004', 'LOW', 0.036000, '三个月以上', 1, '保守型及以上客户', '现金管理,短债,流动性', '以货币和短债资产构建流动性管理组合。', 'SHORT', 'ASSET_ALLOCATION_PRODUCT', '适合短期闲置资金和稳健现金管理需求。', 'LISTED', 1, 221500000.000000, 500000000.000000 UNION ALL
    SELECT 'RA2026011', '消费升级精选组合', 'ST2026007', 'MEDIUM_HIGH', 0.092000, '三年以上', 30, '成长型及以上客户', '消费升级,权益优选,主题配置', '围绕消费升级和核心权益资产配置。', 'LONG', 'STRATEGY_PRODUCT', '草稿产品，待完善披露后提交审核。', 'DRAFT', 1, 0.000000, 200000000.000000 UNION ALL
    SELECT 'RA2026012', '医疗健康成长组合', 'ST2026008', 'MEDIUM_HIGH', 0.100000, '三年以上', 30, '成长型及以上客户', '医疗健康,长期成长,行业精选', '精选医疗健康与长期成长风格基金。', 'LONG', 'FOF_PRODUCT', '草稿产品，仍在补充交易规则。', 'DRAFT', 1, 0.000000, 200000000.000000 UNION ALL
    SELECT 'RA2026013', '核心宽基配置组合', 'ST2026002', 'MEDIUM', 0.070000, '一年以上', 14, '平衡型及以上客户', '核心宽基,待审核,均衡配置', '以核心宽基和固收资产构建配置组合。', 'LONG', 'STRATEGY_PRODUCT', '已提交审核，等待投委会复核。', 'UNDER_REVIEW', 1, 0.000000, 260000000.000000 UNION ALL
    SELECT 'RA2026014', '固收优选增强组合', 'ST2026004', 'MEDIUM_LOW', 0.050000, '六个月以上', 7, '稳健型及以上客户', '固收优选,增强收益,已驳回', '以固收资产为主，少量配置权益增强收益。', 'MID', 'ASSET_ALLOCATION_PRODUCT', '审核驳回，需补充风险揭示材料。', 'REJECTED', 1, 0.000000, 220000000.000000 UNION ALL
    SELECT 'RA2026015', '红利低波配置组合', NULL, 'MEDIUM', 0.068000, '一年以上', 14, '平衡型及以上客户', '自主配置,红利低波,暂停', '投顾自主配置的红利低波组合。', 'LONG', 'CUSTOM_PRODUCT', '自主创建产品，当前暂停新客户购买。', 'SUSPENDED', 1, 73400000.000000, 180000000.000000
) seed
LEFT JOIN strategy s ON s.strategy_code = seed.strategy_code
ON DUPLICATE KEY UPDATE
    product_name = VALUES(product_name),
    strategy_id = VALUES(strategy_id),
    strategy_version = VALUES(strategy_version),
    risk_level = VALUES(risk_level),
    target_return = VALUES(target_return),
    investment_horizon = VALUES(investment_horizon),
    min_holding_days = VALUES(min_holding_days),
    suitable_customer = VALUES(suitable_customer),
    product_tags = VALUES(product_tags),
    product_summary = VALUES(product_summary),
    invest_period = VALUES(invest_period),
    product_type = VALUES(product_type),
    description = VALUES(description),
    status = VALUES(status),
    version = VALUES(version),
    current_scale = VALUES(current_scale),
    scale_limit = VALUES(scale_limit),
    creator_name = VALUES(creator_name),
    listed_time = VALUES(listed_time),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM portfolio_holding
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code BETWEEN 'RA2026001' AND 'RA2026015');

INSERT INTO portfolio_holding (product_id, fund_id, target_weight, min_weight, max_weight, sort_no)
WITH product_rows AS (
    SELECT id AS product_id, ROW_NUMBER() OVER (ORDER BY product_code) AS rn
    FROM portfolio_product
    WHERE product_code BETWEEN 'RA2026001' AND 'RA2026015'
),
fund_rows AS (
    SELECT id AS fund_id, ROW_NUMBER() OVER (ORDER BY id) AS rn
    FROM fund
    WHERE status = 1
),
slot_rows AS (
    SELECT 1 slot_no, 0.250000 target_weight UNION ALL
    SELECT 2, 0.250000 UNION ALL
    SELECT 3, 0.250000 UNION ALL
    SELECT 4, 0.250000
)
SELECT p.product_id,
       f.fund_id,
       s.target_weight,
       0.150000,
       0.350000,
       s.slot_no
FROM product_rows p
JOIN slot_rows s
JOIN fund_rows f ON f.rn = 1 + MOD((p.rn - 1) * 4 + s.slot_no - 1, (SELECT COUNT(*) FROM fund_rows));

DELETE FROM portfolio_product_asset_allocation
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code BETWEEN 'RA2026001' AND 'RA2026015');

INSERT INTO portfolio_product_asset_allocation (product_id, asset_type, target_ratio, lower_limit, upper_limit, sort_no)
SELECT p.id,
       a.asset_type,
       a.target_ratio,
       GREATEST(a.target_ratio - 0.100000, 0.000000),
       LEAST(a.target_ratio + 0.100000, 1.000000),
       a.sort_no
FROM portfolio_product p
JOIN (
    SELECT 'LOW' risk_level, 'EQUITY' asset_type, 0.150000 target_ratio, 1 sort_no UNION ALL
    SELECT 'LOW', 'FIXED_INCOME', 0.650000, 2 UNION ALL
    SELECT 'LOW', 'MONEY_MARKET', 0.200000, 3 UNION ALL
    SELECT 'MEDIUM_LOW', 'EQUITY', 0.300000, 1 UNION ALL
    SELECT 'MEDIUM_LOW', 'FIXED_INCOME', 0.500000, 2 UNION ALL
    SELECT 'MEDIUM_LOW', 'MONEY_MARKET', 0.200000, 3 UNION ALL
    SELECT 'MEDIUM', 'EQUITY', 0.450000, 1 UNION ALL
    SELECT 'MEDIUM', 'FIXED_INCOME', 0.400000, 2 UNION ALL
    SELECT 'MEDIUM', 'MONEY_MARKET', 0.150000, 3 UNION ALL
    SELECT 'MEDIUM_HIGH', 'EQUITY', 0.600000, 1 UNION ALL
    SELECT 'MEDIUM_HIGH', 'FIXED_INCOME', 0.250000, 2 UNION ALL
    SELECT 'MEDIUM_HIGH', 'MONEY_MARKET', 0.150000, 3 UNION ALL
    SELECT 'HIGH', 'EQUITY', 0.700000, 1 UNION ALL
    SELECT 'HIGH', 'FIXED_INCOME', 0.150000, 2 UNION ALL
    SELECT 'HIGH', 'MONEY_MARKET', 0.150000, 3
) a ON a.risk_level = p.risk_level
WHERE p.product_code BETWEEN 'RA2026001' AND 'RA2026015';

INSERT INTO portfolio_product_rule (
    product_id, min_buy_amount, min_append_amount, min_additional_amount, min_redeem_amount, min_redeem_share,
    lock_period_days, buy_fee_rate, redeem_fee_rate, advisory_fee_rate, management_fee_rate,
    performance_fee_rule, settlement_days, buy_confirm_days, redeem_confirm_days,
    allow_partial_redeem, allow_full_redeem, fee_rule, redeem_rule, status
)
SELECT p.id,
       CASE WHEN p.risk_level = 'LOW' THEN 500.000000 ELSE 1000.000000 END,
       500.000000,
       500.000000,
       500.000000,
       100.000000,
       COALESCE(p.min_holding_days, 7),
       CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 0.008000 ELSE 0.004000 END,
       0.005000,
       0.006000,
       0.003000,
       '业绩报酬暂不收取，后续以披露文件为准。',
       2,
       1,
       2,
       1,
       1,
       '申购费率按产品风险等级分层展示，最终以交易确认结果为准。',
       '赎回预计 T+2 确认，实际到账以交易处理结果为准。',
       'ACTIVE'
FROM portfolio_product p
WHERE p.product_code BETWEEN 'RA2026001' AND 'RA2026015'
ON DUPLICATE KEY UPDATE
    min_buy_amount = VALUES(min_buy_amount),
    min_append_amount = VALUES(min_append_amount),
    min_additional_amount = VALUES(min_additional_amount),
    min_redeem_amount = VALUES(min_redeem_amount),
    min_redeem_share = VALUES(min_redeem_share),
    lock_period_days = VALUES(lock_period_days),
    buy_fee_rate = VALUES(buy_fee_rate),
    redeem_fee_rate = VALUES(redeem_fee_rate),
    advisory_fee_rate = VALUES(advisory_fee_rate),
    management_fee_rate = VALUES(management_fee_rate),
    performance_fee_rule = VALUES(performance_fee_rule),
    settlement_days = VALUES(settlement_days),
    buy_confirm_days = VALUES(buy_confirm_days),
    redeem_confirm_days = VALUES(redeem_confirm_days),
    allow_partial_redeem = VALUES(allow_partial_redeem),
    allow_full_redeem = VALUES(allow_full_redeem),
    fee_rule = VALUES(fee_rule),
    redeem_rule = VALUES(redeem_rule),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM product_performance
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code BETWEEN 'RA2026001' AND 'RA2026015');

INSERT INTO product_performance (product_id, performance_date, nav, daily_return, cumulative_return)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 179
)
SELECT p.id,
       DATE_SUB('2026-06-13', INTERVAL (179 - seq.n) DAY),
       ROUND(1.000000 + seq.n * CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 0.001050 ELSE 0.000650 END
             - CASE WHEN MOD(seq.n + p.id, 29) = 0 THEN 0.012000 ELSE 0 END, 6),
       ROUND(CASE WHEN MOD(seq.n + p.id, 29) = 0 THEN -0.006000 ELSE
             CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 0.001050 ELSE 0.000650 END END, 6),
       ROUND(seq.n * CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 0.001050 ELSE 0.000650 END
             - FLOOR(seq.n / 29) * 0.006000, 6)
FROM portfolio_product p
JOIN seq
WHERE p.product_code BETWEEN 'RA2026001' AND 'RA2026015';

INSERT INTO portfolio_product_risk_metric (
    product_id, calculation_date, annual_return, annual_volatility, max_drawdown,
    sharpe_ratio, sortino_ratio, calmar_ratio
)
SELECT p.id,
       DATE('2026-06-13'),
       CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 0.112000 ELSE 0.068000 END,
       CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 0.168000 WHEN p.risk_level = 'LOW' THEN 0.038000 ELSE 0.092000 END,
       CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN -0.128000 WHEN p.risk_level = 'LOW' THEN -0.025000 ELSE -0.066000 END,
       CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 0.760000 ELSE 0.840000 END,
       CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 0.930000 ELSE 1.020000 END,
       CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 0.880000 ELSE 1.120000 END
FROM portfolio_product p
WHERE p.product_code BETWEEN 'RA2026001' AND 'RA2026015'
ON DUPLICATE KEY UPDATE
    annual_return = VALUES(annual_return),
    annual_volatility = VALUES(annual_volatility),
    max_drawdown = VALUES(max_drawdown),
    sharpe_ratio = VALUES(sharpe_ratio),
    sortino_ratio = VALUES(sortino_ratio),
    calmar_ratio = VALUES(calmar_ratio),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM portfolio_product_disclosure
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code BETWEEN 'RA2026001' AND 'RA2026015');

INSERT INTO portfolio_product_disclosure (
    product_id, disclosure_no, title, disclosure_type, summary, content,
    file_url, publish_time, effective_date, creator_name, status
)
SELECT p.id,
       CONCAT('DISC', p.product_code, t.seq_no),
       CONCAT(p.product_name, t.title_suffix),
       t.disclosure_type,
       CONCAT(p.product_name, t.summary_suffix),
       CONCAT(p.product_name, t.content_suffix),
       NULL,
       TIMESTAMP('2026-06-12 10:00:00') + INTERVAL t.seq_no HOUR,
       DATE('2026-06-12'),
       '信息披露岗',
       'PUBLISHED'
FROM portfolio_product p
JOIN (
    SELECT 1 seq_no, '产品公告' title_suffix, 'ANNOUNCEMENT' disclosure_type, '已完成产品公告披露。' summary_suffix, '公告说明产品投资范围、风险等级和交易安排。' content_suffix UNION ALL
    SELECT 2, '月度报告', 'MONTHLY_REPORT', '披露月度运行情况。', '月度报告记录组合净值、持仓权重和风险指标变化。' UNION ALL
    SELECT 3, '季度报告', 'QUARTERLY_REPORT', '披露季度持仓和收益表现。', '季度报告说明大类资产配置、收益来源和后续关注事项。' UNION ALL
    SELECT 4, '风险提示', 'RISK_NOTICE', '披露适当性和市场波动风险。', '风险提示强调组合不保证收益，净值可能随市场波动。' UNION ALL
    SELECT 5, '持仓报告', 'POSITION_REPORT', '披露成分基金与资产配置。', '持仓报告展示成分基金权重、大类资产比例和配置说明。' UNION ALL
    SELECT 6, '调仓通知', 'REBALANCE_NOTICE', '披露组合调仓口径。', '调仓通知说明权重复核、调仓原因和预计影响。'
) t
WHERE p.product_code BETWEEN 'RA2026001' AND 'RA2026015';

DELETE FROM product_approval
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code BETWEEN 'RA2026001' AND 'RA2026015');

INSERT INTO product_approval (
    product_id, product_version, audit_no, approval_type, status, submitter_id, submitter_name,
    approver_id, auditor_id, auditor_name, opinion, audit_result, submitted_at, approved_at
)
WITH RECURSIVE seq(n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 20
),
product_rows AS (
    SELECT id AS product_id, ROW_NUMBER() OVER (ORDER BY product_code) AS rn
    FROM portfolio_product
    WHERE product_code BETWEEN 'RA2026001' AND 'RA2026015'
)
SELECT p.product_id,
       1,
       CONCAT('PA2026', LPAD(seq.n, 4, '0')),
       CASE WHEN seq.n > 15 THEN 'CHANGE' ELSE 'LISTING' END,
       CASE WHEN seq.n = 13 THEN 'PENDING' WHEN seq.n = 14 THEN 'REJECTED' ELSE 'APPROVED' END,
       1,
       '产品经理',
       CASE WHEN seq.n = 13 THEN NULL ELSE 2 END,
       CASE WHEN seq.n = 13 THEN NULL ELSE 2 END,
       CASE WHEN seq.n = 13 THEN NULL ELSE '产品审核员' END,
       CASE WHEN seq.n = 13 THEN '已提交，等待审核。' WHEN seq.n = 14 THEN '风险揭示材料不完整，驳回补充。' ELSE '材料完整，审核通过。' END,
       CASE WHEN seq.n = 13 THEN NULL WHEN seq.n = 14 THEN 'REJECTED' ELSE 'APPROVED' END,
       TIMESTAMP('2026-06-01 09:00:00') + INTERVAL seq.n HOUR,
       CASE WHEN seq.n = 13 THEN NULL ELSE TIMESTAMP('2026-06-01 10:00:00') + INTERVAL seq.n HOUR END
FROM seq
JOIN product_rows p ON p.rn = 1 + MOD(seq.n - 1, 15);

DELETE FROM portfolio_product_version
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code BETWEEN 'RA2026001' AND 'RA2026015');

INSERT INTO portfolio_product_version (
    product_id, version, strategy_snapshot, product_snapshot, fund_snapshot, rule_snapshot, status, created_by, created_at
)
SELECT p.id,
       1,
       JSON_OBJECT('strategyId', p.strategy_id, 'strategyVersion', p.strategy_version),
       JSON_OBJECT('productCode', p.product_code, 'productName', p.product_name, 'status', p.status, 'riskLevel', p.risk_level),
       JSON_OBJECT('holdingCount', (SELECT COUNT(*) FROM portfolio_holding h WHERE h.product_id = p.id)),
       JSON_OBJECT('hasRule', EXISTS (SELECT 1 FROM portfolio_product_rule r WHERE r.product_id = p.id)),
       CASE WHEN p.status IN ('LISTED','SUSPENDED') THEN 'APPROVED_SNAPSHOT' ELSE 'DRAFT_SNAPSHOT' END,
       '产品运营部',
       TIMESTAMP('2026-06-01 08:30:00')
FROM portfolio_product p
WHERE p.product_code BETWEEN 'RA2026001' AND 'RA2026015';
