SET NAMES utf8mb4;

ALTER TABLE factor
    ADD COLUMN factor_category VARCHAR(64) DEFAULT NULL AFTER factor_type,
    ADD COLUMN data_source VARCHAR(128) DEFAULT NULL AFTER source_type,
    ADD COLUMN value_unit VARCHAR(32) DEFAULT NULL AFTER data_source,
    ADD COLUMN calculation_frequency VARCHAR(32) DEFAULT NULL AFTER value_unit,
    ADD COLUMN applicable_scope VARCHAR(500) DEFAULT NULL AFTER description;

ALTER TABLE factor_value
    ADD COLUMN source_batch VARCHAR(128) DEFAULT NULL AFTER factor_value;

ALTER TABLE factor_import_log
    ADD COLUMN operator_name VARCHAR(64) DEFAULT NULL AFTER error_message,
    ADD COLUMN finish_time DATETIME DEFAULT NULL AFTER created_by;

CREATE TABLE IF NOT EXISTS factor_data_source (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    source_name VARCHAR(128) NOT NULL,
    source_type VARCHAR(64) NOT NULL,
    config_summary VARCHAR(500) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    last_sync_time DATETIME DEFAULT NULL,
    description VARCHAR(500) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_factor_data_source_name (source_name),
    KEY idx_factor_data_source_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO factor_data_source (source_name, source_type, config_summary, status, last_sync_time, description)
VALUES
    ('内部研究库', 'DATABASE', '从基金研究库读取净值、持仓、收益和风险指标', 'ACTIVE', '2026-06-12 09:20:00', '用于日常投研分析的数据源'),
    ('月度因子文件', 'CSV', '按月上传收益、风险、规模和稳定性因子', 'ACTIVE', '2026-06-12 09:30:00', '用于补充人工校验后的因子值'),
    ('组合风控库', 'DATABASE', '同步组合构建所需的风险与流动性指标', 'ACTIVE', '2026-06-12 09:40:00', '用于风控评估场景'),
    ('研究脚本结果库', 'SCRIPT', '保存内部脚本计算后的风格和质量因子', 'ACTIVE', '2026-06-12 09:50:00', '用于研究画像展示')
ON DUPLICATE KEY UPDATE
    source_type = VALUES(source_type),
    config_summary = VALUES(config_summary),
    status = VALUES(status),
    last_sync_time = VALUES(last_sync_time),
    description = VALUES(description),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO factor (
    factor_code, factor_name, factor_type, factor_category, target_type, source_type,
    data_source, value_unit, calculation_frequency, formula, description, applicable_scope, status
)
VALUES
    ('RET_1M', '近1月收益率', 'BASIC', 'RETURN', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '衡量基金最近一个月的累计收益表现。', '基金筛选、收益跟踪、组合复盘', 'ACTIVE'),
    ('RET_3M', '近3月收益率', 'BASIC', 'RETURN', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '衡量基金最近三个月的累计收益表现。', '基金筛选、收益跟踪、组合复盘', 'ACTIVE'),
    ('RET_6M', '近6月收益率', 'BASIC', 'RETURN', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '衡量基金最近六个月的累计收益表现。', '基金筛选、收益跟踪、组合复盘', 'ACTIVE'),
    ('RET_1Y', '近1年收益率', 'BASIC', 'RETURN', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '衡量基金最近一年的累计收益表现。', '基金筛选、收益跟踪、组合复盘', 'ACTIVE'),
    ('ANNUAL_RETURN', '年化收益率', 'BASIC', 'RETURN', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '按观察期收益折算得到的年化收益水平。', '基金筛选、收益评估', 'ACTIVE'),
    ('EXCESS_RETURN', '超额收益率', 'BASIC', 'RETURN', 'FUND', 'SCRIPT', '研究脚本结果库', '百分比', '月频', NULL, '相对同类基准的超额收益表现。', '基金筛选、归因分析', 'ACTIVE'),
    ('VOL_1Y', '年化波动率', 'BASIC', 'RISK', 'FUND', 'DATABASE', '组合风控库', '百分比', '月频', NULL, '衡量基金净值在一年观察期内的波动程度。', '风险评估、组合构建', 'ACTIVE'),
    ('MAX_DRAWDOWN', '最大回撤', 'BASIC', 'RISK', 'FUND', 'DATABASE', '组合风控库', '百分比', '月频', NULL, '衡量观察期内净值从高点回落的最大幅度。', '风险评估、组合构建', 'ACTIVE'),
    ('DOWNSIDE_VOL', '下行波动率', 'BASIC', 'RISK', 'FUND', 'DATABASE', '组合风控库', '百分比', '月频', NULL, '衡量负收益方向的净值波动水平。', '风险评估、组合构建', 'ACTIVE'),
    ('VAR_95', 'VaR风险值', 'BASIC', 'RISK', 'FUND', 'SCRIPT', '组合风控库', '百分比', '月频', NULL, '以95%置信水平估计潜在损失。', '风险评估、压力观察', 'ACTIVE'),
    ('RETURN_DRAWDOWN', '收益回撤比', 'BASIC', 'RISK', 'FUND', 'SCRIPT', '组合风控库', '小数', '月频', NULL, '衡量收益相对最大回撤的补偿水平。', '风险收益比较', 'ACTIVE'),
    ('RISK_EXPOSURE', '风险暴露度', 'BASIC', 'RISK', 'FUND', 'SCRIPT', '组合风控库', '评分', '月频', NULL, '综合衡量基金对主要风险因子的暴露水平。', '风险画像、组合约束', 'ACTIVE'),
    ('SHARPE_1Y', '夏普比率', 'BASIC', 'RISK_ADJUSTED', 'FUND', 'SCRIPT', '研究脚本结果库', '小数', '月频', NULL, '衡量单位总波动对应的超额收益。', '基金横向比较、组合筛选', 'ACTIVE'),
    ('SORTINO_1Y', '索提诺比率', 'BASIC', 'RISK_ADJUSTED', 'FUND', 'SCRIPT', '研究脚本结果库', '小数', '月频', NULL, '衡量单位下行风险对应的超额收益。', '基金横向比较、组合筛选', 'ACTIVE'),
    ('CALMAR_1Y', '卡玛比率', 'BASIC', 'RISK_ADJUSTED', 'FUND', 'SCRIPT', '研究脚本结果库', '小数', '月频', NULL, '衡量年化收益相对最大回撤的表现。', '风险收益比较', 'ACTIVE'),
    ('INFO_RATIO', '信息比率', 'BASIC', 'RISK_ADJUSTED', 'FUND', 'SCRIPT', '研究脚本结果库', '小数', '月频', NULL, '衡量主动收益相对跟踪误差的表现。', '主动管理能力评价', 'ACTIVE'),
    ('TREYNOR_RATIO', '特雷诺比率', 'BASIC', 'RISK_ADJUSTED', 'FUND', 'SCRIPT', '研究脚本结果库', '小数', '月频', NULL, '衡量单位系统性风险带来的收益补偿。', '风险收益比较', 'ACTIVE'),
    ('FUND_SCALE', '基金规模', 'BASIC', 'SCALE', 'FUND', 'DATABASE', '内部研究库', '金额', '月频', NULL, '统计基金最新管理规模。', '规模筛选、流动性评估', 'ACTIVE'),
    ('SCALE_GROWTH', '规模变化率', 'BASIC', 'SCALE', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '衡量基金规模在观察期内的变化。', '规模筛选、资金流观察', 'ACTIVE'),
    ('AVG_TURNOVER', '日均成交额', 'BASIC', 'SCALE', 'FUND', 'DATABASE', '内部研究库', '金额', '月频', NULL, '统计基金相关交易资产的日均成交额。', '流动性评估', 'ACTIVE'),
    ('SUB_REDEEM_ACTIVITY', '申赎活跃度', 'BASIC', 'SCALE', 'FUND', 'CSV', '月度因子文件', '评分', '月频', NULL, '衡量基金申购赎回行为的活跃程度。', '流动性评估、运营观察', 'ACTIVE'),
    ('INSTITUTION_HOLD_RATIO', '机构持有比例', 'BASIC', 'SCALE', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '统计机构投资者持有份额占比。', '投资者结构分析', 'ACTIVE'),
    ('GROWTH_FACTOR', '成长因子', 'BASIC', 'STYLE', 'FUND', 'SCRIPT', '研究脚本结果库', '评分', '月频', NULL, '衡量基金持仓或收益特征中的成长属性。', '风格画像、组合搭配', 'ACTIVE'),
    ('VALUE_FACTOR', '价值因子', 'BASIC', 'STYLE', 'FUND', 'SCRIPT', '研究脚本结果库', '评分', '月频', NULL, '衡量基金持仓或收益特征中的价值属性。', '风格画像、组合搭配', 'ACTIVE'),
    ('DIVIDEND_FACTOR', '红利因子', 'BASIC', 'STYLE', 'FUND', 'SCRIPT', '研究脚本结果库', '评分', '月频', NULL, '衡量基金持仓或收益特征中的红利属性。', '风格画像、组合搭配', 'ACTIVE'),
    ('QUALITY_FACTOR', '质量因子', 'BASIC', 'STYLE', 'FUND', 'SCRIPT', '研究脚本结果库', '评分', '月频', NULL, '衡量基金持仓或收益特征中的质量属性。', '风格画像、组合搭配', 'ACTIVE'),
    ('MOMENTUM_FACTOR', '动量因子', 'BASIC', 'STYLE', 'FUND', 'SCRIPT', '研究脚本结果库', '评分', '月频', NULL, '衡量基金净值或持仓风格的动量特征。', '风格画像、趋势筛选', 'ACTIVE'),
    ('LOW_VOL_FACTOR', '低波动因子', 'BASIC', 'STYLE', 'FUND', 'SCRIPT', '研究脚本结果库', '评分', '月频', NULL, '衡量基金风格中的低波动属性。', '防御配置、风格画像', 'ACTIVE'),
    ('STOCK_POSITION', '股票仓位', 'BASIC', 'HOLDING', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '统计基金股票资产占基金资产比例。', '资产配置、风险评估', 'ACTIVE'),
    ('BOND_POSITION', '债券仓位', 'BASIC', 'HOLDING', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '统计基金债券资产占基金资产比例。', '资产配置、风险评估', 'ACTIVE'),
    ('CASH_RATIO', '现金比例', 'BASIC', 'HOLDING', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '统计基金现金资产占基金资产比例。', '流动性评估、资产配置', 'ACTIVE'),
    ('TOP10_HOLD_CONCENTRATION', '前十大持仓集中度', 'BASIC', 'HOLDING', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '统计前十大重仓资产占比。', '集中度风险评估', 'ACTIVE'),
    ('INDUSTRY_CONCENTRATION', '行业集中度', 'BASIC', 'HOLDING', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '衡量基金行业分布的集中程度。', '集中度风险评估', 'ACTIVE'),
    ('TURNOVER_RATE', '换手率', 'BASIC', 'HOLDING', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '衡量基金持仓调整频率。', '交易活跃度分析', 'ACTIVE'),
    ('MANAGER_TENURE', '基金经理任职年限', 'BASIC', 'STABILITY', 'FUND', 'DATABASE', '内部研究库', '天数', '月频', NULL, '统计现任基金经理管理该基金的任职天数。', '稳定性评价', 'ACTIVE'),
    ('MANAGER_CHANGE_COUNT', '基金经理变更次数', 'BASIC', 'STABILITY', 'FUND', 'DATABASE', '内部研究库', '次数', '月频', NULL, '统计观察期内基金经理变更次数。', '稳定性评价', 'ACTIVE'),
    ('POSITIVE_RETURN_MONTHS', '连续正收益月份', 'BASIC', 'STABILITY', 'FUND', 'DATABASE', '内部研究库', '次数', '月频', NULL, '统计基金连续取得正收益的月份数。', '稳定性评价、收益质量分析', 'ACTIVE'),
    ('NAV_HIGH_RATIO', '净值创新高比例', 'BASIC', 'STABILITY', 'FUND', 'DATABASE', '内部研究库', '百分比', '月频', NULL, '统计观察期内净值创新高的日期占比。', '趋势稳定性分析', 'ACTIVE'),
    ('RETURN_STABILITY', '收益稳定性', 'BASIC', 'STABILITY', 'FUND', 'SCRIPT', '研究脚本结果库', '评分', '月频', NULL, '综合衡量基金收益序列的稳定程度。', '稳定性评价、组合构建', 'ACTIVE'),
    ('DRAWDOWN_RECOVERY_DAYS', '回撤修复天数', 'BASIC', 'STABILITY', 'FUND', 'SCRIPT', '组合风控库', '天数', '月频', NULL, '统计基金从主要回撤中恢复所需天数。', '风险修复能力分析', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    factor_name = VALUES(factor_name),
    factor_type = VALUES(factor_type),
    factor_category = VALUES(factor_category),
    target_type = VALUES(target_type),
    source_type = VALUES(source_type),
    data_source = VALUES(data_source),
    value_unit = VALUES(value_unit),
    calculation_frequency = VALUES(calculation_frequency),
    formula = VALUES(formula),
    description = VALUES(description),
    applicable_scope = VALUES(applicable_scope),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO factor_tree (tree_code, tree_name, scene_code, description, status)
VALUES
    ('SELECT_FUND_TREE', '基金筛选因子树', 'SELECT_FUND', '用于基金筛选和研究分析的基础因子树。', 'ACTIVE'),
    ('QUANT_RESEARCH_TREE', '量化投研因子树', 'QUANT_RESEARCH', '用于量化研究和横向比较的因子树。', 'ACTIVE'),
    ('RISK_EVALUATION_TREE', '风险评价因子树', 'RISK_EVALUATION', '用于风险评价、压力观察和集中度分析。', 'ACTIVE'),
    ('PORTFOLIO_BUILD_TREE', '组合构建因子树', 'PORTFOLIO_BUILD', '用于组合构建、资产搭配和后续监控。', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    tree_name = VALUES(tree_name),
    scene_code = VALUES(scene_code),
    description = VALUES(description),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO factor_tree_node (tree_id, parent_id, node_name, node_type, factor_id, sort_no)
SELECT t.id, NULL, n.node_name, 'CATEGORY', NULL, n.sort_no
FROM factor_tree t
JOIN (
    SELECT 'SELECT_FUND_TREE' tree_code, '收益能力' node_name, 1 sort_no UNION ALL
    SELECT 'SELECT_FUND_TREE', '风险控制', 2 UNION ALL
    SELECT 'SELECT_FUND_TREE', '稳定性观察', 3 UNION ALL
    SELECT 'SELECT_FUND_TREE', '持仓结构', 4 UNION ALL
    SELECT 'SELECT_FUND_TREE', '规模流动性', 5 UNION ALL
    SELECT 'QUANT_RESEARCH_TREE', '量化收益', 1 UNION ALL
    SELECT 'QUANT_RESEARCH_TREE', '风险收益', 2 UNION ALL
    SELECT 'QUANT_RESEARCH_TREE', '风格暴露', 3 UNION ALL
    SELECT 'QUANT_RESEARCH_TREE', '动量质量', 4 UNION ALL
    SELECT 'QUANT_RESEARCH_TREE', '估值红利', 5 UNION ALL
    SELECT 'RISK_EVALUATION_TREE', '波动风险', 1 UNION ALL
    SELECT 'RISK_EVALUATION_TREE', '回撤风险', 2 UNION ALL
    SELECT 'RISK_EVALUATION_TREE', '流动性风险', 3 UNION ALL
    SELECT 'RISK_EVALUATION_TREE', '集中度风险', 4 UNION ALL
    SELECT 'RISK_EVALUATION_TREE', '管理人稳定', 5 UNION ALL
    SELECT 'PORTFOLIO_BUILD_TREE', '核心筛选', 1 UNION ALL
    SELECT 'PORTFOLIO_BUILD_TREE', '卫星增强', 2 UNION ALL
    SELECT 'PORTFOLIO_BUILD_TREE', '防御配置', 3 UNION ALL
    SELECT 'PORTFOLIO_BUILD_TREE', '流动性配置', 4 UNION ALL
    SELECT 'PORTFOLIO_BUILD_TREE', '组合监控', 5
) n ON n.tree_code = t.tree_code
WHERE NOT EXISTS (
    SELECT 1 FROM factor_tree_node e
    WHERE e.tree_id = t.id AND e.parent_id IS NULL AND e.node_name = n.node_name
);

INSERT INTO factor_tree_node (tree_id, parent_id, node_name, node_type, factor_id, sort_no)
SELECT parent.tree_id, parent.id, f.factor_name, 'FACTOR', f.id, x.sort_no
FROM factor_tree_node parent
JOIN factor_tree tree ON tree.id = parent.tree_id
JOIN (
    SELECT 'SELECT_FUND_TREE' tree_code, '收益能力' parent_name, 'RET_1M' factor_code, 1 sort_no UNION ALL
    SELECT 'SELECT_FUND_TREE', '收益能力', 'RET_1Y', 2 UNION ALL
    SELECT 'SELECT_FUND_TREE', '风险控制', 'MAX_DRAWDOWN', 1 UNION ALL
    SELECT 'SELECT_FUND_TREE', '风险控制', 'VOL_1Y', 2 UNION ALL
    SELECT 'SELECT_FUND_TREE', '稳定性观察', 'RETURN_STABILITY', 1 UNION ALL
    SELECT 'SELECT_FUND_TREE', '规模流动性', 'FUND_SCALE', 1 UNION ALL
    SELECT 'QUANT_RESEARCH_TREE', '量化收益', 'EXCESS_RETURN', 1 UNION ALL
    SELECT 'QUANT_RESEARCH_TREE', '风险收益', 'SHARPE_1Y', 1 UNION ALL
    SELECT 'QUANT_RESEARCH_TREE', '风格暴露', 'GROWTH_FACTOR', 1 UNION ALL
    SELECT 'QUANT_RESEARCH_TREE', '动量质量', 'MOMENTUM_FACTOR', 1 UNION ALL
    SELECT 'RISK_EVALUATION_TREE', '波动风险', 'DOWNSIDE_VOL', 1 UNION ALL
    SELECT 'RISK_EVALUATION_TREE', '回撤风险', 'DRAWDOWN_RECOVERY_DAYS', 1 UNION ALL
    SELECT 'RISK_EVALUATION_TREE', '集中度风险', 'TOP10_HOLD_CONCENTRATION', 1 UNION ALL
    SELECT 'PORTFOLIO_BUILD_TREE', '核心筛选', 'RET_3M', 1 UNION ALL
    SELECT 'PORTFOLIO_BUILD_TREE', '防御配置', 'LOW_VOL_FACTOR', 1 UNION ALL
    SELECT 'PORTFOLIO_BUILD_TREE', '组合监控', 'INFO_RATIO', 1
) x ON x.tree_code = tree.tree_code AND x.parent_name = parent.node_name
JOIN factor f ON f.factor_code = x.factor_code
WHERE parent.node_type = 'CATEGORY'
  AND NOT EXISTS (
      SELECT 1 FROM factor_tree_node e
      WHERE e.tree_id = parent.tree_id AND e.parent_id = parent.id AND e.factor_id = f.id
  );

INSERT INTO factor_value (factor_id, target_type, target_id, value_date, factor_value, source_batch)
SELECT
    f.id,
    'FUND',
    fd.id,
    DATE_SUB(DATE '2026-06-12', INTERVAL m.month_offset MONTH),
    ROUND(
        CASE
            WHEN f.value_unit = '金额' THEN 100000000 + MOD(fd.id * 193 + f.id * 47 + m.month_offset * 31, 9000) * 1000000
            WHEN f.value_unit = '天数' THEN 30 + MOD(fd.id * 11 + f.id * 7 + m.month_offset * 5, 260)
            WHEN f.value_unit = '次数' THEN MOD(fd.id * 5 + f.id * 3 + m.month_offset, 9)
            WHEN f.value_unit = '评分' THEN 45 + MOD(fd.id * 17 + f.id * 13 + m.month_offset * 11, 5000) / 100
            WHEN f.factor_category = 'RETURN' THEN (MOD(fd.id * 17 + f.id * 3 + m.month_offset * 5, 280) - 60) / 1000
            WHEN f.factor_category = 'RISK' THEN (MOD(fd.id * 11 + f.id * 7 + m.month_offset * 3, 160) + 20) / 1000
            WHEN f.factor_category = 'RISK_ADJUSTED' THEN (MOD(fd.id * 13 + f.id * 5 + m.month_offset * 7, 260) - 40) / 100
            ELSE MOD(fd.id * 19 + f.id * 11 + m.month_offset * 7, 9000) / 10000
        END,
        6
    ),
    '因子管理首轮初始化'
FROM (SELECT id FROM fund ORDER BY id LIMIT 50) fd
JOIN factor f ON f.factor_code IN (
    'RET_1M','RET_3M','RET_6M','RET_1Y','ANNUAL_RETURN','EXCESS_RETURN',
    'VOL_1Y','MAX_DRAWDOWN','DOWNSIDE_VOL','VAR_95','RETURN_DRAWDOWN','RISK_EXPOSURE',
    'SHARPE_1Y','SORTINO_1Y','CALMAR_1Y','INFO_RATIO','TREYNOR_RATIO',
    'FUND_SCALE','SCALE_GROWTH','AVG_TURNOVER','SUB_REDEEM_ACTIVITY','INSTITUTION_HOLD_RATIO',
    'GROWTH_FACTOR','VALUE_FACTOR','DIVIDEND_FACTOR','QUALITY_FACTOR','MOMENTUM_FACTOR','LOW_VOL_FACTOR',
    'STOCK_POSITION','BOND_POSITION','CASH_RATIO','TOP10_HOLD_CONCENTRATION','INDUSTRY_CONCENTRATION','TURNOVER_RATE',
    'MANAGER_TENURE','MANAGER_CHANGE_COUNT','POSITIVE_RETURN_MONTHS','NAV_HIGH_RATIO','RETURN_STABILITY','DRAWDOWN_RECOVERY_DAYS'
)
CROSS JOIN (
    SELECT 0 month_offset UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5
    UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9 UNION ALL SELECT 10 UNION ALL SELECT 11
) m ON TRUE
ON DUPLICATE KEY UPDATE
    factor_value = VALUES(factor_value),
    source_batch = VALUES(source_batch),
    created_at = CURRENT_TIMESTAMP;

INSERT INTO factor_import_log (
    batch_no, factor_code, file_name, source_type, import_status,
    total_count, success_count, fail_count, error_message, operator_name, created_by, finish_time, created_at, updated_at
)
VALUES
    ('因子导入-202511-收益', '多因子', '收益因子月度文件.csv', 'CSV', 'SUCCESS', 800, 800, 0, NULL, '研究员A', 1, '2025-11-30 17:20:00', '2025-11-30 17:10:00', '2025-11-30 17:20:00'),
    ('因子导入-202512-风险', '多因子', '风险因子月度文件.csv', 'CSV', 'SUCCESS', 760, 760, 0, NULL, '研究员B', 1, '2025-12-31 17:22:00', '2025-12-31 17:12:00', '2025-12-31 17:22:00'),
    ('因子导入-202601-风格', '多因子', '风格因子月度文件.xlsx', 'XLSX', 'SUCCESS', 720, 720, 0, NULL, '研究员A', 1, '2026-01-31 16:30:00', '2026-01-31 16:18:00', '2026-01-31 16:30:00'),
    ('因子导入-202602-持仓', '多因子', '持仓因子月度文件.csv', 'CSV', 'SUCCESS', 680, 680, 0, NULL, '研究员C', 1, '2026-02-28 16:42:00', '2026-02-28 16:31:00', '2026-02-28 16:42:00'),
    ('因子导入-202603-稳定性', '多因子', '稳定性因子月度文件.xlsx', 'XLSX', 'PARTIAL_SUCCESS', 600, 592, 8, '8行基金编码未匹配，已跳过并保留成功行。', '研究员B', 1, '2026-03-31 17:05:00', '2026-03-31 16:55:00', '2026-03-31 17:05:00'),
    ('因子导入-202604-规模', '多因子', '规模流动性因子.csv', 'CSV', 'SUCCESS', 640, 640, 0, NULL, '研究员A', 1, '2026-04-30 17:15:00', '2026-04-30 17:03:00', '2026-04-30 17:15:00'),
    ('因子导入-202605-全量', '多因子', '全量因子校验文件.xlsx', 'XLSX', 'SUCCESS', 2000, 2000, 0, NULL, '研究员C', 1, '2026-05-31 18:08:00', '2026-05-31 17:50:00', '2026-05-31 18:08:00'),
    ('因子导入-202606-全量', '多因子', '全量因子月度文件.csv', 'CSV', 'SUCCESS', 2000, 2000, 0, NULL, '研究员A', 1, '2026-06-12 10:20:00', '2026-06-12 10:00:00', '2026-06-12 10:20:00');
