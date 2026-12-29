INSERT INTO portfolio_product (
    product_code,
    product_name,
    strategy_id,
    risk_level,
    invest_period,
    product_type,
    description,
    status
) VALUES (
    'CSI300_ENHANCED_PRODUCT',
    '沪深300增强投顾组合',
    1,
    'MEDIUM',
    'MID',
    'FUND_INDEX',
    '基于沪深300增强选基策略构建的演示组合产品。',
    'LISTED'
)
ON DUPLICATE KEY UPDATE
    product_name = '沪深300增强投顾组合',
    strategy_id = 1,
    risk_level = 'MEDIUM',
    invest_period = 'MID',
    product_type = 'FUND_INDEX',
    description = '基于沪深300增强选基策略构建的演示组合产品。',
    status = 'LISTED',
    updated_at = CURRENT_TIMESTAMP;

SET @demo_product_id = (
    SELECT id
    FROM portfolio_product
    WHERE product_code = 'CSI300_ENHANCED_PRODUCT'
    LIMIT 1
);

INSERT INTO portfolio_holding (
    product_id,
    fund_id,
    target_weight,
    min_weight,
    max_weight,
    sort_no
) VALUES (
    @demo_product_id,
    1,
    1.000000,
    0.800000,
    1.000000,
    1
)
ON DUPLICATE KEY UPDATE
    target_weight = 1.000000,
    min_weight = 0.800000,
    max_weight = 1.000000,
    sort_no = 1,
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM product_approval
WHERE product_id = @demo_product_id
  AND approval_type = 'LISTING';

INSERT INTO product_approval (
    product_id,
    approval_type,
    status,
    submitter_id,
    approver_id,
    opinion,
    submitted_at,
    approved_at
) VALUES (
    @demo_product_id,
    'LISTING',
    'APPROVED',
    NULL,
    NULL,
    '演示组合产品审核通过。',
    '2026-05-10 09:00:00',
    '2026-05-10 10:00:00'
);

DELETE FROM product_risk_rule
WHERE product_id = @demo_product_id;

INSERT INTO product_risk_rule (
    product_id,
    rule_code,
    rule_name,
    rule_value,
    enabled
) VALUES
    (@demo_product_id, 'SINGLE_FUND_MAX_WEIGHT', '单基金集中度限制', '0.2', 1),
    (@demo_product_id, 'TOTAL_WEIGHT_SUM', '权重合计限制', '1.0', 1),
    (@demo_product_id, 'RISK_LEVEL_LIMIT', '风险等级限制', 'MEDIUM', 1);

INSERT INTO product_performance (
    product_id,
    performance_date,
    nav,
    daily_return,
    cumulative_return
) VALUES
    (@demo_product_id, '2026-05-09', 1.000000, 0.000000, 0.000000),
    (@demo_product_id, '2026-05-10', 1.006500, 0.006500, 0.006500),
    (@demo_product_id, '2026-05-11', 1.012800, 0.006258, 0.012800),
    (@demo_product_id, '2026-05-12', 1.018600, 0.005726, 0.018600),
    (@demo_product_id, '2026-05-13', 1.024900, 0.006185, 0.024900)
ON DUPLICATE KEY UPDATE
    nav = VALUES(nav),
    daily_return = VALUES(daily_return),
    cumulative_return = VALUES(cumulative_return);
