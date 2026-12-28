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
       1,
       seed.current_scale,
       seed.scale_limit,
       '产品运营部',
       seed.listed_time
FROM (
    SELECT 'RA2026016' product_code, '稳健养老月度观察组合' product_name, 'ST2026005' strategy_code, 'MEDIUM_LOW' risk_level,
           0.061000 target_return, '三年以上' investment_horizon, 30 min_holding_days, '稳健型及以上客户' suitable_customer,
           '养老目标,审核中,稳健配置' product_tags, '围绕长期养老目标进行月度观察配置。' product_summary,
           'LONG' invest_period, 'ASSET_ALLOCATION_PRODUCT' product_type, '已提交审核，等待补充月度观察意见。' description,
           'UNDER_REVIEW' status, 0.000000 current_scale, 240000000.000000 scale_limit, NULL listed_time
    UNION ALL
    SELECT 'RA2026017', '全球多资产下架观察组合', 'ST2026010', 'HIGH',
           0.118000, '三年以上', 60, '进取型客户',
           '全球配置,下架观察,多资产', '全球资产配置产品，当前下架进行信息披露复核。',
           'LONG', 'FOF_PRODUCT', '已下架产品，保留历史净值、披露和审核记录。',
           'OFFLINE', 68400000.000000, 180000000.000000, TIMESTAMP('2026-06-02 09:30:00')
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
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code IN ('RA2026016', 'RA2026017'));

INSERT INTO portfolio_holding (product_id, fund_id, target_weight, min_weight, max_weight, sort_no)
WITH product_rows AS (
    SELECT id AS product_id, ROW_NUMBER() OVER (ORDER BY product_code) AS rn
    FROM portfolio_product
    WHERE product_code IN ('RA2026016', 'RA2026017')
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
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code IN ('RA2026016', 'RA2026017'));

INSERT INTO portfolio_product_asset_allocation (product_id, asset_type, target_ratio, lower_limit, upper_limit, sort_no)
SELECT p.id,
       a.asset_type,
       a.target_ratio,
       GREATEST(a.target_ratio - 0.100000, 0.000000),
       LEAST(a.target_ratio + 0.100000, 1.000000),
       a.sort_no
FROM portfolio_product p
JOIN (
    SELECT 'MEDIUM_LOW' risk_level, 'EQUITY' asset_type, 0.300000 target_ratio, 1 sort_no UNION ALL
    SELECT 'MEDIUM_LOW', 'FIXED_INCOME', 0.500000, 2 UNION ALL
    SELECT 'MEDIUM_LOW', 'MONEY_MARKET', 0.200000, 3 UNION ALL
    SELECT 'HIGH', 'EQUITY', 0.700000, 1 UNION ALL
    SELECT 'HIGH', 'FIXED_INCOME', 0.150000, 2 UNION ALL
    SELECT 'HIGH', 'MONEY_MARKET', 0.150000, 3
) a ON a.risk_level = p.risk_level
WHERE p.product_code IN ('RA2026016', 'RA2026017');

INSERT INTO portfolio_product_rule (
    product_id, min_buy_amount, min_append_amount, min_additional_amount, min_redeem_amount, min_redeem_share,
    lock_period_days, buy_fee_rate, redeem_fee_rate, advisory_fee_rate, management_fee_rate,
    performance_fee_rule, settlement_days, buy_confirm_days, redeem_confirm_days,
    allow_partial_redeem, allow_full_redeem, fee_rule, redeem_rule, status
)
SELECT p.id,
       1000.000000,
       500.000000,
       500.000000,
       500.000000,
       100.000000,
       COALESCE(p.min_holding_days, 30),
       CASE WHEN p.risk_level = 'HIGH' THEN 0.008000 ELSE 0.004000 END,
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
WHERE p.product_code IN ('RA2026016', 'RA2026017')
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
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code IN ('RA2026016', 'RA2026017'));

INSERT INTO product_performance (product_id, performance_date, nav, daily_return, cumulative_return)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 179
)
SELECT p.id,
       DATE_SUB('2026-06-13', INTERVAL (179 - seq.n) DAY),
       ROUND(1.000000 + seq.n * CASE WHEN p.risk_level = 'HIGH' THEN 0.001050 ELSE 0.000650 END
             - CASE WHEN MOD(seq.n + p.id, 29) = 0 THEN 0.012000 ELSE 0 END, 6),
       ROUND(CASE WHEN MOD(seq.n + p.id, 29) = 0 THEN -0.006000 ELSE
             CASE WHEN p.risk_level = 'HIGH' THEN 0.001050 ELSE 0.000650 END END, 6),
       ROUND(seq.n * CASE WHEN p.risk_level = 'HIGH' THEN 0.001050 ELSE 0.000650 END
             - FLOOR(seq.n / 29) * 0.006000, 6)
FROM portfolio_product p
JOIN seq
WHERE p.product_code IN ('RA2026016', 'RA2026017');

INSERT INTO portfolio_product_risk_metric (
    product_id, calculation_date, annual_return, annual_volatility, max_drawdown,
    sharpe_ratio, sortino_ratio, calmar_ratio
)
SELECT p.id,
       DATE('2026-06-13'),
       CASE WHEN p.risk_level = 'HIGH' THEN 0.112000 ELSE 0.068000 END,
       CASE WHEN p.risk_level = 'HIGH' THEN 0.168000 ELSE 0.092000 END,
       CASE WHEN p.risk_level = 'HIGH' THEN -0.128000 ELSE -0.066000 END,
       CASE WHEN p.risk_level = 'HIGH' THEN 0.760000 ELSE 0.840000 END,
       CASE WHEN p.risk_level = 'HIGH' THEN 0.930000 ELSE 1.020000 END,
       CASE WHEN p.risk_level = 'HIGH' THEN 0.880000 ELSE 1.120000 END
FROM portfolio_product p
WHERE p.product_code IN ('RA2026016', 'RA2026017')
ON DUPLICATE KEY UPDATE
    annual_return = VALUES(annual_return),
    annual_volatility = VALUES(annual_volatility),
    max_drawdown = VALUES(max_drawdown),
    sharpe_ratio = VALUES(sharpe_ratio),
    sortino_ratio = VALUES(sortino_ratio),
    calmar_ratio = VALUES(calmar_ratio),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM portfolio_product_disclosure
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code IN ('RA2026016', 'RA2026017'));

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
WHERE p.product_code IN ('RA2026016', 'RA2026017');

DELETE FROM product_approval
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code IN ('RA2026016', 'RA2026017'));

INSERT INTO product_approval (
    product_id, product_version, audit_no, approval_type, status, submitter_id, submitter_name,
    approver_id, auditor_id, auditor_name, opinion, audit_result, submitted_at, approved_at
)
SELECT p.id,
       1,
       CONCAT('PA', p.product_code, a.seq_no),
       a.approval_type,
       a.status,
       1,
       '产品经理',
       CASE WHEN a.status = 'PENDING' THEN NULL ELSE 2 END,
       CASE WHEN a.status = 'PENDING' THEN NULL ELSE 2 END,
       CASE WHEN a.status = 'PENDING' THEN NULL ELSE '产品审核员' END,
       a.opinion,
       CASE WHEN a.status = 'PENDING' THEN NULL ELSE a.status END,
       TIMESTAMP('2026-06-03 09:00:00') + INTERVAL a.seq_no HOUR,
       CASE WHEN a.status = 'PENDING' THEN NULL ELSE TIMESTAMP('2026-06-03 10:00:00') + INTERVAL a.seq_no HOUR END
FROM portfolio_product p
JOIN (
    SELECT 1 seq_no, 'LISTING' approval_type, 'PENDING' status, '已提交审核，等待复核。' opinion UNION ALL
    SELECT 2, 'CHANGE', 'APPROVED', '历史版本材料完整，审核通过。'
) a
WHERE p.product_code IN ('RA2026016', 'RA2026017');

DELETE FROM portfolio_product_version
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code IN ('RA2026016', 'RA2026017'));

INSERT INTO portfolio_product_version (
    product_id, version, strategy_snapshot, product_snapshot, fund_snapshot, rule_snapshot, status, created_by, created_at
)
SELECT p.id,
       1,
       JSON_OBJECT('strategyId', p.strategy_id, 'strategyVersion', p.strategy_version),
       JSON_OBJECT('productCode', p.product_code, 'productName', p.product_name, 'status', p.status, 'riskLevel', p.risk_level),
       JSON_OBJECT('holdingCount', (SELECT COUNT(*) FROM portfolio_holding h WHERE h.product_id = p.id)),
       JSON_OBJECT('hasRule', EXISTS (SELECT 1 FROM portfolio_product_rule r WHERE r.product_id = p.id)),
       CASE WHEN p.status IN ('LISTED','SUSPENDED','OFFLINE') THEN 'APPROVED_SNAPSHOT' ELSE 'DRAFT_SNAPSHOT' END,
       '产品运营部',
       TIMESTAMP('2026-06-03 08:30:00')
FROM portfolio_product p
WHERE p.product_code IN ('RA2026016', 'RA2026017');
