INSERT INTO factor (
    factor_code,
    factor_name,
    factor_type,
    target_type,
    source_type,
    formula,
    description,
    status
) VALUES
    ('RETURN_1Y', '近一年收益率', 'BASIC', 'FUND', 'MANUAL', NULL, '统计基金近一年的累计收益水平。', 'ACTIVE'),
    ('MAX_DRAWDOWN', '最大回撤', 'BASIC', 'FUND', 'MANUAL', NULL, '衡量基金在观察区间内的最大净值回撤幅度。', 'ACTIVE'),
    ('SHARPE_RATIO', '夏普比率', 'BASIC', 'FUND', 'MANUAL', NULL, '衡量单位风险对应的超额收益能力。', 'ACTIVE'),
    ('VOLATILITY', '波动率', 'BASIC', 'FUND', 'MANUAL', NULL, '衡量基金净值波动程度。', 'ACTIVE'),
    ('RETURN_RISK_SCORE', '综合收益风险评分', 'DERIVED', 'FUND', 'DERIVED', '(RETURN_1Y * 0.35) + (SHARPE_RATIO * 0.25) - (MAX_DRAWDOWN * 0.20) - (VOLATILITY * 0.20)', '综合考虑收益、回撤、夏普和波动率后的评分。', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    factor_name = VALUES(factor_name),
    factor_type = VALUES(factor_type),
    target_type = VALUES(target_type),
    source_type = VALUES(source_type),
    formula = VALUES(formula),
    description = VALUES(description),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO factor_tree (
    tree_code,
    tree_name,
    scene_code,
    description,
    status
) VALUES (
    'SELECT_FUND_TREE',
    '选基因子树',
    'SELECT_FUND',
    '用于基金筛选和研究分析的基础因子树。',
    'ACTIVE'
)
ON DUPLICATE KEY UPDATE
    tree_name = VALUES(tree_name),
    scene_code = VALUES(scene_code),
    description = VALUES(description),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @demo_tree_id = (
    SELECT id
    FROM factor_tree
    WHERE tree_code = 'SELECT_FUND_TREE'
    LIMIT 1
);

SET @return_1y_factor_id = (
    SELECT id
    FROM factor
    WHERE factor_code = 'RETURN_1Y'
    LIMIT 1
);

SET @max_drawdown_factor_id = (
    SELECT id
    FROM factor
    WHERE factor_code = 'MAX_DRAWDOWN'
    LIMIT 1
);

SET @sharpe_ratio_factor_id = (
    SELECT id
    FROM factor
    WHERE factor_code = 'SHARPE_RATIO'
    LIMIT 1
);

SET @volatility_factor_id = (
    SELECT id
    FROM factor
    WHERE factor_code = 'VOLATILITY'
    LIMIT 1
);

SET @score_factor_id = (
    SELECT id
    FROM factor
    WHERE factor_code = 'RETURN_RISK_SCORE'
    LIMIT 1
);

INSERT INTO factor_tree_node (
    tree_id,
    parent_id,
    node_name,
    node_type,
    factor_id,
    sort_no
) VALUES
    (@demo_tree_id, NULL, '收益能力', 'CATEGORY', NULL, 1),
    (@demo_tree_id, NULL, '风险控制', 'CATEGORY', NULL, 2),
    (@demo_tree_id, NULL, '综合评分', 'CATEGORY', NULL, 3)
ON DUPLICATE KEY UPDATE
    node_name = VALUES(node_name),
    node_type = VALUES(node_type),
    factor_id = VALUES(factor_id),
    sort_no = VALUES(sort_no),
    updated_at = CURRENT_TIMESTAMP;

SET @income_category_id = (
    SELECT id
    FROM factor_tree_node
    WHERE tree_id = @demo_tree_id AND parent_id IS NULL AND node_name = '收益能力'
    LIMIT 1
);

SET @risk_category_id = (
    SELECT id
    FROM factor_tree_node
    WHERE tree_id = @demo_tree_id AND parent_id IS NULL AND node_name = '风险控制'
    LIMIT 1
);

SET @score_category_id = (
    SELECT id
    FROM factor_tree_node
    WHERE tree_id = @demo_tree_id AND parent_id IS NULL AND node_name = '综合评分'
    LIMIT 1
);

INSERT INTO factor_tree_node (
    tree_id,
    parent_id,
    node_name,
    node_type,
    factor_id,
    sort_no
) VALUES
    (@demo_tree_id, @income_category_id, '近一年收益率', 'FACTOR', @return_1y_factor_id, 1),
    (@demo_tree_id, @income_category_id, '夏普比率', 'FACTOR', @sharpe_ratio_factor_id, 2),
    (@demo_tree_id, @risk_category_id, '最大回撤', 'FACTOR', @max_drawdown_factor_id, 1),
    (@demo_tree_id, @risk_category_id, '波动率', 'FACTOR', @volatility_factor_id, 2),
    (@demo_tree_id, @score_category_id, '综合收益风险评分', 'FACTOR', @score_factor_id, 1)
ON DUPLICATE KEY UPDATE
    node_name = VALUES(node_name),
    node_type = VALUES(node_type),
    factor_id = VALUES(factor_id),
    sort_no = VALUES(sort_no),
    updated_at = CURRENT_TIMESTAMP;

SET @demo_fund_id = (
    SELECT id
    FROM fund
    WHERE id = 1
    LIMIT 1
);

INSERT INTO factor_value (
    factor_id,
    target_type,
    target_id,
    value_date,
    factor_value
) VALUES
    (@return_1y_factor_id, 'FUND', @demo_fund_id, '2026-05-13', 0.186500),
    (@max_drawdown_factor_id, 'FUND', @demo_fund_id, '2026-05-13', 0.082300),
    (@sharpe_ratio_factor_id, 'FUND', @demo_fund_id, '2026-05-13', 1.524600),
    (@volatility_factor_id, 'FUND', @demo_fund_id, '2026-05-13', 0.118900),
    (@score_factor_id, 'FUND', @demo_fund_id, '2026-05-13', 82.460000)
ON DUPLICATE KEY UPDATE
    factor_value = VALUES(factor_value),
    created_at = CURRENT_TIMESTAMP;
