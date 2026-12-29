INSERT INTO strategy (
    strategy_code,
    strategy_name,
    strategy_type,
    risk_level,
    description,
    status
) VALUES (
    'CSI300_ENHANCED_STRATEGY',
    '沪深300增强选基策略',
    'FUND_INDEX',
    'MEDIUM',
    '围绕沪深300增强基金开展选基与持仓配置的演示策略。',
    'ACTIVE'
)
ON DUPLICATE KEY UPDATE
    strategy_name = '沪深300增强选基策略',
    strategy_type = 'FUND_INDEX',
    risk_level = 'MEDIUM',
    description = '围绕沪深300增强基金开展选基与持仓配置的演示策略。',
    status = 'ACTIVE',
    updated_at = CURRENT_TIMESTAMP;

SET @demo_strategy_id = (
    SELECT id
    FROM strategy
    WHERE strategy_code = 'CSI300_ENHANCED_STRATEGY'
    LIMIT 1
);

SET @demo_fund_id = (
    SELECT id
    FROM fund
    WHERE id = 1
    LIMIT 1
);

INSERT INTO strategy_holding (
    strategy_id,
    fund_id,
    target_weight,
    sort_no
) VALUES (
    @demo_strategy_id,
    @demo_fund_id,
    1.000000,
    1
)
ON DUPLICATE KEY UPDATE
    target_weight = 1.000000,
    sort_no = 1,
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO strategy_backtest (
    strategy_id,
    start_date,
    end_date,
    annual_return,
    max_drawdown,
    volatility,
    sharpe_ratio,
    description
) VALUES (
    @demo_strategy_id,
    '2025-01-01',
    '2025-12-31',
    0.168500,
    0.082300,
    0.118900,
    1.524600,
    '基于演示基金构建的年度回测记录。'
);
