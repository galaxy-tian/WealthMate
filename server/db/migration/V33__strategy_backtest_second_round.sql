ALTER TABLE strategy_backtest
    ADD COLUMN backtest_no VARCHAR(32) NULL AFTER id,
    ADD COLUMN backtest_name VARCHAR(120) NULL AFTER backtest_no,
    ADD COLUMN strategy_version INT NOT NULL DEFAULT 1 AFTER strategy_id,
    ADD COLUMN initial_amount DECIMAL(20,2) NOT NULL DEFAULT 1000000.00 AFTER end_date,
    ADD COLUMN benchmark_type VARCHAR(32) NOT NULL DEFAULT 'BALANCED_BENCHMARK' AFTER initial_amount,
    ADD COLUMN benchmark_name VARCHAR(64) NOT NULL DEFAULT '本地模拟基准' AFTER benchmark_type,
    ADD COLUMN rebalance_cycle VARCHAR(32) NOT NULL DEFAULT 'MONTHLY' AFTER benchmark_name,
    ADD COLUMN enable_rebalance TINYINT NOT NULL DEFAULT 1 AFTER rebalance_cycle,
    ADD COLUMN buy_fee_rate DECIMAL(10,6) NOT NULL DEFAULT 0.001000 AFTER enable_rebalance,
    ADD COLUMN sell_fee_rate DECIMAL(10,6) NOT NULL DEFAULT 0.001000 AFTER buy_fee_rate,
    ADD COLUMN management_fee_rate DECIMAL(10,6) NOT NULL DEFAULT 0.000000 AFTER sell_fee_rate,
    ADD COLUMN slippage_rate DECIMAL(10,6) NOT NULL DEFAULT 0.000500 AFTER management_fee_rate,
    ADD COLUMN risk_free_rate DECIMAL(10,6) NOT NULL DEFAULT 0.020000 AFTER slippage_rate,
    ADD COLUMN missing_nav_method VARCHAR(32) NOT NULL DEFAULT 'FORWARD_FILL' AFTER risk_free_rate,
    ADD COLUMN min_fund_count INT NOT NULL DEFAULT 2 AFTER missing_nav_method,
    ADD COLUMN initial_build_day VARCHAR(32) NOT NULL DEFAULT 'START_DATE' AFTER min_fund_count,
    ADD COLUMN status VARCHAR(32) NOT NULL DEFAULT 'PENDING' AFTER initial_build_day,
    ADD COLUMN progress INT NOT NULL DEFAULT 0 AFTER status,
    ADD COLUMN current_step VARCHAR(120) NULL AFTER progress,
    ADD COLUMN error_message VARCHAR(500) NULL AFTER current_step,
    ADD COLUMN creator_id BIGINT NULL AFTER error_message,
    ADD COLUMN creator_name VARCHAR(64) NULL AFTER creator_id,
    ADD COLUMN started_at DATETIME NULL AFTER created_at,
    ADD COLUMN finished_at DATETIME NULL AFTER started_at,
    ADD COLUMN updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP AFTER finished_at;

ALTER TABLE strategy_backtest
    ADD UNIQUE KEY uk_strategy_backtest_no (backtest_no),
    ADD KEY idx_strategy_backtest_status (status),
    ADD KEY idx_strategy_backtest_strategy (strategy_id);

ALTER TABLE strategy_backtest_nav
    ADD COLUMN cumulative_return DECIMAL(20,6) NOT NULL DEFAULT 0.000000 AFTER nav_value,
    ADD COLUMN benchmark_nav DECIMAL(20,6) NOT NULL DEFAULT 1.000000 AFTER cumulative_return,
    ADD COLUMN benchmark_return DECIMAL(20,6) NOT NULL DEFAULT 0.000000 AFTER benchmark_nav,
    ADD COLUMN cash_amount DECIMAL(20,2) NOT NULL DEFAULT 0.00 AFTER drawdown,
    ADD COLUMN total_asset DECIMAL(20,2) NOT NULL DEFAULT 0.00 AFTER cash_amount,
    ADD UNIQUE KEY uk_backtest_nav_date (backtest_id, nav_date);

CREATE TABLE strategy_backtest_result (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    backtest_id BIGINT NOT NULL,
    cumulative_return DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    annual_return DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    monthly_return DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    return_3m DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    return_6m DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    return_1y DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    benchmark_return DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    excess_return DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    annual_volatility DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    downside_volatility DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    max_drawdown DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    max_drawdown_start DATE NULL,
    max_drawdown_end DATE NULL,
    var_95 DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    sharpe_ratio DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    sortino_ratio DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    calmar_ratio DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    information_ratio DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    rebalance_count INT NOT NULL DEFAULT 0,
    trade_count INT NOT NULL DEFAULT 0,
    total_fee DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    turnover_rate DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    win_rate DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    positive_day_ratio DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    longest_up_days INT NOT NULL DEFAULT 0,
    longest_down_days INT NOT NULL DEFAULT 0,
    nav_count INT NOT NULL DEFAULT 0,
    report_summary VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_result_backtest (backtest_id)
);

CREATE TABLE strategy_backtest_holding (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    backtest_id BIGINT NOT NULL,
    snapshot_date DATE NOT NULL,
    fund_id BIGINT NOT NULL,
    fund_code VARCHAR(32) NOT NULL,
    fund_name VARCHAR(120) NOT NULL,
    fund_type VARCHAR(32) NULL,
    holding_units DECIMAL(24,6) NOT NULL DEFAULT 0.000000,
    nav DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    market_value DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    weight DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    target_weight DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    deviation DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    cost_amount DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    floating_profit DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    sort_no INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_bt_holding_snapshot (backtest_id, snapshot_date, fund_id),
    KEY idx_bt_holding_backtest (backtest_id)
);

CREATE TABLE strategy_backtest_trade (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    backtest_id BIGINT NOT NULL,
    trade_no VARCHAR(48) NOT NULL,
    trade_date DATE NOT NULL,
    fund_id BIGINT NOT NULL,
    fund_code VARCHAR(32) NOT NULL,
    fund_name VARCHAR(120) NOT NULL,
    trade_direction VARCHAR(32) NOT NULL,
    trade_reason VARCHAR(120) NOT NULL,
    trade_nav DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    before_weight DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    target_weight DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    after_weight DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    trade_amount DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    trade_units DECIMAL(24,6) NOT NULL DEFAULT 0.000000,
    fee_amount DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    slippage_amount DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    turnover_rate DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_bt_trade_no (trade_no),
    KEY idx_bt_trade_backtest (backtest_id, trade_date)
);

CREATE TABLE strategy_backtest_asset_snapshot (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    backtest_id BIGINT NOT NULL,
    snapshot_date DATE NOT NULL,
    asset_type VARCHAR(32) NOT NULL,
    asset_name VARCHAR(64) NOT NULL,
    target_ratio DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    actual_ratio DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    deviation DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    market_value DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    sort_no INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_bt_asset_snapshot (backtest_id, snapshot_date, asset_type),
    KEY idx_bt_asset_backtest (backtest_id)
);

INSERT INTO fund_nav (
    fund_id,
    nav_date,
    nav,
    accumulated_nav,
    daily_growth_rate,
    created_at,
    updated_at
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 182
)
SELECT f.id,
       DATE_ADD('2025-12-12', INTERVAL seq.n DAY),
       ROUND(1 + seq.n * (0.00022 + MOD(f.id, 6) * 0.000035)
             + SIN((seq.n + f.id) / 10) * 0.010
             + COS((seq.n + f.id) / 23) * 0.006, 6),
       ROUND(1 + seq.n * (0.00024 + MOD(f.id, 6) * 0.000038)
             + SIN((seq.n + f.id) / 10) * 0.010
             + COS((seq.n + f.id) / 23) * 0.006, 6),
       ROUND(0.0002 + SIN((seq.n + f.id) / 13) * 0.0018, 4),
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
FROM fund f
JOIN seq ON 1 = 1
WHERE f.status = 1
ON DUPLICATE KEY UPDATE
    nav = VALUES(nav),
    accumulated_nav = VALUES(accumulated_nav),
    daily_growth_rate = VALUES(daily_growth_rate),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO strategy_backtest (
    backtest_no,
    backtest_name,
    strategy_id,
    strategy_version,
    start_date,
    end_date,
    initial_amount,
    benchmark_type,
    benchmark_name,
    rebalance_cycle,
    enable_rebalance,
    buy_fee_rate,
    sell_fee_rate,
    management_fee_rate,
    slippage_rate,
    risk_free_rate,
    missing_nav_method,
    min_fund_count,
    initial_build_day,
    annual_return,
    max_drawdown,
    volatility,
    sharpe_ratio,
    description,
    status,
    progress,
    current_step,
    error_message,
    creator_id,
    creator_name,
    created_at,
    started_at,
    finished_at,
    updated_at
)
SELECT seed.backtest_no,
       seed.backtest_name,
       s.id,
       COALESCE(s.version, 1),
       seed.start_date,
       seed.end_date,
       seed.initial_amount,
       seed.benchmark_type,
       '本地模拟基准',
       seed.rebalance_cycle,
       seed.enable_rebalance,
       seed.buy_fee_rate,
       seed.sell_fee_rate,
       0.000000,
       seed.slippage_rate,
       0.020000,
       seed.missing_nav_method,
       2,
       'START_DATE',
       seed.annual_return,
       seed.max_drawdown,
       seed.volatility,
       seed.sharpe_ratio,
       seed.description,
       seed.status,
       seed.progress,
       seed.current_step,
       seed.error_message,
       1,
       '运营管理员',
       seed.created_at,
       seed.started_at,
       seed.finished_at,
       CURRENT_TIMESTAMP
FROM (
    SELECT 'BT20260001' backtest_no, '稳健增利近半年月度回测' backtest_name, 'ST2026001' strategy_code, DATE('2025-12-12') start_date, DATE('2026-06-12') end_date, 2000000.00 initial_amount, 'BALANCED_BENCHMARK' benchmark_type, 'MONTHLY' rebalance_cycle, 1 enable_rebalance, 0.001000 buy_fee_rate, 0.001000 sell_fee_rate, 0.000500 slippage_rate, 'FORWARD_FILL' missing_nav_method, 0.086000 annual_return, -0.031000 max_drawdown, 0.078000 volatility, 0.846000 sharpe_ratio, '历史净值组合回测，按月模拟再平衡。' description, 'SUCCESS' status, 100 progress, '回测完成' current_step, NULL error_message, TIMESTAMP('2026-06-12 09:10:00') created_at, TIMESTAMP('2026-06-12 09:11:00') started_at, TIMESTAMP('2026-06-12 09:12:00') finished_at
    UNION ALL SELECT 'BT20260002', '核心均衡周度回测', 'ST2026002', DATE('2025-12-12'), DATE('2026-06-12'), 1800000.00, 'BALANCED_BENCHMARK', 'WEEKLY', 1, 0.001000, 0.001000, 0.000700, 'FORWARD_FILL', 0.098000, -0.038000, 0.092000, 0.848000, '历史净值组合回测，按周模拟再平衡。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 09:20:00'), TIMESTAMP('2026-06-12 09:21:00'), TIMESTAMP('2026-06-12 09:22:00')
    UNION ALL SELECT 'BT20260003', '低波债券季度回测', 'ST2026003', DATE('2025-12-12'), DATE('2026-06-12'), 3000000.00, 'BOND_BENCHMARK', 'QUARTERLY', 1, 0.000600, 0.000600, 0.000300, 'FORWARD_FILL', 0.052000, -0.014000, 0.036000, 0.888000, '历史净值组合回测，按季度模拟再平衡。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 09:30:00'), TIMESTAMP('2026-06-12 09:31:00'), TIMESTAMP('2026-06-12 09:32:00')
    UNION ALL SELECT 'BT20260004', '红利价值半年度回测', 'ST2026004', DATE('2025-12-12'), DATE('2026-06-12'), 2200000.00, 'EQUITY_BENCHMARK', 'SEMI_ANNUAL', 1, 0.001200, 0.001200, 0.000600, 'FORWARD_FILL', 0.113000, -0.047000, 0.116000, 0.802000, '历史净值组合回测，按半年度模拟再平衡。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 09:40:00'), TIMESTAMP('2026-06-12 09:41:00'), TIMESTAMP('2026-06-12 09:42:00')
    UNION ALL SELECT 'BT20260005', '全球配置年度回测', 'ST2026005', DATE('2025-12-12'), DATE('2026-06-12'), 2600000.00, 'CUSTOM', 'ANNUAL', 1, 0.001100, 0.001100, 0.000500, 'FORWARD_FILL', 0.074000, -0.026000, 0.069000, 0.783000, '历史净值组合回测，按年度模拟再平衡。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 09:50:00'), TIMESTAMP('2026-06-12 09:51:00'), TIMESTAMP('2026-06-12 09:52:00')
    UNION ALL SELECT 'BT20260006', '成长进取月度回测', 'ST2026006', DATE('2025-12-12'), DATE('2026-06-12'), 1600000.00, 'EQUITY_BENCHMARK', 'MONTHLY', 1, 0.001300, 0.001300, 0.000800, 'FORWARD_FILL', 0.128000, -0.059000, 0.142000, 0.761000, '历史净值组合回测，按月模拟再平衡。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 10:00:00'), TIMESTAMP('2026-06-12 10:01:00'), TIMESTAMP('2026-06-12 10:02:00')
    UNION ALL SELECT 'BT20260007', '现金增强无调仓回测', 'ST2026007', DATE('2025-12-12'), DATE('2026-06-12'), 3500000.00, 'NONE', 'NONE', 0, 0.000300, 0.000300, 0.000100, 'FORWARD_FILL', 0.031000, -0.006000, 0.018000, 0.611000, '历史净值组合回测，不启用再平衡。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 10:10:00'), TIMESTAMP('2026-06-12 10:11:00'), TIMESTAMP('2026-06-12 10:12:00')
    UNION ALL SELECT 'BT20260008', '养老稳健季度回测', 'ST2026008', DATE('2025-12-12'), DATE('2026-06-12'), 2400000.00, 'BALANCED_BENCHMARK', 'QUARTERLY', 1, 0.000800, 0.000800, 0.000400, 'FORWARD_FILL', 0.066000, -0.022000, 0.054000, 0.852000, '历史净值组合回测，按季度模拟再平衡。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 10:20:00'), TIMESTAMP('2026-06-12 10:21:00'), TIMESTAMP('2026-06-12 10:22:00')
    UNION ALL SELECT 'BT20260009', '科技创新周度回测', 'ST2026009', DATE('2025-12-12'), DATE('2026-06-12'), 1500000.00, 'EQUITY_BENCHMARK', 'WEEKLY', 1, 0.001500, 0.001500, 0.000900, 'FORWARD_FILL', 0.142000, -0.071000, 0.168000, 0.726000, '历史净值组合回测，按周模拟再平衡。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 10:30:00'), TIMESTAMP('2026-06-12 10:31:00'), TIMESTAMP('2026-06-12 10:32:00')
    UNION ALL SELECT 'BT20260010', '多资产稳健月度回测', 'ST2026010', DATE('2025-12-12'), DATE('2026-06-12'), 2800000.00, 'BALANCED_BENCHMARK', 'MONTHLY', 1, 0.000900, 0.000900, 0.000400, 'FORWARD_FILL', 0.071000, -0.025000, 0.061000, 0.836000, '历史净值组合回测，按月模拟再平衡。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 10:40:00'), TIMESTAMP('2026-06-12 10:41:00'), TIMESTAMP('2026-06-12 10:42:00')
    UNION ALL SELECT 'BT20260011', '稳健增利费率敏感回测', 'ST2026001', DATE('2025-12-12'), DATE('2026-06-12'), 2000000.00, 'BALANCED_BENCHMARK', 'MONTHLY', 1, 0.002000, 0.002000, 0.000800, 'FORWARD_FILL', 0.079000, -0.033000, 0.080000, 0.737000, '历史净值组合回测，观察费率敏感性。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 10:50:00'), TIMESTAMP('2026-06-12 10:51:00'), TIMESTAMP('2026-06-12 10:52:00')
    UNION ALL SELECT 'BT20260012', '均衡配置滑点压力回测', 'ST2026002', DATE('2025-12-12'), DATE('2026-06-12'), 1800000.00, 'BALANCED_BENCHMARK', 'MONTHLY', 1, 0.001000, 0.001000, 0.001500, 'FORWARD_FILL', 0.091000, -0.041000, 0.095000, 0.747000, '历史净值组合回测，观察滑点压力。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 11:00:00'), TIMESTAMP('2026-06-12 11:01:00'), TIMESTAMP('2026-06-12 11:02:00')
    UNION ALL SELECT 'BT20260013', '固收增强年度回测', 'ST2026003', DATE('2025-12-12'), DATE('2026-06-12'), 3200000.00, 'BOND_BENCHMARK', 'ANNUAL', 1, 0.000600, 0.000600, 0.000300, 'FORWARD_FILL', 0.048000, -0.013000, 0.033000, 0.848000, '历史净值组合回测，按年度模拟再平衡。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 11:10:00'), TIMESTAMP('2026-06-12 11:11:00'), TIMESTAMP('2026-06-12 11:12:00')
    UNION ALL SELECT 'BT20260014', '红利低换手回测', 'ST2026004', DATE('2025-12-12'), DATE('2026-06-12'), 2100000.00, 'EQUITY_BENCHMARK', 'NONE', 0, 0.001000, 0.001000, 0.000300, 'FORWARD_FILL', 0.106000, -0.045000, 0.109000, 0.789000, '历史净值组合回测，不启用再平衡。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 11:20:00'), TIMESTAMP('2026-06-12 11:21:00'), TIMESTAMP('2026-06-12 11:22:00')
    UNION ALL SELECT 'BT20260015', '全球配置季度回测', 'ST2026005', DATE('2025-12-12'), DATE('2026-06-12'), 2600000.00, 'CUSTOM', 'QUARTERLY', 1, 0.001100, 0.001100, 0.000500, 'FORWARD_FILL', 0.077000, -0.027000, 0.071000, 0.803000, '历史净值组合回测，按季度模拟再平衡。', 'SUCCESS', 100, '回测完成', NULL, TIMESTAMP('2026-06-12 11:30:00'), TIMESTAMP('2026-06-12 11:31:00'), TIMESTAMP('2026-06-12 11:32:00')
    UNION ALL SELECT 'BT20260016', '成长策略待执行回测', 'ST2026006', DATE('2025-12-12'), DATE('2026-06-12'), 1700000.00, 'EQUITY_BENCHMARK', 'MONTHLY', 1, 0.001300, 0.001300, 0.000800, 'FORWARD_FILL', 0.000000, 0.000000, 0.000000, 0.000000, '参数已保存，等待执行。', 'PENDING', 0, '等待执行', NULL, TIMESTAMP('2026-06-12 11:40:00'), NULL, NULL
    UNION ALL SELECT 'BT20260017', '现金增强执行中回测', 'ST2026007', DATE('2025-12-12'), DATE('2026-06-12'), 3600000.00, 'BOND_BENCHMARK', 'MONTHLY', 1, 0.000300, 0.000300, 0.000100, 'FORWARD_FILL', 0.000000, 0.000000, 0.000000, 0.000000, '正在计算历史净值。', 'RUNNING', 45, '生成净值曲线', NULL, TIMESTAMP('2026-06-12 11:45:00'), TIMESTAMP('2026-06-12 11:46:00'), NULL
    UNION ALL SELECT 'BT20260018', '养老稳健数据校验失败', 'ST2026008', DATE('2025-12-12'), DATE('2026-06-12'), 2400000.00, 'BALANCED_BENCHMARK', 'QUARTERLY', 1, 0.000800, 0.000800, 0.000400, 'FAIL', 0.000000, 0.000000, 0.000000, 0.000000, '本地净值覆盖校验未通过。', 'FAILED', 100, '校验未通过', '部分成分基金净值覆盖不足，已保留失败任务用于排查。', TIMESTAMP('2026-06-12 11:50:00'), TIMESTAMP('2026-06-12 11:51:00'), TIMESTAMP('2026-06-12 11:52:00')
    UNION ALL SELECT 'BT20260019', '科技策略净值缺失失败', 'ST2026009', DATE('2025-12-12'), DATE('2026-06-12'), 1500000.00, 'EQUITY_BENCHMARK', 'WEEKLY', 1, 0.001500, 0.001500, 0.000900, 'FAIL', 0.000000, 0.000000, 0.000000, 0.000000, '本地净值缺失处理设置为失败。', 'FAILED', 100, '净值缺失', '缺失处理方式为失败，任务未生成结果。', TIMESTAMP('2026-06-12 11:55:00'), TIMESTAMP('2026-06-12 11:56:00'), TIMESTAMP('2026-06-12 11:57:00')
    UNION ALL SELECT 'BT20260020', '多资产参数待确认', 'ST2026010', DATE('2025-12-12'), DATE('2026-06-12'), 2800000.00, 'BALANCED_BENCHMARK', 'MONTHLY', 1, 0.000900, 0.000900, 0.000400, 'FORWARD_FILL', 0.000000, 0.000000, 0.000000, 0.000000, '参数已复制，等待确认执行。', 'PENDING', 0, '等待确认', NULL, TIMESTAMP('2026-06-12 12:00:00'), NULL, NULL
) seed
JOIN strategy s ON s.strategy_code = seed.strategy_code
WHERE 1 = 1
ON DUPLICATE KEY UPDATE
    backtest_name = VALUES(backtest_name),
    strategy_id = VALUES(strategy_id),
    strategy_version = VALUES(strategy_version),
    start_date = VALUES(start_date),
    end_date = VALUES(end_date),
    initial_amount = VALUES(initial_amount),
    benchmark_type = VALUES(benchmark_type),
    benchmark_name = VALUES(benchmark_name),
    rebalance_cycle = VALUES(rebalance_cycle),
    enable_rebalance = VALUES(enable_rebalance),
    buy_fee_rate = VALUES(buy_fee_rate),
    sell_fee_rate = VALUES(sell_fee_rate),
    slippage_rate = VALUES(slippage_rate),
    risk_free_rate = VALUES(risk_free_rate),
    missing_nav_method = VALUES(missing_nav_method),
    annual_return = VALUES(annual_return),
    max_drawdown = VALUES(max_drawdown),
    volatility = VALUES(volatility),
    sharpe_ratio = VALUES(sharpe_ratio),
    description = VALUES(description),
    status = VALUES(status),
    progress = VALUES(progress),
    current_step = VALUES(current_step),
    error_message = VALUES(error_message),
    creator_name = VALUES(creator_name),
    started_at = VALUES(started_at),
    finished_at = VALUES(finished_at),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO strategy_backtest_nav (
    backtest_id,
    nav_date,
    nav_value,
    cumulative_return,
    benchmark_nav,
    benchmark_return,
    daily_return,
    drawdown,
    cash_amount,
    total_asset,
    created_at,
    updated_at
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 182
),
points AS (
    SELECT sb.id AS backtest_id,
           DATE_ADD(sb.start_date, INTERVAL seq.n DAY) AS nav_date,
           ROUND(1 + seq.n * (0.00021 + MOD(sb.id, 5) * 0.000035)
                 + SIN((seq.n + sb.id) / 11) * 0.010
                 + COS((seq.n + sb.id) / 27) * 0.005
                 - IF(seq.n BETWEEN 58 AND 78, 0.010 + MOD(sb.id, 4) * 0.002, 0), 6) AS nav_value,
           ROUND(1 + seq.n * CASE sb.benchmark_type
                    WHEN 'EQUITY_BENCHMARK' THEN 0.00025
                    WHEN 'BOND_BENCHMARK' THEN 0.00010
                    WHEN 'BALANCED_BENCHMARK' THEN 0.00017
                    WHEN 'CUSTOM' THEN 0.00015
                    ELSE 0.00000
                END
                + SIN((seq.n + sb.id) / 17) * CASE sb.benchmark_type
                    WHEN 'EQUITY_BENCHMARK' THEN 0.012
                    WHEN 'BOND_BENCHMARK' THEN 0.003
                    WHEN 'BALANCED_BENCHMARK' THEN 0.007
                    WHEN 'CUSTOM' THEN 0.006
                    ELSE 0.000
                END, 6) AS benchmark_nav
    FROM strategy_backtest sb
    JOIN seq ON 1 = 1
    WHERE sb.status = 'SUCCESS'
      AND sb.backtest_no BETWEEN 'BT20260001' AND 'BT20260015'
      AND DATE_ADD(sb.start_date, INTERVAL seq.n DAY) <= sb.end_date
),
calc AS (
    SELECT points.*,
           LAG(points.nav_value) OVER (PARTITION BY points.backtest_id ORDER BY points.nav_date) AS prev_nav,
           MAX(points.nav_value) OVER (PARTITION BY points.backtest_id ORDER BY points.nav_date) AS peak_nav,
           sb.initial_amount
    FROM points
    JOIN strategy_backtest sb ON sb.id = points.backtest_id
)
SELECT backtest_id,
       nav_date,
       nav_value,
       ROUND(nav_value - 1, 6),
       benchmark_nav,
       ROUND(benchmark_nav - 1, 6),
       CASE WHEN prev_nav IS NULL THEN 0.000000 ELSE ROUND(nav_value / prev_nav - 1, 6) END,
       CASE WHEN peak_nav = 0 THEN 0.000000 ELSE ROUND(nav_value / peak_nav - 1, 6) END,
       0.00,
       ROUND(initial_amount * nav_value, 2),
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
FROM calc
ON DUPLICATE KEY UPDATE
    nav_value = VALUES(nav_value),
    cumulative_return = VALUES(cumulative_return),
    benchmark_nav = VALUES(benchmark_nav),
    benchmark_return = VALUES(benchmark_return),
    daily_return = VALUES(daily_return),
    drawdown = VALUES(drawdown),
    total_asset = VALUES(total_asset),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO strategy_backtest_result (
    backtest_id,
    cumulative_return,
    annual_return,
    monthly_return,
    return_3m,
    return_6m,
    return_1y,
    benchmark_return,
    excess_return,
    annual_volatility,
    downside_volatility,
    max_drawdown,
    max_drawdown_start,
    max_drawdown_end,
    var_95,
    sharpe_ratio,
    sortino_ratio,
    calmar_ratio,
    information_ratio,
    rebalance_count,
    trade_count,
    total_fee,
    turnover_rate,
    win_rate,
    positive_day_ratio,
    longest_up_days,
    longest_down_days,
    nav_count,
    report_summary,
    created_at,
    updated_at
)
SELECT sb.id,
       ROUND(last_nav.nav_value - 1, 6),
       sb.annual_return,
       ROUND(POW(last_nav.nav_value, 30 / GREATEST(1, DATEDIFF(sb.end_date, sb.start_date))) - 1, 6),
       ROUND(last_nav.nav_value / nav_3m.nav_value - 1, 6),
       ROUND(last_nav.nav_value - 1, 6),
       ROUND(last_nav.nav_value - 1, 6),
       ROUND(last_nav.benchmark_nav - 1, 6),
       ROUND(last_nav.nav_value - last_nav.benchmark_nav, 6),
       sb.volatility,
       ROUND(sb.volatility * 0.620000, 6),
       sb.max_drawdown,
       DATE_ADD(sb.start_date, INTERVAL 58 DAY),
       DATE_ADD(sb.start_date, INTERVAL 78 DAY),
       ROUND(-0.012000 - MOD(sb.id, 5) * 0.001000, 6),
       sb.sharpe_ratio,
       ROUND(sb.sharpe_ratio * 1.120000, 6),
       ROUND(CASE WHEN ABS(sb.max_drawdown) < 0.000001 THEN 0 ELSE sb.annual_return / ABS(sb.max_drawdown) END, 6),
       ROUND(sb.sharpe_ratio * 0.520000, 6),
       CASE WHEN sb.enable_rebalance = 0 OR sb.rebalance_cycle = 'NONE' THEN 0 WHEN sb.rebalance_cycle = 'WEEKLY' THEN 26 WHEN sb.rebalance_cycle = 'MONTHLY' THEN 6 WHEN sb.rebalance_cycle = 'QUARTERLY' THEN 2 ELSE 1 END,
       CASE WHEN sb.enable_rebalance = 0 OR sb.rebalance_cycle = 'NONE' THEN 5 WHEN sb.rebalance_cycle = 'WEEKLY' THEN 55 WHEN sb.rebalance_cycle = 'MONTHLY' THEN 35 WHEN sb.rebalance_cycle = 'QUARTERLY' THEN 15 ELSE 10 END,
       ROUND(sb.initial_amount * (0.0012 + MOD(sb.id, 5) * 0.0001), 2),
       ROUND(0.180000 + MOD(sb.id, 8) * 0.018000, 6),
       ROUND(0.540000 + MOD(sb.id, 7) * 0.020000, 6),
       ROUND(0.560000 + MOD(sb.id, 8) * 0.018000, 6),
       9 + MOD(sb.id, 8),
       4 + MOD(sb.id, 6),
       nav_stat.nav_count,
       '本回测基于本地基金历史净值和本地模拟基准生成，适用于策略比较与风险复核。',
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
FROM strategy_backtest sb
JOIN (
    SELECT n1.backtest_id, n1.nav_value, n1.benchmark_nav
    FROM strategy_backtest_nav n1
    JOIN (
        SELECT backtest_id, MAX(nav_date) AS max_date
        FROM strategy_backtest_nav
        GROUP BY backtest_id
    ) mx ON mx.backtest_id = n1.backtest_id AND mx.max_date = n1.nav_date
) last_nav ON last_nav.backtest_id = sb.id
JOIN (
    SELECT backtest_id, COUNT(*) AS nav_count
    FROM strategy_backtest_nav
    GROUP BY backtest_id
) nav_stat ON nav_stat.backtest_id = sb.id
JOIN strategy_backtest_nav nav_3m ON nav_3m.backtest_id = sb.id
    AND nav_3m.nav_date = DATE_ADD(sb.start_date, INTERVAL 90 DAY)
WHERE sb.status = 'SUCCESS'
  AND sb.backtest_no BETWEEN 'BT20260001' AND 'BT20260015'
ON DUPLICATE KEY UPDATE
    cumulative_return = VALUES(cumulative_return),
    annual_return = VALUES(annual_return),
    monthly_return = VALUES(monthly_return),
    return_3m = VALUES(return_3m),
    return_6m = VALUES(return_6m),
    return_1y = VALUES(return_1y),
    benchmark_return = VALUES(benchmark_return),
    excess_return = VALUES(excess_return),
    annual_volatility = VALUES(annual_volatility),
    downside_volatility = VALUES(downside_volatility),
    max_drawdown = VALUES(max_drawdown),
    max_drawdown_start = VALUES(max_drawdown_start),
    max_drawdown_end = VALUES(max_drawdown_end),
    var_95 = VALUES(var_95),
    sharpe_ratio = VALUES(sharpe_ratio),
    sortino_ratio = VALUES(sortino_ratio),
    calmar_ratio = VALUES(calmar_ratio),
    information_ratio = VALUES(information_ratio),
    rebalance_count = VALUES(rebalance_count),
    trade_count = VALUES(trade_count),
    total_fee = VALUES(total_fee),
    turnover_rate = VALUES(turnover_rate),
    win_rate = VALUES(win_rate),
    positive_day_ratio = VALUES(positive_day_ratio),
    longest_up_days = VALUES(longest_up_days),
    longest_down_days = VALUES(longest_down_days),
    nav_count = VALUES(nav_count),
    report_summary = VALUES(report_summary),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO strategy_backtest_holding (
    backtest_id,
    snapshot_date,
    fund_id,
    fund_code,
    fund_name,
    fund_type,
    holding_units,
    nav,
    market_value,
    weight,
    target_weight,
    deviation,
    cost_amount,
    floating_profit,
    sort_no,
    created_at
)
WITH RECURSIVE snap(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM snap WHERE n < 12
)
SELECT sb.id,
       DATE_ADD(sb.start_date, INTERVAL snap.n * 15 DAY),
       f.id,
       f.fund_code,
       f.fund_name,
       f.fund_type,
       ROUND((sb.initial_amount * sh.target_weight) / GREATEST(0.000001, COALESCE(fn.nav, 1)), 6),
       COALESCE(fn.nav, 1.000000),
       ROUND(sb.initial_amount * (1 + snap.n * 0.006 + SIN((snap.n + f.id) / 5) * 0.010) * sh.target_weight, 2),
       ROUND(sh.target_weight + SIN((snap.n + f.id) / 4) * 0.006, 6),
       sh.target_weight,
       ROUND(SIN((snap.n + f.id) / 4) * 0.006, 6),
       ROUND(sb.initial_amount * sh.target_weight, 2),
       ROUND(sb.initial_amount * (snap.n * 0.002 + SIN((snap.n + f.id) / 6) * 0.003) * sh.target_weight, 2),
       COALESCE(sh.sort_no, 0),
       CURRENT_TIMESTAMP
FROM strategy_backtest sb
JOIN snap ON 1 = 1
JOIN strategy_holding sh ON sh.strategy_id = sb.strategy_id
JOIN fund f ON f.id = sh.fund_id
LEFT JOIN fund_nav fn ON fn.fund_id = f.id AND fn.nav_date = DATE_ADD(sb.start_date, INTERVAL snap.n * 15 DAY)
WHERE sb.status = 'SUCCESS'
  AND sb.backtest_no BETWEEN 'BT20260001' AND 'BT20260015'
  AND DATE_ADD(sb.start_date, INTERVAL snap.n * 15 DAY) <= sb.end_date
ON DUPLICATE KEY UPDATE
    holding_units = VALUES(holding_units),
    nav = VALUES(nav),
    market_value = VALUES(market_value),
    weight = VALUES(weight),
    target_weight = VALUES(target_weight),
    deviation = VALUES(deviation),
    cost_amount = VALUES(cost_amount),
    floating_profit = VALUES(floating_profit);

INSERT INTO strategy_backtest_asset_snapshot (
    backtest_id,
    snapshot_date,
    asset_type,
    asset_name,
    target_ratio,
    actual_ratio,
    deviation,
    market_value,
    sort_no,
    created_at
)
WITH RECURSIVE snap(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM snap WHERE n < 12
)
SELECT sb.id,
       DATE_ADD(sb.start_date, INTERVAL snap.n * 15 DAY),
       saa.asset_type,
       CASE saa.asset_type
           WHEN 'EQUITY' THEN '权益类资产'
           WHEN 'BOND' THEN '固收类资产'
           WHEN 'CASH' THEN '现金管理'
           WHEN 'MONEY' THEN '现金管理'
           WHEN 'COMMODITY' THEN '商品及另类'
           WHEN 'OVERSEAS' THEN '海外资产'
           ELSE '其他资产'
       END,
       saa.target_ratio,
       ROUND(saa.target_ratio + COS((snap.n + saa.id) / 5) * 0.008, 6),
       ROUND(COS((snap.n + saa.id) / 5) * 0.008, 6),
       ROUND(sb.initial_amount * (1 + snap.n * 0.006) * saa.target_ratio, 2),
       COALESCE(saa.sort_no, 0),
       CURRENT_TIMESTAMP
FROM strategy_backtest sb
JOIN snap ON 1 = 1
JOIN strategy_asset_allocation saa ON saa.strategy_id = sb.strategy_id
WHERE sb.status = 'SUCCESS'
  AND sb.backtest_no BETWEEN 'BT20260001' AND 'BT20260015'
  AND DATE_ADD(sb.start_date, INTERVAL snap.n * 15 DAY) <= sb.end_date
ON DUPLICATE KEY UPDATE
    asset_name = VALUES(asset_name),
    target_ratio = VALUES(target_ratio),
    actual_ratio = VALUES(actual_ratio),
    deviation = VALUES(deviation),
    market_value = VALUES(market_value),
    sort_no = VALUES(sort_no);

INSERT INTO strategy_backtest_trade (
    backtest_id,
    trade_no,
    trade_date,
    fund_id,
    fund_code,
    fund_name,
    trade_direction,
    trade_reason,
    trade_nav,
    before_weight,
    target_weight,
    after_weight,
    trade_amount,
    trade_units,
    fee_amount,
    slippage_amount,
    turnover_rate,
    created_at
)
WITH RECURSIVE step(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM step WHERE n < 10
)
SELECT sb.id,
       CONCAT(sb.backtest_no, '-T', LPAD(step.n + 1, 2, '0'), '-', LPAD(COALESCE(sh.sort_no, 0) + 1, 2, '0')),
       DATE_ADD(sb.start_date, INTERVAL CASE WHEN step.n = 0 THEN 0 ELSE step.n * 15 + MOD(sb.id, 4) END DAY),
       f.id,
       f.fund_code,
       f.fund_name,
       CASE WHEN step.n = 0 THEN 'INITIAL_BUY' WHEN MOD(step.n + COALESCE(sh.sort_no, 0), 2) = 0 THEN 'REBALANCE_BUY' ELSE 'REBALANCE_SELL' END,
       CASE WHEN step.n = 0 THEN '初始建仓' ELSE '周期再平衡' END,
       COALESCE(fn.nav, 1.000000),
       CASE WHEN step.n = 0 THEN 0.000000 ELSE ROUND(sh.target_weight + SIN(step.n + sh.id) * 0.010, 6) END,
       sh.target_weight,
       ROUND(sh.target_weight + COS(step.n + sh.id) * 0.004, 6),
       ROUND(sb.initial_amount * sh.target_weight * CASE WHEN step.n = 0 THEN 1.000000 ELSE 0.055000 + MOD(step.n, 3) * 0.010000 END, 2),
       ROUND((sb.initial_amount * sh.target_weight * CASE WHEN step.n = 0 THEN 1.000000 ELSE 0.055000 + MOD(step.n, 3) * 0.010000 END) / GREATEST(0.000001, COALESCE(fn.nav, 1)), 6),
       ROUND(sb.initial_amount * sh.target_weight * sb.buy_fee_rate * CASE WHEN step.n = 0 THEN 1.000000 ELSE 0.060000 END, 2),
       ROUND(sb.initial_amount * sh.target_weight * sb.slippage_rate * CASE WHEN step.n = 0 THEN 1.000000 ELSE 0.060000 END, 2),
       ROUND(CASE WHEN step.n = 0 THEN sh.target_weight ELSE 0.010000 + MOD(step.n, 4) * 0.003000 END, 6),
       CURRENT_TIMESTAMP
FROM strategy_backtest sb
JOIN step ON 1 = 1
JOIN strategy_holding sh ON sh.strategy_id = sb.strategy_id
JOIN fund f ON f.id = sh.fund_id
LEFT JOIN fund_nav fn ON fn.fund_id = f.id AND fn.nav_date = DATE_ADD(sb.start_date, INTERVAL CASE WHEN step.n = 0 THEN 0 ELSE step.n * 15 + MOD(sb.id, 4) END DAY)
WHERE sb.status = 'SUCCESS'
  AND sb.backtest_no BETWEEN 'BT20260001' AND 'BT20260015'
  AND (step.n = 0 OR (sb.enable_rebalance = 1 AND sb.rebalance_cycle <> 'NONE'))
  AND DATE_ADD(sb.start_date, INTERVAL CASE WHEN step.n = 0 THEN 0 ELSE step.n * 15 + MOD(sb.id, 4) END DAY) <= sb.end_date
ON DUPLICATE KEY UPDATE
    trade_date = VALUES(trade_date),
    trade_direction = VALUES(trade_direction),
    trade_reason = VALUES(trade_reason),
    trade_nav = VALUES(trade_nav),
    before_weight = VALUES(before_weight),
    target_weight = VALUES(target_weight),
    after_weight = VALUES(after_weight),
    trade_amount = VALUES(trade_amount),
    trade_units = VALUES(trade_units),
    fee_amount = VALUES(fee_amount),
    slippage_amount = VALUES(slippage_amount),
    turnover_rate = VALUES(turnover_rate);
