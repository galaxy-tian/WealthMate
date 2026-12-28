ALTER TABLE strategy_rebalance_rule
    ADD COLUMN rule_name VARCHAR(128) NULL AFTER strategy_id,
    ADD COLUMN rebalance_mode VARCHAR(32) NOT NULL DEFAULT 'THRESHOLD' AFTER rule_name,
    ADD COLUMN deviation_threshold DECIMAL(10,6) NOT NULL DEFAULT 0.050000 AFTER cycle,
    ADD COLUMN single_fund_threshold DECIMAL(10,6) NOT NULL DEFAULT 0.050000 AFTER deviation_threshold,
    ADD COLUMN asset_class_threshold DECIMAL(10,6) NOT NULL DEFAULT 0.080000 AFTER single_fund_threshold,
    ADD COLUMN min_trade_ratio DECIMAL(10,6) NOT NULL DEFAULT 0.005000 AFTER min_trade_amount,
    ADD COLUMN max_single_fund_weight DECIMAL(10,6) NOT NULL DEFAULT 0.350000 AFTER min_trade_ratio,
    ADD COLUMN max_company_concentration DECIMAL(10,6) NOT NULL DEFAULT 0.450000 AFTER max_single_fund_weight,
    ADD COLUMN max_industry_concentration DECIMAL(10,6) NOT NULL DEFAULT 0.600000 AFTER max_company_concentration,
    ADD COLUMN cash_reserve_ratio DECIMAL(10,6) NOT NULL DEFAULT 0.030000 AFTER max_industry_concentration,
    ADD COLUMN enabled TINYINT NOT NULL DEFAULT 1 AFTER cash_reserve_ratio,
    ADD COLUMN last_check_time DATETIME NULL AFTER enabled,
    ADD COLUMN next_check_time DATETIME NULL AFTER last_check_time,
    ADD COLUMN create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP AFTER next_check_time,
    ADD COLUMN update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP AFTER create_time,
    ADD UNIQUE KEY uk_strategy_rebalance_rule_seed (strategy_id, rule_name);

CREATE TABLE strategy_holding_snapshot (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    strategy_id BIGINT NOT NULL,
    snapshot_date DATE NOT NULL,
    total_asset DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    cash_amount DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    fund_id BIGINT NOT NULL,
    fund_nav DECIMAL(20,6) NOT NULL DEFAULT 1.000000,
    fund_share DECIMAL(24,6) NOT NULL DEFAULT 0.000000,
    market_value DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    actual_weight DECIMAL(10,6) NOT NULL DEFAULT 0.000000,
    target_weight DECIMAL(10,6) NOT NULL DEFAULT 0.000000,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_strategy_snapshot_fund (strategy_id, snapshot_date, fund_id),
    KEY idx_strategy_snapshot_strategy_date (strategy_id, snapshot_date),
    KEY idx_strategy_snapshot_fund (fund_id),
    CONSTRAINT fk_strategy_snapshot_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id),
    CONSTRAINT fk_strategy_snapshot_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE strategy_rebalance_check (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    strategy_id BIGINT NOT NULL,
    rule_id BIGINT NULL,
    check_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    trigger_status VARCHAR(32) NOT NULL DEFAULT 'NOT_TRIGGERED',
    max_deviation DECIMAL(10,6) NOT NULL DEFAULT 0.000000,
    trigger_reason VARCHAR(1000) NULL,
    total_asset DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    current_cash_ratio DECIMAL(10,6) NOT NULL DEFAULT 0.000000,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_strategy_rebalance_check_strategy (strategy_id, check_time),
    KEY idx_strategy_rebalance_check_status (trigger_status),
    CONSTRAINT fk_strategy_rebalance_check_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id),
    CONSTRAINT fk_strategy_rebalance_check_rule FOREIGN KEY (rule_id) REFERENCES strategy_rebalance_rule (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE rebalance_task DROP FOREIGN KEY fk_rebalance_task_product;
ALTER TABLE rebalance_task MODIFY product_id BIGINT NULL;
ALTER TABLE rebalance_task
    ADD COLUMN strategy_id BIGINT NULL AFTER product_id,
    ADD COLUMN rule_id BIGINT NULL AFTER strategy_id,
    ADD COLUMN source_type VARCHAR(32) NOT NULL DEFAULT 'MANUAL' AFTER rule_id,
    ADD COLUMN task_status VARCHAR(32) NOT NULL DEFAULT 'PENDING' AFTER source_type,
    ADD COLUMN total_asset DECIMAL(20,2) NOT NULL DEFAULT 0.00 AFTER task_status,
    ADD COLUMN estimated_buy_amount DECIMAL(20,2) NOT NULL DEFAULT 0.00 AFTER total_asset,
    ADD COLUMN estimated_sell_amount DECIMAL(20,2) NOT NULL DEFAULT 0.00 AFTER estimated_buy_amount,
    ADD COLUMN estimated_fee DECIMAL(20,2) NOT NULL DEFAULT 0.00 AFTER estimated_sell_amount,
    ADD COLUMN operator_name VARCHAR(64) NULL AFTER estimated_fee,
    ADD COLUMN confirm_time DATETIME NULL AFTER operator_name,
    ADD COLUMN complete_time DATETIME NULL AFTER confirm_time,
    ADD COLUMN create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP AFTER complete_time,
    ADD COLUMN update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP AFTER create_time,
    ADD KEY idx_rebalance_task_strategy_id (strategy_id),
    ADD KEY idx_rebalance_task_task_status (task_status),
    ADD KEY idx_rebalance_task_source_type (source_type),
    ADD CONSTRAINT fk_rebalance_task_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id),
    ADD CONSTRAINT fk_rebalance_task_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id),
    ADD CONSTRAINT fk_rebalance_task_rule FOREIGN KEY (rule_id) REFERENCES strategy_rebalance_rule (id);

ALTER TABLE rebalance_task_detail
    ADD COLUMN current_weight DECIMAL(10,6) NULL AFTER fund_id,
    ADD COLUMN target_weight DECIMAL(10,6) NULL AFTER current_weight,
    ADD COLUMN weight_deviation DECIMAL(10,6) NULL AFTER target_weight,
    ADD COLUMN current_market_value DECIMAL(20,2) NULL AFTER weight_deviation,
    ADD COLUMN target_market_value DECIMAL(20,2) NULL AFTER current_market_value,
    ADD COLUMN adjustment_direction VARCHAR(16) NULL AFTER target_market_value,
    ADD COLUMN adjustment_amount DECIMAL(20,2) NULL AFTER adjustment_direction,
    ADD COLUMN estimated_share DECIMAL(24,6) NULL AFTER adjustment_amount,
    ADD COLUMN reason VARCHAR(500) NULL AFTER estimated_share,
    ADD COLUMN create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP AFTER reason;

CREATE TABLE rebalance_comparison_snapshot (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    task_id BIGINT NOT NULL,
    fund_id BIGINT NOT NULL,
    before_weight DECIMAL(10,6) NOT NULL DEFAULT 0.000000,
    after_weight DECIMAL(10,6) NOT NULL DEFAULT 0.000000,
    target_weight DECIMAL(10,6) NOT NULL DEFAULT 0.000000,
    before_market_value DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    after_market_value DECIMAL(20,2) NOT NULL DEFAULT 0.00,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_rebalance_comparison_task_fund (task_id, fund_id),
    KEY idx_rebalance_comparison_fund (fund_id),
    CONSTRAINT fk_rebalance_comparison_task FOREIGN KEY (task_id) REFERENCES rebalance_task (id),
    CONSTRAINT fk_rebalance_comparison_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE strategy_monitor_rule (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    strategy_id BIGINT NOT NULL,
    rule_name VARCHAR(128) NOT NULL,
    monitor_type VARCHAR(64) NOT NULL,
    warning_level VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    threshold_value DECIMAL(20,6) NOT NULL DEFAULT 0.000000,
    comparison_operator VARCHAR(32) NOT NULL DEFAULT 'GT',
    consecutive_days INT NOT NULL DEFAULT 1,
    enabled TINYINT NOT NULL DEFAULT 1,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_strategy_monitor_rule_type (strategy_id, monitor_type),
    KEY idx_strategy_monitor_rule_strategy (strategy_id),
    CONSTRAINT fk_strategy_monitor_rule_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE strategy_warning
    ADD COLUMN warning_no VARCHAR(64) NULL AFTER id,
    ADD COLUMN monitor_rule_id BIGINT NULL AFTER strategy_id,
    ADD COLUMN warning_title VARCHAR(160) NULL AFTER warning_level,
    ADD COLUMN warning_content VARCHAR(1000) NULL AFTER warning_title,
    ADD COLUMN metric_value DECIMAL(20,6) NULL AFTER warning_content,
    ADD COLUMN threshold_value DECIMAL(20,6) NULL AFTER metric_value,
    ADD COLUMN warning_status VARCHAR(32) NOT NULL DEFAULT 'OPEN' AFTER threshold_value,
    ADD COLUMN trigger_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP AFTER warning_status,
    ADD COLUMN handler_name VARCHAR(64) NULL AFTER handled_by,
    ADD COLUMN create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP AFTER updated_at,
    ADD COLUMN update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP AFTER create_time,
    ADD UNIQUE KEY uk_strategy_warning_no (warning_no),
    ADD KEY idx_strategy_warning_rule (monitor_rule_id),
    ADD KEY idx_strategy_warning_status_new (warning_status),
    ADD KEY idx_strategy_warning_trigger_time (trigger_time),
    ADD CONSTRAINT fk_strategy_warning_monitor_rule FOREIGN KEY (monitor_rule_id) REFERENCES strategy_monitor_rule (id);

CREATE TABLE strategy_warning_handle_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    warning_id BIGINT NOT NULL,
    before_status VARCHAR(32) NULL,
    after_status VARCHAR(32) NOT NULL,
    operation VARCHAR(32) NOT NULL,
    opinion VARCHAR(500) NULL,
    operator_name VARCHAR(64) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_strategy_warning_log_warning (warning_id, create_time),
    CONSTRAINT fk_strategy_warning_log_warning FOREIGN KEY (warning_id) REFERENCES strategy_warning (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO strategy_rebalance_rule (
    strategy_id, rule_name, rebalance_mode, cycle, threshold_value, deviation_threshold,
    single_fund_threshold, asset_class_threshold, min_trade_amount, min_trade_ratio,
    max_single_fund_weight, max_company_concentration, max_industry_concentration,
    cash_reserve_ratio, enabled, status, last_check_time, next_check_time,
    created_at, updated_at, create_time, update_time
)
SELECT s.id,
       seed.rule_name,
       seed.rebalance_mode,
       seed.cycle,
       seed.deviation_threshold,
       seed.deviation_threshold,
       seed.single_fund_threshold,
       seed.asset_class_threshold,
       seed.min_trade_amount,
       seed.min_trade_ratio,
       seed.max_single_fund_weight,
       seed.max_company_concentration,
       seed.max_industry_concentration,
       seed.cash_reserve_ratio,
       1,
       'ACTIVE',
       TIMESTAMP('2026-06-13 08:30:00'),
       seed.next_check_time,
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
FROM (
    SELECT 'ST2026001' strategy_code, '稳健增利策略月度再平衡规则' rule_name, 'HYBRID' rebalance_mode, 'MONTHLY' cycle, 0.045000 deviation_threshold, 0.040000 single_fund_threshold, 0.070000 asset_class_threshold, 5000.00 min_trade_amount, 0.003000 min_trade_ratio, 0.320000 max_single_fund_weight, 0.420000 max_company_concentration, 0.560000 max_industry_concentration, 0.030000 cash_reserve_ratio, TIMESTAMP('2026-07-13 08:30:00') next_check_time
    UNION ALL SELECT 'ST2026002', '核心资产策略偏离阈值规则', 'THRESHOLD', 'MONTHLY', 0.050000, 0.045000, 0.080000, 6000.00, 0.004000, 0.330000, 0.440000, 0.580000, 0.030000, TIMESTAMP('2026-07-13 08:30:00')
    UNION ALL SELECT 'ST2026003', '低波固收策略季度再平衡规则', 'PERIODIC', 'QUARTERLY', 0.035000, 0.030000, 0.060000, 4000.00, 0.003000, 0.300000, 0.400000, 0.520000, 0.040000, TIMESTAMP('2026-09-13 08:30:00')
    UNION ALL SELECT 'ST2026004', '红利价值策略集中度控制规则', 'HYBRID', 'SEMI_ANNUAL', 0.055000, 0.050000, 0.085000, 8000.00, 0.004000, 0.340000, 0.450000, 0.600000, 0.025000, TIMESTAMP('2026-12-13 08:30:00')
    UNION ALL SELECT 'ST2026005', '全球配置策略年度再平衡规则', 'PERIODIC', 'ANNUAL', 0.060000, 0.055000, 0.090000, 7000.00, 0.004000, 0.330000, 0.460000, 0.580000, 0.030000, TIMESTAMP('2027-06-13 08:30:00')
    UNION ALL SELECT 'ST2026006', '成长精选FOF主动再平衡规则', 'MANUAL', 'MONTHLY', 0.060000, 0.055000, 0.090000, 7000.00, 0.004000, 0.350000, 0.460000, 0.620000, 0.025000, TIMESTAMP('2026-07-13 08:30:00')
    UNION ALL SELECT 'ST2026007', '现金增强策略流动性修正规则', 'THRESHOLD', 'WEEKLY', 0.025000, 0.020000, 0.050000, 3000.00, 0.002000, 0.280000, 0.380000, 0.500000, 0.080000, TIMESTAMP('2026-06-20 08:30:00')
    UNION ALL SELECT 'ST2026008', '养老稳健FOF季度监测规则', 'HYBRID', 'QUARTERLY', 0.040000, 0.035000, 0.070000, 5000.00, 0.003000, 0.310000, 0.420000, 0.560000, 0.040000, TIMESTAMP('2026-09-13 08:30:00')
    UNION ALL SELECT 'ST2026009', '科技创新FOF周度阈值规则', 'THRESHOLD', 'WEEKLY', 0.065000, 0.055000, 0.100000, 9000.00, 0.005000, 0.360000, 0.480000, 0.640000, 0.025000, TIMESTAMP('2026-06-20 08:30:00')
    UNION ALL SELECT 'ST2026010', '多资产稳健FOF月度再平衡规则', 'HYBRID', 'MONTHLY', 0.045000, 0.040000, 0.075000, 6000.00, 0.004000, 0.320000, 0.430000, 0.570000, 0.035000, TIMESTAMP('2026-07-13 08:30:00')
) seed
JOIN strategy s ON s.strategy_code = seed.strategy_code
ON DUPLICATE KEY UPDATE
    rebalance_mode = VALUES(rebalance_mode),
    cycle = VALUES(cycle),
    threshold_value = VALUES(threshold_value),
    deviation_threshold = VALUES(deviation_threshold),
    single_fund_threshold = VALUES(single_fund_threshold),
    asset_class_threshold = VALUES(asset_class_threshold),
    min_trade_amount = VALUES(min_trade_amount),
    min_trade_ratio = VALUES(min_trade_ratio),
    max_single_fund_weight = VALUES(max_single_fund_weight),
    max_company_concentration = VALUES(max_company_concentration),
    max_industry_concentration = VALUES(max_industry_concentration),
    cash_reserve_ratio = VALUES(cash_reserve_ratio),
    enabled = VALUES(enabled),
    status = VALUES(status),
    last_check_time = VALUES(last_check_time),
    next_check_time = VALUES(next_check_time),
    updated_at = CURRENT_TIMESTAMP,
    update_time = CURRENT_TIMESTAMP;

INSERT INTO strategy_holding_snapshot (
    strategy_id, snapshot_date, total_asset, cash_amount, fund_id, fund_nav,
    fund_share, market_value, actual_weight, target_weight, create_time
)
WITH RECURSIVE snap(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM snap WHERE n < 11
)
SELECT s.id,
       DATE_ADD('2025-07-13', INTERVAL snap.n MONTH),
       ROUND(1800000 + MOD(s.id, 17) * 65000 + snap.n * 18000, 2),
       ROUND((1800000 + MOD(s.id, 17) * 65000 + snap.n * 18000) * (0.032 + MOD(s.id + snap.n, 4) * 0.006), 2),
       f.id,
       COALESCE(f.latest_nav, 1.000000),
       ROUND(((1800000 + MOD(s.id, 17) * 65000 + snap.n * 18000)
              * GREATEST(0.001000, sh.target_weight + SIN((snap.n + sh.id) / 3) * 0.018))
             / GREATEST(COALESCE(f.latest_nav, 1.000000), 0.000001), 6),
       ROUND((1800000 + MOD(s.id, 17) * 65000 + snap.n * 18000)
              * GREATEST(0.001000, sh.target_weight + SIN((snap.n + sh.id) / 3) * 0.018), 2),
       ROUND(GREATEST(0.001000, sh.target_weight + SIN((snap.n + sh.id) / 3) * 0.018), 6),
       sh.target_weight,
       CURRENT_TIMESTAMP
FROM strategy s
JOIN snap ON 1 = 1
JOIN strategy_holding sh ON sh.strategy_id = s.id
JOIN fund f ON f.id = sh.fund_id
WHERE s.strategy_code BETWEEN 'ST2026001' AND 'ST2026010'
ON DUPLICATE KEY UPDATE
    total_asset = VALUES(total_asset),
    cash_amount = VALUES(cash_amount),
    fund_nav = VALUES(fund_nav),
    fund_share = VALUES(fund_share),
    market_value = VALUES(market_value),
    actual_weight = VALUES(actual_weight),
    target_weight = VALUES(target_weight);

INSERT INTO strategy_rebalance_check (
    strategy_id, rule_id, check_time, trigger_status, max_deviation,
    trigger_reason, total_asset, current_cash_ratio, create_time
)
WITH RECURSIVE chk(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM chk WHERE n < 2
)
SELECT s.id,
       r.id,
       TIMESTAMP(DATE_ADD('2026-06-01', INTERVAL chk.n * 5 + MOD(s.id, 4) DAY), MAKETIME(9 + chk.n, 10, 0)),
       CASE WHEN chk.n = 0 OR MOD(s.id, 3) = 0 THEN 'TRIGGERED' WHEN chk.n = 1 THEN 'SUGGESTED' ELSE 'NOT_TRIGGERED' END,
       ROUND(0.026 + MOD(s.id + chk.n, 7) * 0.007, 6),
       CASE
           WHEN chk.n = 0 THEN '单只基金权重偏离超过阈值；资产类别配置偏离目标区间'
           WHEN chk.n = 1 THEN '达到周期检查日；现金比例低于最低保留要求'
           ELSE '偏离仍在规则允许范围内'
       END,
       ROUND(1900000 + MOD(s.id, 19) * 52000 + chk.n * 35000, 2),
       ROUND(0.024 + MOD(s.id + chk.n, 5) * 0.008, 6),
       CURRENT_TIMESTAMP
FROM strategy s
JOIN chk ON 1 = 1
JOIN strategy_rebalance_rule r ON r.strategy_id = s.id
WHERE s.strategy_code BETWEEN 'ST2026001' AND 'ST2026010'
  AND r.rule_name IS NOT NULL;

INSERT INTO rebalance_task (
    task_no, task_name, product_id, strategy_id, rule_id, source_type, task_status,
    trigger_reason, status, total_asset, estimated_buy_amount, estimated_sell_amount,
    estimated_fee, operator_name, created_at, confirm_time, complete_time, updated_at,
    create_time, update_time
)
SELECT seed.task_no,
       seed.task_name,
       NULL,
       s.id,
       r.id,
       seed.source_type,
       seed.task_status,
       seed.trigger_reason,
       seed.task_status,
       seed.total_asset,
       seed.estimated_buy_amount,
       seed.estimated_sell_amount,
       seed.estimated_fee,
       seed.operator_name,
       seed.created_at,
       seed.confirm_time,
       seed.complete_time,
       CURRENT_TIMESTAMP,
       seed.created_at,
       CURRENT_TIMESTAMP
FROM (
    SELECT 'SRB20260613090101' task_no, '稳健增利策略月度再平衡任务' task_name, 'ST2026001' strategy_code, 'THRESHOLD' source_type, 'PENDING' task_status, '单只基金权重偏离超过阈值，建议恢复目标权重' trigger_reason, 2035000.00 total_asset, 185000.00 estimated_buy_amount, 176000.00 estimated_sell_amount, 361.00 estimated_fee, '运营经理' operator_name, TIMESTAMP('2026-06-13 09:01:00') created_at, NULL confirm_time, NULL complete_time
    UNION ALL SELECT 'SRB20260613090201', '核心资产策略偏离调整任务', 'ST2026002', 'THRESHOLD', 'CONFIRMED', '权益类资产偏离目标区间，已确认进入待交易处理', 2268000.00, 210000.00, 198000.00, 421.00, '投资顾问', TIMESTAMP('2026-06-13 09:02:00'), TIMESTAMP('2026-06-13 10:20:00'), NULL
    UNION ALL SELECT 'SRB20260613090301', '低波固收策略季度再平衡任务', 'ST2026003', 'PERIODIC', 'COMPLETED', '达到季度调仓日，模拟流程已完成', 2412000.00, 95000.00, 89000.00, 168.00, '运营经理', TIMESTAMP('2026-06-13 09:03:00'), TIMESTAMP('2026-06-13 10:10:00'), TIMESTAMP('2026-06-13 11:40:00')
    UNION ALL SELECT 'SRB20260613090401', '红利价值策略集中度调整任务', 'ST2026004', 'WARNING', 'PENDING', '基金公司集中度接近上限，建议分散持仓', 2146000.00, 168000.00, 160000.00, 318.00, '风险经理', TIMESTAMP('2026-06-13 09:04:00'), NULL, NULL
    UNION ALL SELECT 'SRB20260613090501', '全球配置策略年度再平衡任务', 'ST2026005', 'PERIODIC', 'DRAFT', '年度检查生成草稿，等待投资顾问复核', 2833000.00, 120000.00, 114000.00, 238.00, '投资顾问', TIMESTAMP('2026-06-13 09:05:00'), NULL, NULL
    UNION ALL SELECT 'SRB20260613090601', '成长精选FOF主动再平衡任务', 'ST2026006', 'MANUAL', 'REJECTED', '主动发起后发现买入金额低于组合约束', 1885000.00, 135000.00, 130000.00, 265.00, '运营经理', TIMESTAMP('2026-06-13 09:06:00'), NULL, NULL
    UNION ALL SELECT 'SRB20260613090701', '现金增强策略流动性修正任务', 'ST2026007', 'THRESHOLD', 'PENDING', '现金比例低于最低流动性要求', 3620000.00, 82000.00, 96000.00, 122.00, '风险经理', TIMESTAMP('2026-06-13 09:07:00'), NULL, NULL
    UNION ALL SELECT 'SRB20260613090801', '养老稳健FOF季度再平衡任务', 'ST2026008', 'HYBRID', 'CONFIRMED', '达到周期检查日并存在资产类别偏离', 2590000.00, 142000.00, 136000.00, 256.00, '投资顾问', TIMESTAMP('2026-06-13 09:08:00'), TIMESTAMP('2026-06-13 10:35:00'), NULL
    UNION ALL SELECT 'SRB20260613090901', '科技创新FOF周度阈值任务', 'ST2026009', 'THRESHOLD', 'PENDING', '高波动持仓偏离目标权重，建议降低集中度', 1740000.00, 196000.00, 188000.00, 398.00, '风险经理', TIMESTAMP('2026-06-13 09:09:00'), NULL, NULL
    UNION ALL SELECT 'SRB20260613091001', '多资产稳健FOF月度再平衡任务', 'ST2026010', 'HYBRID', 'CANCELLED', '市场快速波动，任务取消后等待下次检查', 2960000.00, 110000.00, 106000.00, 216.00, '运营经理', TIMESTAMP('2026-06-13 09:10:00'), NULL, NULL
    UNION ALL SELECT 'SRB20260613091101', '稳健增利策略现金比例修正任务', 'ST2026001', 'WARNING', 'PENDING', '现金比例低于最低保留要求，建议小幅卖出补足现金', 2048000.00, 72000.00, 88000.00, 126.00, '风险经理', TIMESTAMP('2026-06-13 09:11:00'), NULL, NULL
    UNION ALL SELECT 'SRB20260613091201', '核心资产策略行业集中度调整任务', 'ST2026002', 'WARNING', 'CONFIRMED', '行业集中度超过规则上限，已确认分散调整', 2295000.00, 155000.00, 150000.00, 301.00, '投资顾问', TIMESTAMP('2026-06-13 09:12:00'), TIMESTAMP('2026-06-13 10:55:00'), NULL
    UNION ALL SELECT 'SRB20260613091301', '低波固收策略手动优化任务', 'ST2026003', 'MANUAL', 'COMPLETED', '顾问手动发起久期结构优化，模拟流程已完成', 2440000.00, 68000.00, 65000.00, 94.00, '运营经理', TIMESTAMP('2026-06-13 09:13:00'), TIMESTAMP('2026-06-13 10:45:00'), TIMESTAMP('2026-06-13 12:05:00')
    UNION ALL SELECT 'SRB20260613091401', '红利价值策略阈值再平衡任务', 'ST2026004', 'THRESHOLD', 'PENDING', '单只基金权重超过上限，建议降低持仓', 2180000.00, 173000.00, 166000.00, 332.00, '风险经理', TIMESTAMP('2026-06-13 09:14:00'), NULL, NULL
    UNION ALL SELECT 'SRB20260613091501', '多资产稳健FOF周期检查任务', 'ST2026010', 'PERIODIC', 'DRAFT', '月度检查生成草稿，等待复核', 2988000.00, 102000.00, 97000.00, 197.00, '投资顾问', TIMESTAMP('2026-06-13 09:15:00'), NULL, NULL
) seed
JOIN strategy s ON s.strategy_code = seed.strategy_code
JOIN strategy_rebalance_rule r ON r.strategy_id = s.id AND r.rule_name IS NOT NULL
ON DUPLICATE KEY UPDATE
    task_name = VALUES(task_name),
    strategy_id = VALUES(strategy_id),
    rule_id = VALUES(rule_id),
    source_type = VALUES(source_type),
    task_status = VALUES(task_status),
    trigger_reason = VALUES(trigger_reason),
    status = VALUES(status),
    total_asset = VALUES(total_asset),
    estimated_buy_amount = VALUES(estimated_buy_amount),
    estimated_sell_amount = VALUES(estimated_sell_amount),
    estimated_fee = VALUES(estimated_fee),
    operator_name = VALUES(operator_name),
    confirm_time = VALUES(confirm_time),
    complete_time = VALUES(complete_time),
    updated_at = CURRENT_TIMESTAMP,
    update_time = CURRENT_TIMESTAMP;

INSERT INTO rebalance_task_detail (
    task_id, fund_id, current_weight, target_weight, weight_deviation,
    current_market_value, target_market_value, adjustment_direction, adjustment_amount,
    estimated_share, reason, old_weight, new_weight, diff_weight, trade_direction,
    estimate_amount, created_at, updated_at, create_time
)
SELECT rt.id,
       sh.fund_id,
       COALESCE(latest.actual_weight, sh.target_weight),
       sh.target_weight,
       ROUND(COALESCE(latest.actual_weight, sh.target_weight) - sh.target_weight, 6),
       ROUND(rt.total_asset * COALESCE(latest.actual_weight, sh.target_weight), 2),
       ROUND(rt.total_asset * sh.target_weight, 2),
       CASE
           WHEN sh.target_weight - COALESCE(latest.actual_weight, sh.target_weight) > 0.004 THEN 'BUY'
           WHEN sh.target_weight - COALESCE(latest.actual_weight, sh.target_weight) < -0.004 THEN 'SELL'
           ELSE 'HOLD'
       END,
       ROUND(ABS(rt.total_asset * (sh.target_weight - COALESCE(latest.actual_weight, sh.target_weight))), 2),
       ROUND(ABS(rt.total_asset * (sh.target_weight - COALESCE(latest.actual_weight, sh.target_weight))) / GREATEST(COALESCE(f.latest_nav, 1.000000), 0.000001), 6),
       CASE
           WHEN ABS(sh.target_weight - COALESCE(latest.actual_weight, sh.target_weight)) < 0.004 THEN '偏离较小，保持观察'
           WHEN sh.target_weight > COALESCE(latest.actual_weight, sh.target_weight) THEN '低配基金补足至目标权重'
           ELSE '高配基金降低至目标权重'
       END,
       COALESCE(latest.actual_weight, sh.target_weight),
       sh.target_weight,
       ROUND(sh.target_weight - COALESCE(latest.actual_weight, sh.target_weight), 6),
       CASE
           WHEN sh.target_weight - COALESCE(latest.actual_weight, sh.target_weight) > 0.004 THEN 'BUY'
           WHEN sh.target_weight - COALESCE(latest.actual_weight, sh.target_weight) < -0.004 THEN 'SELL'
           ELSE 'HOLD'
       END,
       ROUND(ABS(rt.total_asset * (sh.target_weight - COALESCE(latest.actual_weight, sh.target_weight))), 6),
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
FROM rebalance_task rt
JOIN strategy_holding sh ON sh.strategy_id = rt.strategy_id
JOIN fund f ON f.id = sh.fund_id
LEFT JOIN strategy_holding_snapshot latest ON latest.strategy_id = sh.strategy_id
    AND latest.fund_id = sh.fund_id
    AND latest.snapshot_date = (
        SELECT MAX(s2.snapshot_date)
        FROM strategy_holding_snapshot s2
        WHERE s2.strategy_id = sh.strategy_id
    )
WHERE rt.task_no BETWEEN 'SRB20260613090101' AND 'SRB20260613091501'
ON DUPLICATE KEY UPDATE
    current_weight = VALUES(current_weight),
    target_weight = VALUES(target_weight),
    weight_deviation = VALUES(weight_deviation),
    current_market_value = VALUES(current_market_value),
    target_market_value = VALUES(target_market_value),
    adjustment_direction = VALUES(adjustment_direction),
    adjustment_amount = VALUES(adjustment_amount),
    estimated_share = VALUES(estimated_share),
    reason = VALUES(reason),
    old_weight = VALUES(old_weight),
    new_weight = VALUES(new_weight),
    diff_weight = VALUES(diff_weight),
    trade_direction = VALUES(trade_direction),
    estimate_amount = VALUES(estimate_amount),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO rebalance_comparison_snapshot (
    task_id, fund_id, before_weight, after_weight, target_weight,
    before_market_value, after_market_value, create_time
)
SELECT task_id,
       fund_id,
       current_weight,
       CASE
           WHEN adjustment_direction = 'BUY' THEN ROUND(current_weight + LEAST(ABS(weight_deviation), 0.025000), 6)
           WHEN adjustment_direction = 'SELL' THEN ROUND(current_weight - LEAST(ABS(weight_deviation), 0.025000), 6)
           ELSE current_weight
       END,
       target_weight,
       current_market_value,
       CASE
           WHEN adjustment_direction = 'BUY' THEN ROUND(current_market_value + adjustment_amount, 2)
           WHEN adjustment_direction = 'SELL' THEN ROUND(GREATEST(0, current_market_value - adjustment_amount), 2)
           ELSE current_market_value
       END,
       CURRENT_TIMESTAMP
FROM rebalance_task_detail
WHERE task_id IN (SELECT id FROM rebalance_task WHERE task_no BETWEEN 'SRB20260613090101' AND 'SRB20260613091501')
ON DUPLICATE KEY UPDATE
    before_weight = VALUES(before_weight),
    after_weight = VALUES(after_weight),
    target_weight = VALUES(target_weight),
    before_market_value = VALUES(before_market_value),
    after_market_value = VALUES(after_market_value);

INSERT INTO strategy_monitor_rule (
    strategy_id, rule_name, monitor_type, warning_level, threshold_value,
    comparison_operator, consecutive_days, enabled, create_time, update_time
)
SELECT s.id,
       CONCAT(seed.rule_prefix, seed.rule_name),
       seed.monitor_type,
       seed.warning_level,
       seed.threshold_value,
       seed.comparison_operator,
       seed.consecutive_days,
       1,
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
FROM strategy s
JOIN (
    SELECT '最大回撤' rule_name, 'DRAWDOWN_LIMIT' monitor_type, 'HIGH' warning_level, 0.080000 threshold_value, 'GT' comparison_operator, 1 consecutive_days, '' rule_prefix
    UNION ALL SELECT '波动率', 'VOLATILITY_LIMIT', 'MEDIUM', 0.160000, 'GT', 1, ''
    UNION ALL SELECT '单基金集中度', 'FUND_CONCENTRATION', 'MEDIUM', 0.330000, 'GT', 1, ''
    UNION ALL SELECT '资产偏离', 'ASSET_DEVIATION', 'MEDIUM', 0.080000, 'ABS_GT', 1, ''
    UNION ALL SELECT '现金比例', 'CASH_SHORTAGE', 'LOW', 0.030000, 'LT', 1, ''
) seed ON 1 = 1
WHERE s.strategy_code BETWEEN 'ST2026001' AND 'ST2026010'
ON DUPLICATE KEY UPDATE
    rule_name = VALUES(rule_name),
    warning_level = VALUES(warning_level),
    threshold_value = VALUES(threshold_value),
    comparison_operator = VALUES(comparison_operator),
    consecutive_days = VALUES(consecutive_days),
    enabled = VALUES(enabled),
    update_time = CURRENT_TIMESTAMP;

INSERT INTO strategy_warning (
    warning_no, strategy_id, monitor_rule_id, warning_type, warning_level,
    warning_title, warning_content, warning_message, metric_value, threshold_value,
    warning_status, status, trigger_time, warning_time, handler_name,
    handled_at, handle_opinion, created_at, updated_at, create_time, update_time
)
SELECT seed.warning_no,
       s.id,
       smr.id,
       seed.warning_type,
       seed.warning_level,
       seed.warning_title,
       seed.warning_content,
       seed.warning_content,
       seed.metric_value,
       seed.threshold_value,
       seed.warning_status,
       seed.warning_status,
       seed.trigger_time,
       seed.trigger_time,
       seed.handler_name,
       seed.handled_at,
       seed.handle_opinion,
       seed.trigger_time,
       CURRENT_TIMESTAMP,
       seed.trigger_time,
       CURRENT_TIMESTAMP
FROM (
    SELECT 'SW202606130001' warning_no, 'ST2026001' strategy_code, 'DRAWDOWN_LIMIT' warning_type, 'HIGH' warning_level, '策略最大回撤超过预警阈值' warning_title, '近阶段回撤扩大，需要复核权益仓位和再平衡节奏。' warning_content, 0.092000 metric_value, 0.080000 threshold_value, 'OPEN' warning_status, TIMESTAMP('2026-06-13 08:10:00') trigger_time, NULL handler_name, NULL handled_at, NULL handle_opinion
    UNION ALL SELECT 'SW202606130002', 'ST2026001', 'CASH_SHORTAGE', 'MEDIUM', '现金比例低于最低流动性要求', '组合现金留存不足，建议通过小额卖出补足流动性。', 0.018000, 0.030000, 'ACKNOWLEDGED', TIMESTAMP('2026-06-13 08:20:00'), '运营经理', TIMESTAMP('2026-06-13 09:15:00'), '已确认，将结合再平衡建议处理。'
    UNION ALL SELECT 'SW202606130003', 'ST2026001', 'ASSET_DEVIATION', 'MEDIUM', '资产类别配置偏离目标区间', '权益类资产实际占比高于目标区间，需要关注组合波动。', 0.091000, 0.080000, 'PROCESSING', TIMESTAMP('2026-06-13 08:30:00'), '投资顾问', TIMESTAMP('2026-06-13 09:35:00'), '正在生成再平衡方案。'
    UNION ALL SELECT 'SW202606130004', 'ST2026002', 'FUND_CONCENTRATION', 'MEDIUM', '单只基金权重超过集中度上限', '核心持仓权重偏高，需要分散至同类低相关基金。', 0.356000, 0.330000, 'OPEN', TIMESTAMP('2026-06-13 08:40:00'), NULL, NULL, NULL
    UNION ALL SELECT 'SW202606130005', 'ST2026002', 'INDUSTRY_CONCENTRATION', 'HIGH', '行业集中度超过规则上限', '权益持仓集中在单一主题，建议降低主题暴露。', 0.642000, 0.600000, 'RESOLVED', TIMESTAMP('2026-06-12 16:20:00'), '风险经理', TIMESTAMP('2026-06-13 09:05:00'), '已通过确认后的再平衡任务降低集中度。'
    UNION ALL SELECT 'SW202606130006', 'ST2026002', 'REBALANCE_REQUIRED', 'MEDIUM', '建议执行再平衡检查', '多项偏离同时触发，建议创建策略再平衡任务。', 0.073000, 0.050000, 'CLOSED', TIMESTAMP('2026-06-12 17:10:00'), '运营经理', TIMESTAMP('2026-06-13 09:45:00'), '任务已创建，预警关闭。'
    UNION ALL SELECT 'SW202606130007', 'ST2026003', 'VOLATILITY_LIMIT', 'LOW', '波动率接近预警阈值', '固收组合波动抬升，需观察信用债基金表现。', 0.071000, 0.070000, 'ACKNOWLEDGED', TIMESTAMP('2026-06-13 08:50:00'), '投资顾问', TIMESTAMP('2026-06-13 09:25:00'), '已确认并纳入日内监控。'
    UNION ALL SELECT 'SW202606130008', 'ST2026003', 'NAV_MISSING', 'MEDIUM', '基金净值连续三日未更新', '部分成分基金净值更新延迟，影响当日偏离计算。', 3.000000, 2.000000, 'PROCESSING', TIMESTAMP('2026-06-12 15:40:00'), '运营经理', TIMESTAMP('2026-06-13 09:30:00'), '正在核对净值源。'
    UNION ALL SELECT 'SW202606130009', 'ST2026003', 'COMPANY_CONCENTRATION', 'LOW', '基金公司集中度接近上限', '同一基金公司产品占比提升，建议后续替换为同类基金。', 0.386000, 0.400000, 'IGNORED', TIMESTAMP('2026-06-11 14:10:00'), '风险经理', TIMESTAMP('2026-06-12 10:10:00'), '短期仍在规则容忍范围内，暂不处理。'
    UNION ALL SELECT 'SW202606130010', 'ST2026004', 'RETURN_DROP', 'MEDIUM', '近月收益明显回落', '红利风格阶段性承压，需要复核因子暴露。', -0.032000, -0.020000, 'OPEN', TIMESTAMP('2026-06-13 09:00:00'), NULL, NULL, NULL
    UNION ALL SELECT 'SW202606130011', 'ST2026004', 'FUND_CONCENTRATION', 'HIGH', '单只基金权重超过集中度上限', '高配基金贡献主要波动，需要降低单基金风险。', 0.371000, 0.340000, 'PROCESSING', TIMESTAMP('2026-06-13 09:05:00'), '投资顾问', TIMESTAMP('2026-06-13 09:55:00'), '正在模拟调仓前后差异。'
    UNION ALL SELECT 'SW202606130012', 'ST2026004', 'ASSET_DEVIATION', 'MEDIUM', '权益类资产比例偏离目标区间', '权益类资产超出目标上沿，组合回撤压力上升。', 0.088000, 0.085000, 'ACKNOWLEDGED', TIMESTAMP('2026-06-12 18:25:00'), '风险经理', TIMESTAMP('2026-06-13 08:50:00'), '已确认，待调仓任务处理。'
    UNION ALL SELECT 'SW202606130013', 'ST2026005', 'COMPANY_CONCENTRATION', 'MEDIUM', '基金公司集中度超过上限', '全球配置策略中同一管理人产品占比较高。', 0.472000, 0.460000, 'OPEN', TIMESTAMP('2026-06-13 09:10:00'), NULL, NULL, NULL
    UNION ALL SELECT 'SW202606130014', 'ST2026005', 'RISK_LEVEL_CHANGE', 'LOW', '成分基金风险等级发生变化', '海外资产基金风险等级上调，需要复核适配性。', 4.000000, 3.000000, 'RESOLVED', TIMESTAMP('2026-06-12 11:20:00'), '运营经理', TIMESTAMP('2026-06-12 16:30:00'), '已确认风险等级仍在策略范围内。'
    UNION ALL SELECT 'SW202606130015', 'ST2026005', 'DRAWDOWN_LIMIT', 'MEDIUM', '阶段回撤接近阈值', '海外资产波动导致回撤扩大，建议观察汇率影响。', 0.064000, 0.060000, 'CLOSED', TIMESTAMP('2026-06-11 10:15:00'), '风险经理', TIMESTAMP('2026-06-12 09:40:00'), '复核后风险可控，关闭预警。'
    UNION ALL SELECT 'SW202606130016', 'ST2026006', 'VOLATILITY_LIMIT', 'HIGH', '策略波动率超过预警阈值', '成长精选FOF波动明显上升，需要降低高波动基金占比。', 0.181000, 0.160000, 'OPEN', TIMESTAMP('2026-06-13 09:20:00'), NULL, NULL, NULL
    UNION ALL SELECT 'SW202606130017', 'ST2026006', 'INDUSTRY_CONCENTRATION', 'MEDIUM', '主题基金集中度偏高', '成长主题基金占比抬升，建议增加均衡类基金。', 0.636000, 0.620000, 'ACKNOWLEDGED', TIMESTAMP('2026-06-13 09:25:00'), '投资顾问', TIMESTAMP('2026-06-13 10:00:00'), '已确认并准备主动再平衡。'
    UNION ALL SELECT 'SW202606130018', 'ST2026006', 'REBALANCE_REQUIRED', 'MEDIUM', '建议生成再平衡方案', '基金偏离与波动预警同时出现，建议主动调整。', 0.067000, 0.060000, 'PROCESSING', TIMESTAMP('2026-06-13 09:30:00'), '运营经理', TIMESTAMP('2026-06-13 10:05:00'), '方案已生成，待复核。'
    UNION ALL SELECT 'SW202606130019', 'ST2026007', 'CASH_SHORTAGE', 'HIGH', '现金比例低于最低保留要求', '现金增强策略流动性垫不足，应优先补足现金。', 0.041000, 0.080000, 'OPEN', TIMESTAMP('2026-06-13 09:35:00'), NULL, NULL, NULL
    UNION ALL SELECT 'SW202606130020', 'ST2026007', 'NAV_MISSING', 'LOW', '净值更新延迟', '货币基金净值更新晚于监控时间，暂按最近净值计算。', 1.000000, 1.000000, 'IGNORED', TIMESTAMP('2026-06-12 13:30:00'), '运营经理', TIMESTAMP('2026-06-12 15:00:00'), '延迟不影响策略判断，忽略本次提醒。'
    UNION ALL SELECT 'SW202606130021', 'ST2026007', 'ASSET_DEVIATION', 'LOW', '现金管理资产偏离目标', '现金管理资产占比低于目标，需要小幅调整。', 0.052000, 0.050000, 'RESOLVED', TIMESTAMP('2026-06-12 10:45:00'), '投资顾问', TIMESTAMP('2026-06-12 17:20:00'), '已通过模拟再平衡修正。'
    UNION ALL SELECT 'SW202606130022', 'ST2026008', 'DRAWDOWN_LIMIT', 'MEDIUM', '养老稳健策略回撤扩大', '养老稳健FOF回撤超过内部观察阈值。', 0.051000, 0.040000, 'OPEN', TIMESTAMP('2026-06-13 09:40:00'), NULL, NULL, NULL
    UNION ALL SELECT 'SW202606130023', 'ST2026008', 'COMPANY_CONCENTRATION', 'MEDIUM', '基金公司集中度接近上限', '同一基金公司养老目标基金占比偏高。', 0.431000, 0.420000, 'ACKNOWLEDGED', TIMESTAMP('2026-06-13 09:45:00'), '风险经理', TIMESTAMP('2026-06-13 10:15:00'), '已确认，等待下一次调仓窗口。'
    UNION ALL SELECT 'SW202606130024', 'ST2026008', 'REBALANCE_REQUIRED', 'LOW', '周期检查建议调仓', '季度周期检查触发轻微偏离修正建议。', 0.044000, 0.040000, 'CLOSED', TIMESTAMP('2026-06-11 09:30:00'), '运营经理', TIMESTAMP('2026-06-11 16:00:00'), '已纳入季度任务。'
    UNION ALL SELECT 'SW202606130025', 'ST2026009', 'VOLATILITY_LIMIT', 'HIGH', '科技创新策略波动率超限', '科技主题暴露较高，组合波动率超过阈值。', 0.196000, 0.160000, 'OPEN', TIMESTAMP('2026-06-13 09:50:00'), NULL, NULL, NULL
    UNION ALL SELECT 'SW202606130026', 'ST2026009', 'FUND_CONCENTRATION', 'HIGH', '高波动基金持仓过于集中', '单只科技基金权重超过策略集中度上限。', 0.382000, 0.360000, 'PROCESSING', TIMESTAMP('2026-06-13 09:55:00'), '投资顾问', TIMESTAMP('2026-06-13 10:25:00'), '正在降低单基金暴露。'
    UNION ALL SELECT 'SW202606130027', 'ST2026009', 'RETURN_DROP', 'MEDIUM', '近月收益回落', '科技成长风格短期调整，近月收益低于观察阈值。', -0.041000, -0.020000, 'ACKNOWLEDGED', TIMESTAMP('2026-06-12 14:20:00'), '风险经理', TIMESTAMP('2026-06-12 16:40:00'), '已确认，继续跟踪。'
    UNION ALL SELECT 'SW202606130028', 'ST2026010', 'ASSET_DEVIATION', 'MEDIUM', '多资产配置偏离目标', '权益与固收资产同时偏离目标，需要综合调整。', 0.082000, 0.075000, 'OPEN', TIMESTAMP('2026-06-13 10:00:00'), NULL, NULL, NULL
    UNION ALL SELECT 'SW202606130029', 'ST2026010', 'CASH_SHORTAGE', 'LOW', '现金比例略低于要求', '现金留存低于规则要求，建议在月度检查中修正。', 0.029000, 0.035000, 'RESOLVED', TIMESTAMP('2026-06-12 12:10:00'), '运营经理', TIMESTAMP('2026-06-12 18:00:00'), '已在月度任务草稿中补充现金约束。'
    UNION ALL SELECT 'SW202606130030', 'ST2026010', 'DRAWDOWN_LIMIT', 'MEDIUM', '最大回撤超过预警阈值', '多资产组合回撤扩大，建议复核资产相关性。', 0.052000, 0.045000, 'CLOSED', TIMESTAMP('2026-06-11 11:10:00'), '风险经理', TIMESTAMP('2026-06-12 10:35:00'), '复核后已关闭，保持观察。'
) seed
JOIN strategy s ON s.strategy_code = seed.strategy_code
LEFT JOIN strategy_monitor_rule smr ON smr.strategy_id = s.id AND smr.monitor_type = seed.warning_type
ON DUPLICATE KEY UPDATE
    monitor_rule_id = VALUES(monitor_rule_id),
    warning_type = VALUES(warning_type),
    warning_level = VALUES(warning_level),
    warning_title = VALUES(warning_title),
    warning_content = VALUES(warning_content),
    warning_message = VALUES(warning_message),
    metric_value = VALUES(metric_value),
    threshold_value = VALUES(threshold_value),
    warning_status = VALUES(warning_status),
    status = VALUES(status),
    trigger_time = VALUES(trigger_time),
    warning_time = VALUES(warning_time),
    handler_name = VALUES(handler_name),
    handled_at = VALUES(handled_at),
    handle_opinion = VALUES(handle_opinion),
    updated_at = CURRENT_TIMESTAMP,
    update_time = CURRENT_TIMESTAMP;

INSERT INTO strategy_warning_handle_log (
    warning_id, before_status, after_status, operation, opinion, operator_name, create_time
)
SELECT sw.id,
       'OPEN',
       sw.warning_status,
       CASE sw.warning_status
           WHEN 'ACKNOWLEDGED' THEN 'acknowledge'
           WHEN 'PROCESSING' THEN 'process'
           WHEN 'RESOLVED' THEN 'resolve'
           WHEN 'IGNORED' THEN 'ignore'
           WHEN 'CLOSED' THEN 'close'
           ELSE 'acknowledge'
       END,
       COALESCE(sw.handle_opinion, '已记录处理动作。'),
       COALESCE(sw.handler_name, '运营经理'),
       DATE_ADD(sw.trigger_time, INTERVAL 45 MINUTE)
FROM strategy_warning sw
WHERE sw.warning_no BETWEEN 'SW202606130001' AND 'SW202606130030'
  AND sw.warning_status <> 'OPEN';
