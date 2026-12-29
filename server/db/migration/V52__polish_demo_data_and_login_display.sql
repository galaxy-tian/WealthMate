-- Polish visible demo data for TASK4.
-- Idempotent: fixed business keys, account ids, product codes, and natural unique keys are updated in place.

UPDATE customer
SET customer_name = '张明远',
    risk_level = 'MEDIUM',
    updated_at = CURRENT_TIMESTAMP
WHERE id = 1 OR customer_no = 'CUST20260001';

UPDATE wealth_account
SET customer_name = '张明远',
    customer_no = 'CUST20260001',
    updated_at = CURRENT_TIMESTAMP
WHERE customer_id = 1
  AND account_no NOT LIKE 'E2E\_%'
  AND account_no NOT LIKE 'DEMO\_%'
  AND account_no NOT LIKE 'TEST\_%';

UPDATE portfolio_product
SET product_name = CASE product_code
        WHEN 'RA2026001' THEN '稳健配置精选组合'
        WHEN 'RA2026002' THEN '核心资产均衡组合'
        WHEN 'RA2026003' THEN '成长进取科技组合'
        WHEN 'RA2026004' THEN '低波动债券增强组合'
        WHEN 'RA2026005' THEN '红利价值长期组合'
        WHEN 'RA2026006' THEN '全球视野进取组合'
        WHEN 'RA2026007' THEN '养老目标稳健组合'
        WHEN 'RA2026008' THEN '多资产稳健增值组合'
        WHEN 'RA2026009' THEN '科技创新优选组合'
        WHEN 'RA2026010' THEN '现金管理增强组合'
        ELSE product_name
    END,
    risk_level = CASE product_code
        WHEN 'RA2026001' THEN 'MEDIUM_LOW'
        WHEN 'RA2026002' THEN 'MEDIUM'
        WHEN 'RA2026003' THEN 'MEDIUM_HIGH'
        WHEN 'RA2026004' THEN 'LOW'
        WHEN 'RA2026005' THEN 'MEDIUM'
        WHEN 'RA2026006' THEN 'HIGH'
        WHEN 'RA2026007' THEN 'MEDIUM_LOW'
        WHEN 'RA2026008' THEN 'MEDIUM'
        WHEN 'RA2026009' THEN 'MEDIUM_HIGH'
        WHEN 'RA2026010' THEN 'LOW'
        ELSE risk_level
    END,
    target_return = CASE product_code
        WHEN 'RA2026001' THEN 0.048200
        WHEN 'RA2026002' THEN 0.087600
        WHEN 'RA2026003' THEN 0.130500
        WHEN 'RA2026004' THEN 0.032600
        WHEN 'RA2026005' THEN 0.079800
        WHEN 'RA2026006' THEN 0.116400
        WHEN 'RA2026007' THEN 0.060200
        WHEN 'RA2026008' THEN 0.069500
        WHEN 'RA2026009' THEN 0.120800
        WHEN 'RA2026010' THEN 0.028800
        ELSE target_return
    END,
    product_type = CASE
        WHEN product_code IN ('RA2026004', 'RA2026007', 'RA2026010') THEN 'ASSET_ALLOCATION_PRODUCT'
        WHEN product_code IN ('RA2026005', 'RA2026006', 'RA2026008', 'RA2026009') THEN 'FOF_PRODUCT'
        ELSE 'STRATEGY_PRODUCT'
    END,
    product_summary = CASE product_code
        WHEN 'RA2026001' THEN '以固收、红利和低波动权益资产构建稳健配置。'
        WHEN 'RA2026002' THEN '围绕核心宽基、红利和债券基金进行均衡配置。'
        WHEN 'RA2026003' THEN '提高科技成长资产占比，并用债券资产控制回撤。'
        WHEN 'RA2026004' THEN '以短债和货币基金为底仓，追求低波动增强收益。'
        WHEN 'RA2026005' THEN '精选红利、价值和质量风格基金，适合长期配置。'
        WHEN 'RA2026006' THEN '覆盖海外权益、商品和多元资产，追求全球资产弹性。'
        WHEN 'RA2026007' THEN '面向养老目标的长期多资产稳健配置。'
        WHEN 'RA2026008' THEN '通过多类资产分散配置获得稳健增值。'
        WHEN 'RA2026009' THEN '关注科技创新和高端制造主题的成长组合。'
        WHEN 'RA2026010' THEN '适合短期闲置资金的现金管理增强方案。'
        ELSE product_summary
    END,
    description = CASE product_code
        WHEN 'RA2026001' THEN '适合稳健型及以上客户，重点控制波动和回撤。'
        WHEN 'RA2026002' THEN '适合平衡型及以上客户，兼顾收益弹性与风险预算。'
        WHEN 'RA2026003' THEN '适合成长型客户，阶段波动较高，建议长期持有。'
        WHEN 'RA2026004' THEN '适合保守型及以上客户，注重流动性和票息收益。'
        WHEN 'RA2026005' THEN '适合希望长期分享红利价值风格的客户。'
        WHEN 'RA2026006' THEN '适合进取型客户，需接受海外资产波动。'
        WHEN 'RA2026007' THEN '适合长期养老规划客户，强调分散和回撤控制。'
        WHEN 'RA2026008' THEN '适合平衡型及以上客户，强调多资产稳健增值。'
        WHEN 'RA2026009' THEN '适合成长型及以上客户，行业弹性和波动均较高。'
        WHEN 'RA2026010' THEN '适合现金管理需求，风险等级较低。'
        ELSE description
    END,
    status = 'LISTED',
    updated_at = CURRENT_TIMESTAMP
WHERE product_code IN (
    'RA2026001','RA2026002','RA2026003','RA2026004','RA2026005',
    'RA2026006','RA2026007','RA2026008','RA2026009','RA2026010'
);

UPDATE portfolio_product
SET product_name = '进取成长先锋组合',
    risk_level = 'HIGH',
    target_return = 0.135000,
    product_type = 'STRATEGY_PRODUCT',
    product_summary = '以高成长权益基金为核心，结合多资产工具控制极端波动。',
    description = '适合进取型客户，收益弹性较高，最大回撤预算也更高。',
    status = 'LISTED',
    updated_at = CURRENT_TIMESTAMP
WHERE id = 450;

DELETE FROM product_performance
WHERE product_id IN (
    SELECT id
    FROM portfolio_product
    WHERE status = 'LISTED'
      AND product_code NOT LIKE 'E2E\_%'
      AND product_code NOT LIKE 'DEMO\_%'
      AND product_code NOT LIKE 'TEST\_%'
)
  AND performance_date BETWEEN '2025-06-23' AND '2026-06-23';

INSERT INTO product_performance (product_id, performance_date, nav, daily_return, cumulative_return)
WITH RECURSIVE seq(n) AS (
    SELECT CAST(0 AS BIGINT)
    UNION ALL
    SELECT n + CAST(1 AS BIGINT) FROM seq WHERE n < 365
),
products AS (
    SELECT id AS product_id,
           product_code,
           risk_level,
           ROW_NUMBER() OVER (ORDER BY CASE WHEN id = 450 THEN 99 ELSE 1 END, product_code, id) AS rn
    FROM portfolio_product
    WHERE status = 'LISTED'
      AND product_code NOT LIKE 'E2E\_%'
      AND product_code NOT LIKE 'DEMO\_%'
      AND product_code NOT LIKE 'TEST\_%'
),
navs AS (
    SELECT p.product_id,
           CAST(DATE '2026-06-23' - ((365 - seq.n) * INTERVAL '1 day') AS DATE) AS performance_date,
           ROUND(1.000000
               + seq.n * CASE
                    WHEN p.risk_level = 'LOW' THEN 0.000090
                    WHEN p.risk_level = 'MEDIUM_LOW' THEN 0.000140
                    WHEN p.risk_level = 'MEDIUM' THEN 0.000220
                    WHEN p.risk_level = 'MEDIUM_HIGH' THEN 0.000310
                    ELSE 0.000360
                 END
               + MOD(seq.n + p.rn, 17) * 0.000080
               - CASE
                    WHEN seq.n > 30 AND MOD(seq.n + p.rn, 67) = 0 THEN
                        CASE
                            WHEN p.risk_level = 'LOW' THEN 0.012000
                            WHEN p.risk_level = 'MEDIUM_LOW' THEN 0.024000
                            WHEN p.risk_level = 'MEDIUM' THEN 0.044000
                            WHEN p.risk_level = 'MEDIUM_HIGH' THEN 0.082000
                            ELSE 0.108000
                        END
                    ELSE 0
                 END, 6) AS nav,
           ROUND(CASE
                    WHEN seq.n = 0 THEN 0.000000
                    WHEN seq.n > 30 AND MOD(seq.n + p.rn, 67) = 0 THEN
                        -CASE
                            WHEN p.risk_level = 'LOW' THEN 0.004000
                            WHEN p.risk_level = 'MEDIUM_LOW' THEN 0.007500
                            WHEN p.risk_level = 'MEDIUM' THEN 0.012000
                            WHEN p.risk_level = 'MEDIUM_HIGH' THEN 0.022000
                            ELSE 0.030000
                        END
                    ELSE CASE
                            WHEN p.risk_level = 'LOW' THEN 0.000090
                            WHEN p.risk_level = 'MEDIUM_LOW' THEN 0.000140
                            WHEN p.risk_level = 'MEDIUM' THEN 0.000220
                            WHEN p.risk_level = 'MEDIUM_HIGH' THEN 0.000310
                            ELSE 0.000360
                         END
                 END, 6) AS daily_return
    FROM products p
    CROSS JOIN seq
)
SELECT product_id,
       performance_date,
       nav,
       daily_return,
       ROUND(nav - 1.000000, 6) AS cumulative_return
FROM navs;

DELETE FROM portfolio_product_risk_metric
WHERE product_id IN (
    SELECT id
    FROM portfolio_product
    WHERE status = 'LISTED'
      AND product_code NOT LIKE 'E2E\_%'
      AND product_code NOT LIKE 'DEMO\_%'
      AND product_code NOT LIKE 'TEST\_%'
)
  AND calculation_date = '2026-06-23';

INSERT INTO portfolio_product_risk_metric (
    product_id, calculation_date, annual_return, annual_volatility, max_drawdown,
    sharpe_ratio, sortino_ratio, calmar_ratio
)
SELECT id,
       '2026-06-23',
       CASE risk_level
           WHEN 'LOW' THEN 0.032600
           WHEN 'MEDIUM_LOW' THEN 0.054800
           WHEN 'MEDIUM' THEN 0.081600
           WHEN 'MEDIUM_HIGH' THEN 0.118500
           ELSE 0.139200
       END,
       CASE risk_level
           WHEN 'LOW' THEN 0.035000
           WHEN 'MEDIUM_LOW' THEN 0.062000
           WHEN 'MEDIUM' THEN 0.098000
           WHEN 'MEDIUM_HIGH' THEN 0.158000
           ELSE 0.205000
       END,
       CASE risk_level
           WHEN 'LOW' THEN -0.018000
           WHEN 'MEDIUM_LOW' THEN -0.038000
           WHEN 'MEDIUM' THEN -0.061000
           WHEN 'MEDIUM_HIGH' THEN -0.104000
           ELSE -0.132000
       END,
       CASE risk_level
           WHEN 'LOW' THEN 1.120000
           WHEN 'MEDIUM_LOW' THEN 1.030000
           WHEN 'MEDIUM' THEN 0.910000
           WHEN 'MEDIUM_HIGH' THEN 0.780000
           ELSE 0.690000
       END,
       CASE risk_level
           WHEN 'LOW' THEN 1.280000
           WHEN 'MEDIUM_LOW' THEN 1.160000
           WHEN 'MEDIUM' THEN 1.020000
           WHEN 'MEDIUM_HIGH' THEN 0.900000
           ELSE 0.810000
       END,
       CASE risk_level
           WHEN 'LOW' THEN 1.420000
           WHEN 'MEDIUM_LOW' THEN 1.210000
           WHEN 'MEDIUM' THEN 1.060000
           WHEN 'MEDIUM_HIGH' THEN 0.920000
           ELSE 0.840000
       END
FROM portfolio_product
WHERE status = 'LISTED'
  AND product_code NOT LIKE 'E2E\_%'
  AND product_code NOT LIKE 'DEMO\_%'
  AND product_code NOT LIKE 'TEST\_%';

DROP TABLE IF EXISTS v52_account_seed;
CREATE TEMPORARY TABLE v52_account_seed (
    account_id BIGINT PRIMARY KEY,
    customer_name VARCHAR(64) NOT NULL,
    total_asset DECIMAL(20, 6) NOT NULL,
    available_cash DECIMAL(20, 6) NOT NULL,
    frozen_amount DECIMAL(20, 6) NOT NULL,
    account_status VARCHAR(32) NOT NULL,
    holding_count INT NOT NULL,
    risk_level VARCHAR(32) NOT NULL
);

INSERT INTO v52_account_seed (account_id, customer_name, total_asset, available_cash, frozen_amount, account_status, holding_count, risk_level) VALUES
    (200, '李思涵', 73650.000000, 12840.000000, 900.000000, 'ACTIVE', 3, 'MEDIUM'),
    (199, '王启航', 128400.000000, 26420.000000, 0.000000, 'ACTIVE', 5, 'MEDIUM'),
    (198, '陈若琳', 48200.000000, 48200.000000, 0.000000, 'SUSPENDED', 0, 'LOW'),
    (197, '赵嘉宁', 216300.000000, 32150.000000, 5600.000000, 'ACTIVE', 7, 'MEDIUM_HIGH'),
    (196, '刘子昂', 358900.000000, 68400.000000, 10000.000000, 'ACTIVE', 5, 'HIGH'),
    (195, '周雨桐', 512000.000000, 92500.000000, 15000.000000, 'ACTIVE', 3, 'MEDIUM_HIGH'),
    (194, '黄景辰', 96800.000000, 18450.000000, 0.000000, 'ACTIVE', 1, 'MEDIUM_LOW'),
    (193, '孙语晨', 143600.000000, 22600.000000, 3600.000000, 'ACTIVE', 5, 'MEDIUM'),
    (192, '何嘉木', 268500.000000, 51500.000000, 0.000000, 'SUSPENDED', 0, 'MEDIUM_LOW'),
    (191, '林予安', 65300.000000, 14800.000000, 500.000000, 'ACTIVE', 1, 'LOW'),
    (190, '郑若曦', 182700.000000, 28200.000000, 4200.000000, 'ACTIVE', 7, 'MEDIUM_HIGH'),
    (189, '沈星禾', 429000.000000, 72000.000000, 12000.000000, 'ACTIVE', 5, 'HIGH'),
    (188, '顾南星', 58500.000000, 11700.000000, 0.000000, 'ACTIVE', 3, 'MEDIUM_LOW'),
    (187, '唐予宁', 765000.000000, 135000.000000, 25000.000000, 'ACTIVE', 7, 'HIGH'),
    (186, '陆景和', 124800.000000, 20800.000000, 3000.000000, 'ACTIVE', 1, 'MEDIUM'),
    (185, '宋知夏', 305600.000000, 48200.000000, 8500.000000, 'ACTIVE', 5, 'MEDIUM_HIGH'),
    (184, '许清越', 50200.000000, 50200.000000, 0.000000, 'SUSPENDED', 0, 'LOW'),
    (183, '程嘉树', 219600.000000, 36500.000000, 6000.000000, 'ACTIVE', 7, 'MEDIUM_HIGH'),
    (182, '罗晨曦', 88400.000000, 17600.000000, 1200.000000, 'ACTIVE', 3, 'MEDIUM'),
    (181, '姜若楠', 155300.000000, 28600.000000, 0.000000, 'ACTIVE', 5, 'MEDIUM');

UPDATE customer c
JOIN wealth_account wa ON wa.customer_id = c.id
JOIN v52_account_seed seed ON seed.account_id = wa.id
SET c.customer_name = seed.customer_name,
    c.risk_level = seed.risk_level,
    c.status = 'ACTIVE',
    c.updated_at = CURRENT_TIMESTAMP;

UPDATE wealth_account wa
JOIN v52_account_seed seed ON seed.account_id = wa.id
JOIN customer c ON c.id = wa.customer_id
SET wa.customer_name = seed.customer_name,
    wa.customer_no = c.customer_no,
    wa.available_cash = seed.available_cash,
    wa.frozen_amount = seed.frozen_amount,
    wa.total_asset = seed.total_asset,
    wa.status = seed.account_status,
    wa.updated_at = CURRENT_TIMESTAMP;

DELETE FROM wealth_account_asset
WHERE account_id IN (SELECT account_id FROM v52_account_seed)
  AND asset_date = '2026-06-23';

INSERT INTO wealth_account_asset (
    account_id, asset_date, total_asset, available_amount, frozen_amount,
    market_value, accumulated_income, daily_income
)
SELECT seed.account_id,
       '2026-06-23',
       seed.total_asset,
       seed.available_cash,
       seed.frozen_amount,
       seed.total_asset - seed.available_cash - seed.frozen_amount,
       ROUND((seed.total_asset - seed.available_cash - seed.frozen_amount) * (0.028000 + MOD(seed.account_id, 7) * 0.006000), 6),
       ROUND(36.000000 + MOD(seed.account_id, 11) * 8.500000, 6)
FROM v52_account_seed seed;

DROP TABLE IF EXISTS v52_seed_products;
CREATE TEMPORARY TABLE v52_seed_products AS
SELECT DISTINCT wa.product_id
FROM wealth_account wa
JOIN v52_account_seed seed ON seed.account_id = wa.id;

DROP TABLE IF EXISTS v52_fund_seed;
CREATE TEMPORARY TABLE v52_fund_seed AS
SELECT id AS fund_id,
       latest_nav,
       ROW_NUMBER() OVER (ORDER BY id) AS rn
FROM fund
WHERE status = 1
ORDER BY id
LIMIT 7;

DELETE ph
FROM portfolio_holding ph
JOIN v52_seed_products p ON p.product_id = ph.product_id;

INSERT INTO portfolio_holding (product_id, fund_id, target_weight, min_weight, max_weight, sort_no)
SELECT p.product_id,
       f.fund_id,
       w.target_weight,
       GREATEST(w.target_weight - 0.080000, 0.000000),
       LEAST(w.target_weight + 0.080000, 1.000000),
       w.sort_no
FROM v52_seed_products p
CROSS JOIN (
    SELECT 1 rn, 0.250000 target_weight, 1 sort_no UNION ALL
    SELECT 2, 0.220000, 2 UNION ALL
    SELECT 3, 0.200000, 3 UNION ALL
    SELECT 4, 0.180000, 4 UNION ALL
    SELECT 5, 0.150000, 5
) w
JOIN v52_fund_seed f ON f.rn = w.rn;

DELETE ap
FROM account_position ap
JOIN v52_account_seed seed ON seed.account_id = ap.wealth_account_id;

INSERT INTO account_position (wealth_account_id, fund_id, share_amount, market_value, cost_amount)
SELECT seed.account_id,
       holding.fund_id,
       ROUND(calc.market_value / NULLIF(COALESCE(f.latest_nav, 1), 0), 6),
       calc.market_value,
       ROUND(calc.market_value * (0.940000 + MOD(seed.account_id + holding.sort_no, 7) * 0.010000), 6)
FROM v52_account_seed seed
JOIN wealth_account wa ON wa.id = seed.account_id
JOIN portfolio_holding holding ON holding.product_id = wa.product_id
JOIN v52_fund_seed f ON f.fund_id = holding.fund_id
JOIN (
    SELECT s.account_id,
           ph.id AS holding_id,
           ROUND(
               CASE
                   WHEN s.holding_count = 7 THEN
                       (s.total_asset - s.available_cash - s.frozen_amount) * 0.940000 * ph.target_weight
                   WHEN s.holding_count >= 5 THEN
                       (s.total_asset - s.available_cash - s.frozen_amount) * ph.target_weight
                   ELSE
                       (s.total_asset - s.available_cash - s.frozen_amount) * ph.target_weight / NULLIF(selected.target_sum, 0)
               END, 6
           ) AS market_value
    FROM v52_account_seed s
    JOIN wealth_account wacct ON wacct.id = s.account_id
    JOIN portfolio_holding ph ON ph.product_id = wacct.product_id
    JOIN (
        SELECT s2.account_id,
               SUM(ph2.target_weight) AS target_sum
        FROM v52_account_seed s2
        JOIN wealth_account wacct2 ON wacct2.id = s2.account_id
        JOIN portfolio_holding ph2 ON ph2.product_id = wacct2.product_id
        WHERE ph2.sort_no <= CASE WHEN s2.holding_count >= 5 THEN 5 ELSE s2.holding_count END
        GROUP BY s2.account_id
    ) selected ON selected.account_id = s.account_id
    WHERE ph.sort_no <= CASE WHEN s.holding_count >= 5 THEN 5 ELSE s.holding_count END
) calc ON calc.account_id = seed.account_id AND calc.holding_id = holding.id
WHERE seed.holding_count > 0;

INSERT INTO account_position (wealth_account_id, fund_id, share_amount, market_value, cost_amount)
SELECT seed.account_id,
       f.fund_id,
       ROUND(extra.market_value / NULLIF(COALESCE(f.latest_nav, 1), 0), 6),
       extra.market_value,
       ROUND(extra.market_value * 0.970000, 6)
FROM v52_account_seed seed
JOIN v52_fund_seed f ON f.rn IN (6, 7)
JOIN (
    SELECT account_id,
           ROUND((total_asset - available_cash - frozen_amount) * 0.030000, 6) AS market_value
    FROM v52_account_seed
    WHERE holding_count = 7
) extra ON extra.account_id = seed.account_id
WHERE seed.holding_count = 7;

UPDATE transaction_flow
SET remark = '赎回申请已受理，资金待确认到账，当前可用余额暂不变',
    updated_at = CURRENT_TIMESTAMP
WHERE flow_type = 'REDEEM_APPLY'
  AND amount <> 0
  AND before_amount = after_amount;

UPDATE transaction_flow
SET remark = '申购确认：冻结资金转入持仓，可用余额不重复扣减',
    updated_at = CURRENT_TIMESTAMP
WHERE flow_type = 'BUY_CONFIRM'
  AND amount <> 0
  AND before_amount = after_amount;

UPDATE transaction_flow
SET remark = '调仓确认：持仓结构调整完成，现金余额无需重复变动',
    updated_at = CURRENT_TIMESTAMP
WHERE flow_type IN ('REBALANCE_CONFIRM', 'ACCOUNT_REBALANCE_CONFIRM')
  AND amount <> 0
  AND before_amount = after_amount;

UPDATE transaction_flow
SET amount = ABS(amount),
    after_amount = ROUND(before_amount - ABS(amount), 6),
    remark = '费用扣收：交易相关费用从可用余额扣除',
    updated_at = CURRENT_TIMESTAMP
WHERE flow_type IN ('FEE', 'FEE_DEBIT')
  AND amount <> 0;

UPDATE transaction_flow
SET remark = CASE
        WHEN flow_type IN ('BUY_CONFIRM', 'BUY_APPLY') THEN CONCAT('申购确认：流水 ', flow_no, ' 已完成，资金已转入组合持仓')
        WHEN flow_type IN ('REDEEM_CONFIRM', 'REDEEM_ARRIVE', 'REDEEM_SUCCESS') THEN CONCAT('赎回到账：流水 ', flow_no, ' 已确认，资金已回到可用余额')
        WHEN flow_type IN ('REBALANCE_CONFIRM', 'ACCOUNT_REBALANCE_CONFIRM') THEN CONCAT('调仓确认：流水 ', flow_no, ' 已完成，持仓结构已更新')
        WHEN flow_type IN ('ERROR_RETRY_CONFIRM') THEN CONCAT('补单成交：流水 ', flow_no, ' 已完成差错补正')
        ELSE CONCAT('资金流水 ', flow_no, ' 已按交易结果入账')
    END,
    updated_at = CURRENT_TIMESTAMP
WHERE remark LIKE '%TASK4_REALISTIC_SEED_V1%'
   OR remark LIKE '%confirmed cash movement%'
   OR remark LIKE '% seed:%';

INSERT INTO sys_dict (dict_type, dict_label, dict_value, sort_no, status, remark)
VALUES
    ('flow_type', '买入冻结', 'BUY_FREEZE', 10, 1, 'TASK4 资金流水类型'),
    ('flow_type', '申购申请', 'BUY_APPLY', 11, 1, 'TASK4 资金流水类型'),
    ('flow_type', '申购确认', 'BUY_CONFIRM', 12, 1, 'TASK4 资金流水类型'),
    ('flow_type', '赎回申请', 'REDEEM_APPLY', 13, 1, 'TASK4 资金流水类型'),
    ('flow_type', '赎回确认', 'REDEEM_CONFIRM', 14, 1, 'TASK4 资金流水类型'),
    ('flow_type', '赎回到账', 'REDEEM_ARRIVE', 15, 1, 'TASK4 资金流水类型'),
    ('flow_type', '分红到账', 'DIVIDEND', 16, 1, 'TASK4 资金流水类型'),
    ('flow_type', '费用扣收', 'FEE_DEBIT', 17, 1, 'TASK4 资金流水类型'),
    ('flow_type', '调仓买入', 'REBALANCE_BUY', 18, 1, 'TASK4 资金流水类型'),
    ('flow_type', '调仓卖出', 'REBALANCE_SELL', 19, 1, 'TASK4 资金流水类型'),
    ('flow_type', '调仓确认', 'REBALANCE_CONFIRM', 20, 1, 'TASK4 资金流水类型'),
    ('flow_type', '账户调仓确认', 'ACCOUNT_REBALANCE_CONFIRM', 21, 1, 'TASK4 资金流水类型'),
    ('flow_type', '补单成交', 'ERROR_RETRY_CONFIRM', 22, 1, 'TASK4 资金流水类型'),
    ('flow_type', '失败回退', 'ERROR_RETRY', 23, 1, 'TASK4 资金流水类型'),
    ('flow_type', '日收益入账', 'DAILY_INCOME', 24, 1, 'TASK4 资金流水类型')
ON DUPLICATE KEY UPDATE
    dict_label = VALUES(dict_label),
    sort_no = VALUES(sort_no),
    status = VALUES(status),
    remark = VALUES(remark);

DROP TABLE IF EXISTS v52_account_seed;
DROP TABLE IF EXISTS v52_seed_products;
DROP TABLE IF EXISTS v52_fund_seed;
