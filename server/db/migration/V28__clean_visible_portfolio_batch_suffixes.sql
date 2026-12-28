SET NAMES utf8mb4;

SET @clean_strategy_id = COALESCE(
    (SELECT id FROM strategy WHERE strategy_code = 'CORE_ASSET_ALLOCATION' LIMIT 1),
    (SELECT id FROM strategy ORDER BY id LIMIT 1)
);

CREATE TEMPORARY TABLE tmp_clean_portfolio_seed (
    product_code VARCHAR(64) PRIMARY KEY,
    product_name VARCHAR(128) NOT NULL,
    risk_level VARCHAR(32) NOT NULL,
    invest_period VARCHAR(32) NOT NULL,
    product_type VARCHAR(64) NOT NULL,
    description VARCHAR(500) NOT NULL,
    sort_no INT NOT NULL
) ENGINE=MEMORY DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO tmp_clean_portfolio_seed (product_code, product_name, risk_level, invest_period, product_type, description, sort_no)
VALUES
    ('RA2026001', '稳健配置精选组合', 'MEDIUM_LOW', 'MID', 'FOF', '以固收类资产为基础，搭配低波动权益基金，追求稳健增值。', 1),
    ('RA2026002', '核心资产均衡组合', 'MEDIUM', 'LONG', 'FOF', '在权益、固收和货币资产之间均衡配置，兼顾收益与回撤控制。', 2),
    ('RA2026003', '成长进取科技组合', 'MEDIUM_HIGH', 'LONG', 'FOF', '聚焦科技创新和高成长行业，适合风险承受能力较高的投资者。', 3),
    ('RA2026004', '低波动债券增强组合', 'LOW', 'MID', 'FOF', '以短债、信用债和货币资产为主，追求较低波动。', 4),
    ('RA2026005', '红利价值长期组合', 'MEDIUM', 'LONG', 'FOF', '聚焦红利、价值和核心宽基资产，适合长期配置。', 5),
    ('RA2026006', '全球视野进取组合', 'HIGH', 'LONG', 'FOF', '覆盖海外、商品与高波动权益主题，适合进取型客户。', 6),
    ('RA2026007', '现金管理增强组合', 'LOW', 'SHORT', 'FOF', '以货币、短债和低波动固收资产构建流动性管理组合。', 7),
    ('RA2026008', '养老目标稳健组合', 'MEDIUM_LOW', 'LONG', 'FOF', '围绕长期养老目标进行稳健多资产配置。', 8),
    ('RA2026009', '科技创新优选组合', 'MEDIUM_HIGH', 'LONG', 'FOF', '重点配置科技制造、创新成长和宽基指数资产。', 9),
    ('RA2026010', '多资产稳健增值组合', 'MEDIUM', 'LONG', 'FOF', '围绕核心宽基、红利、债券和现金管理进行均衡配置。', 10);

INSERT INTO portfolio_product (
    product_code, product_name, strategy_id, risk_level, invest_period, product_type, description, status
)
SELECT product_code, product_name, @clean_strategy_id, risk_level, invest_period, product_type, description, 'LISTED'
FROM tmp_clean_portfolio_seed
ON DUPLICATE KEY UPDATE
    product_name = VALUES(product_name),
    strategy_id = VALUES(strategy_id),
    risk_level = VALUES(risk_level),
    invest_period = VALUES(invest_period),
    product_type = VALUES(product_type),
    description = VALUES(description),
    status = 'LISTED',
    updated_at = CURRENT_TIMESTAMP;

UPDATE portfolio_product
SET status = 'SUSPENDED',
    updated_at = CURRENT_TIMESTAMP
WHERE product_code = 'RA2026000';

UPDATE portfolio_product
SET product_name = CASE
        WHEN product_name LIKE '稳健配置精选组合%' OR product_name LIKE '稳健增利精选组合%' THEN '稳健配置精选组合'
        WHEN product_name LIKE '核心资产均衡组合%' OR product_name LIKE '均衡配置优选组合%' OR product_name LIKE '沪深300增强投顾组合%' THEN '核心资产均衡组合'
        WHEN product_name LIKE '低波动债券增强组合%' THEN '低波动债券增强组合'
        WHEN product_name LIKE '红利价值长期组合%' THEN '红利价值长期组合'
        WHEN product_name LIKE '全球视野进取组合%' THEN '全球视野进取组合'
        WHEN product_name LIKE '成长进取科技组合%' THEN '成长进取科技组合'
        WHEN product_name LIKE '现金管理增强组合%' THEN '现金管理增强组合'
        WHEN product_name LIKE '养老目标稳健组合%' THEN '养老目标稳健组合'
        WHEN product_name LIKE '科技创新优选组合%' THEN '科技创新优选组合'
        WHEN product_name LIKE '多资产稳健增值组合%' THEN '多资产稳健增值组合'
        ELSE REGEXP_REPLACE(product_name, '组合[[:space:]]*[A-Z0-9]{5,}$', '组合')
    END,
    description = TRIM(REGEXP_REPLACE(
        REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(COALESCE(description, ''), 'E2E_', ''), 'DEMO_', ''), 'TEST_', ''), 'Playwright', ''), 'portfolio product', '组合产品'),
        'RA20260611[0-9A-Z]*',
        'RA2026001'
    )),
    updated_at = CURRENT_TIMESTAMP
WHERE product_name REGEXP '组合[[:space:]]*[A-Z0-9]{5,}$'
   OR product_name LIKE '稳健增利精选组合%'
   OR product_name LIKE '均衡配置优选组合%'
   OR product_name LIKE '沪深300增强投顾组合%'
   OR product_name REGEXP '(E2E|DEMO|TEST|Playwright|portfolio product|smoke test|random|Noperm|ErrorRetry)';

UPDATE portfolio_product
SET product_code = CONCAT('RA2026', LPAD(id, 8, '0')),
    product_name = CASE
        WHEN product_name REGEXP '核心资产|均衡' THEN '核心资产均衡组合'
        WHEN product_name REGEXP '债券|低波动' THEN '低波动债券增强组合'
        WHEN product_name REGEXP '红利|价值' THEN '红利价值长期组合'
        WHEN product_name REGEXP '全球|进取' THEN '全球视野进取组合'
        ELSE '稳健配置精选组合'
    END,
    description = '历史测试或批次数据已清洗为隐藏展示数据。',
    status = 'SUSPENDED',
    updated_at = CURRENT_TIMESTAMP
WHERE product_code REGEXP '^RA20260611[0-9A-Z]*$'
   OR product_code REGEXP '^(E2E|DEMO|TEST)_'
   OR product_name REGEXP '(E2E|DEMO|TEST|Playwright|portfolio product|smoke test|random|Noperm|ErrorRetry)';

UPDATE suitability_check
SET mismatch_reason = REPLACE(REPLACE(mismatch_reason, '均衡配置优选组合', '核心资产均衡组合'), '稳健增利精选组合', '稳健配置精选组合')
WHERE mismatch_reason LIKE '%均衡配置优选组合%' OR mismatch_reason LIKE '%稳健增利精选组合%';

UPDATE transaction_flow
SET remark = TRIM(REGEXP_REPLACE(
    REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(COALESCE(remark, ''), '均衡配置优选组合', '核心资产均衡组合'), '稳健增利精选组合', '稳健配置精选组合'), 'E2E_', ''), 'DEMO_', ''), 'TEST_', ''), 'Playwright', ''),
    '组合[[:space:]]*[A-Z0-9]{5,}',
    '组合'
))
WHERE remark IS NOT NULL;

UPDATE rebalance_task
SET task_name = TRIM(REGEXP_REPLACE(
        REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(COALESCE(task_name, ''), 'E2E_', ''), 'DEMO_', ''), 'TEST_', ''), 'Playwright', ''), 'portfolio product', '组合产品'),
        '组合[[:space:]]*[A-Z0-9]{5,}',
        '组合'
    )),
    trigger_reason = TRIM(REGEXP_REPLACE(
        REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(COALESCE(trigger_reason, ''), 'E2E_', ''), 'DEMO_', ''), 'TEST_', ''), 'Playwright', ''), 'portfolio product', '组合产品'),
        'RA20260611[0-9A-Z]*',
        'RA2026001'
    )),
    updated_at = CURRENT_TIMESTAMP
WHERE task_name REGEXP '(E2E|DEMO|TEST|Playwright|portfolio product|smoke test|random|组合[[:space:]]*[A-Z0-9]{5,})'
   OR trigger_reason REGEXP '(E2E|DEMO|TEST|Playwright|portfolio product|smoke test|random|RA20260611)';

UPDATE account_rebalance
SET rebalance_reason = TRIM(REGEXP_REPLACE(
        REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(COALESCE(rebalance_reason, ''), 'E2E_', ''), 'DEMO_', ''), 'TEST_', ''), 'Playwright', ''), 'portfolio product', '组合产品'),
        'RA20260611[0-9A-Z]*',
        'RA2026001'
    )),
    updated_at = CURRENT_TIMESTAMP
WHERE rebalance_reason REGEXP '(E2E|DEMO|TEST|Playwright|portfolio product|smoke test|random|RA20260611)';

DELETE FROM portfolio_product_disclosure
WHERE product_id IN (SELECT p.id FROM portfolio_product p JOIN tmp_clean_portfolio_seed s ON p.product_code = s.product_code);

INSERT INTO portfolio_product_disclosure (product_id, title, disclosure_type, content, file_url, publish_time, status)
SELECT p.id,
       CONCAT(s.product_name, '月度运作报告'),
       'MONTHLY_REPORT',
       CONCAT(s.product_name, '本月组合保持既定风险预算，成分基金权重处于目标区间，整体运行平稳。'),
       NULL,
       '2026-06-12 10:00:00',
       'PUBLISHED'
FROM portfolio_product p
JOIN tmp_clean_portfolio_seed s ON p.product_code = s.product_code;

INSERT INTO portfolio_product_disclosure (product_id, title, disclosure_type, content, file_url, publish_time, status)
SELECT p.id,
       CONCAT(s.product_name, '组合调仓说明'),
       'ANNOUNCEMENT',
       CONCAT(s.product_name, '根据市场波动和风险预算完成权重复核，当前配置继续符合产品策略。'),
       NULL,
       '2026-06-12 15:00:00',
       'PUBLISHED'
FROM portfolio_product p
JOIN tmp_clean_portfolio_seed s ON p.product_code = s.product_code;

UPDATE portfolio_product_disclosure
SET title = TRIM(REGEXP_REPLACE(
        REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(title, 'E2E_', ''), 'DEMO_', ''), 'TEST_', ''), 'Playwright', ''), 'portfolio product', '组合产品'),
        '组合[[:space:]]*[A-Z0-9]{5,}',
        '组合'
    )),
    content = TRIM(REGEXP_REPLACE(
        REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(COALESCE(content, ''), 'E2E_', ''), 'DEMO_', ''), 'TEST_', ''), 'Playwright', ''), 'portfolio product', '组合产品'),
        'RA20260611[0-9A-Z]*',
        'RA2026001'
    )),
    updated_at = CURRENT_TIMESTAMP
WHERE title REGEXP '(E2E|DEMO|TEST|Playwright|portfolio product|smoke test|组合[[:space:]]*[A-Z0-9]{5,})'
   OR content REGEXP '(E2E|DEMO|TEST|Playwright|portfolio product|smoke test|RA20260611)';

UPDATE product_approval
SET opinion = TRIM(REGEXP_REPLACE(
    REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(COALESCE(opinion, ''), 'E2E_', ''), 'DEMO_', ''), 'TEST_', ''), 'Playwright', ''), 'portfolio product', '组合产品'),
    '批次[[:space:]]*[A-Z0-9_-]{4,}',
    ''
))
WHERE opinion REGEXP '(E2E|DEMO|TEST|Playwright|portfolio product|smoke test|批次[[:space:]]*[A-Z0-9_-]{4,})';

UPDATE agreement_template
SET template_name = TRIM(REGEXP_REPLACE(
        REPLACE(REPLACE(REPLACE(REPLACE(COALESCE(template_name, ''), 'E2E_', ''), 'DEMO_', ''), 'TEST_', ''), 'Playwright', ''),
        '[A-Z0-9]{5,}$',
        ''
    )),
    template_content = TRIM(REGEXP_REPLACE(
        REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(COALESCE(template_content, ''), 'E2E_', ''), 'DEMO_', ''), 'TEST_', ''), 'Playwright', ''), 'portfolio product', '组合产品'),
        '批次[[:space:]]*[A-Z0-9_-]{4,}',
        ''
    )),
    updated_at = CURRENT_TIMESTAMP
WHERE template_name REGEXP '(E2E|DEMO|TEST|Playwright|[A-Z0-9]{5,}$)'
   OR template_content REGEXP '(E2E|DEMO|TEST|Playwright|portfolio product|批次[[:space:]]*[A-Z0-9_-]{4,})';

UPDATE investment_agreement
SET remark = TRIM(REGEXP_REPLACE(
        REPLACE(REPLACE(REPLACE(REPLACE(COALESCE(remark, ''), 'E2E_', ''), 'DEMO_', ''), 'TEST_', ''), 'Playwright', ''),
        '批次[[:space:]]*[A-Z0-9_-]{4,}',
        ''
    )),
    updated_at = CURRENT_TIMESTAMP
WHERE remark REGEXP '(E2E|DEMO|TEST|Playwright|批次[[:space:]]*[A-Z0-9_-]{4,})';

UPDATE customer
SET customer_name = TRIM(REGEXP_REPLACE(customer_name, '[A-Z0-9]{5,}$', '')),
    updated_at = CURRENT_TIMESTAMP
WHERE customer_name REGEXP '客户.*[A-Z0-9]{5,}$';

UPDATE wealth_account
SET customer_name = TRIM(REGEXP_REPLACE(customer_name, '[A-Z0-9]{5,}$', '')),
    updated_at = CURRENT_TIMESTAMP
WHERE customer_name REGEXP '客户.*[A-Z0-9]{5,}$';

DROP TEMPORARY TABLE tmp_clean_portfolio_seed;
