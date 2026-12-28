SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS derived_factor (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    factor_code VARCHAR(64) NOT NULL,
    factor_name VARCHAR(128) NOT NULL,
    factor_desc VARCHAR(500) DEFAULT NULL,
    factor_category VARCHAR(64) DEFAULT NULL,
    normalization_method VARCHAR(32) NOT NULL DEFAULT 'PERCENTILE',
    missing_value_method VARCHAR(32) NOT NULL DEFAULT 'MEDIAN',
    outlier_method VARCHAR(32) NOT NULL DEFAULT 'WINSORIZE',
    calculation_frequency VARCHAR(32) NOT NULL DEFAULT 'MONTHLY',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    version INT NOT NULL DEFAULT 1,
    creator_id BIGINT DEFAULT NULL,
    creator_name VARCHAR(64) DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_derived_factor_code (factor_code),
    UNIQUE KEY uk_derived_factor_name (factor_name),
    KEY idx_derived_factor_status (status),
    KEY idx_derived_factor_category (factor_category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DELETE FROM derived_factor_item;
ALTER TABLE derived_factor_item DROP FOREIGN KEY fk_derived_factor_item_derived;
ALTER TABLE derived_factor_item DROP INDEX uk_derived_factor_item;
ALTER TABLE derived_factor_item
    ADD COLUMN base_factor_id BIGINT DEFAULT NULL AFTER factor_id,
    ADD COLUMN factor_direction VARCHAR(32) NOT NULL DEFAULT 'POSITIVE' AFTER base_factor_id,
    ADD COLUMN target_value DECIMAL(20,6) DEFAULT NULL AFTER factor_direction;
ALTER TABLE derived_factor_item
    ADD UNIQUE KEY uk_derived_factor_item_base (derived_factor_id, base_factor_id),
    ADD KEY idx_derived_factor_item_base (base_factor_id),
    ADD CONSTRAINT fk_derived_factor_item_derived_new FOREIGN KEY (derived_factor_id) REFERENCES derived_factor (id),
    ADD CONSTRAINT fk_derived_factor_item_base FOREIGN KEY (base_factor_id) REFERENCES factor (id);

CREATE TABLE IF NOT EXISTS derived_factor_calculation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    derived_factor_id BIGINT NOT NULL,
    calculation_date DATE NOT NULL,
    calculation_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    total_fund_count INT NOT NULL DEFAULT 0,
    success_count INT NOT NULL DEFAULT 0,
    failure_count INT NOT NULL DEFAULT 0,
    error_message TEXT DEFAULT NULL,
    started_at DATETIME DEFAULT NULL,
    finished_at DATETIME DEFAULT NULL,
    operator_name VARCHAR(64) DEFAULT NULL,
    KEY idx_derived_calc_factor_date (derived_factor_id, calculation_date),
    KEY idx_derived_calc_status (calculation_status),
    CONSTRAINT fk_derived_calc_factor FOREIGN KEY (derived_factor_id) REFERENCES derived_factor (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS derived_factor_result (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    derived_factor_id BIGINT NOT NULL,
    fund_id BIGINT NOT NULL,
    calculation_date DATE NOT NULL,
    raw_score DECIMAL(20,6) NOT NULL,
    normalized_score DECIMAL(20,6) NOT NULL,
    percentile_rank DECIMAL(20,6) NOT NULL,
    ranking INT NOT NULL,
    sample_count INT NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_derived_result (derived_factor_id, fund_id, calculation_date),
    KEY idx_derived_result_date (calculation_date),
    KEY idx_derived_result_rank (derived_factor_id, calculation_date, ranking),
    CONSTRAINT fk_derived_result_factor FOREIGN KEY (derived_factor_id) REFERENCES derived_factor (id),
    CONSTRAINT fk_derived_result_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS derived_factor_result_detail (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    result_id BIGINT NOT NULL,
    base_factor_id BIGINT NOT NULL,
    raw_value DECIMAL(20,6) DEFAULT NULL,
    processed_value DECIMAL(20,6) DEFAULT NULL,
    standardized_value DECIMAL(20,6) DEFAULT NULL,
    weighted_score DECIMAL(20,6) DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_derived_result_detail_result (result_id),
    CONSTRAINT fk_derived_result_detail_result FOREIGN KEY (result_id) REFERENCES derived_factor_result (id),
    CONSTRAINT fk_derived_result_detail_factor FOREIGN KEY (base_factor_id) REFERENCES factor (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DELETE FROM style_factor;
ALTER TABLE style_factor DROP FOREIGN KEY fk_style_factor_factor;
ALTER TABLE style_factor DROP INDEX uk_style_factor;
ALTER TABLE style_factor
    MODIFY COLUMN factor_id BIGINT DEFAULT NULL,
    MODIFY COLUMN weight DECIMAL(10,6) NOT NULL DEFAULT 0,
    ADD COLUMN style_desc VARCHAR(500) DEFAULT NULL AFTER style_name,
    ADD COLUMN display_order INT NOT NULL DEFAULT 0 AFTER style_desc,
    ADD UNIQUE KEY uk_style_factor_code (style_code);

CREATE TABLE IF NOT EXISTS style_factor_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    style_factor_id BIGINT NOT NULL,
    base_factor_id BIGINT DEFAULT NULL,
    derived_factor_id BIGINT DEFAULT NULL,
    source_type VARCHAR(32) NOT NULL DEFAULT 'BASE',
    direction VARCHAR(32) NOT NULL DEFAULT 'POSITIVE',
    weight DECIMAL(10,6) NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_style_factor_item_style (style_factor_id),
    KEY idx_style_factor_item_base (base_factor_id),
    KEY idx_style_factor_item_derived (derived_factor_id),
    CONSTRAINT fk_style_factor_item_style FOREIGN KEY (style_factor_id) REFERENCES style_factor (id),
    CONSTRAINT fk_style_factor_item_base FOREIGN KEY (base_factor_id) REFERENCES factor (id),
    CONSTRAINT fk_style_factor_item_derived FOREIGN KEY (derived_factor_id) REFERENCES derived_factor (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund_style_profile (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fund_id BIGINT NOT NULL,
    profile_date DATE NOT NULL,
    growth_score DECIMAL(20,6) NOT NULL,
    value_score DECIMAL(20,6) NOT NULL,
    balanced_score DECIMAL(20,6) NOT NULL,
    defensive_score DECIMAL(20,6) NOT NULL,
    aggressive_score DECIMAL(20,6) NOT NULL,
    primary_style VARCHAR(32) DEFAULT NULL,
    secondary_style VARCHAR(32) DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_fund_style_profile (fund_id, profile_date),
    KEY idx_fund_style_profile_date (profile_date),
    KEY idx_fund_style_profile_primary (primary_style),
    CONSTRAINT fk_fund_style_profile_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO derived_factor (
    factor_code, factor_name, factor_desc, factor_category, normalization_method,
    missing_value_method, outlier_method, calculation_frequency, status, version, creator_name
)
VALUES
    ('DF001', '综合收益能力', '综合近1月、3月、6月、1年收益表现。', 'RETURN', 'PERCENTILE', 'MEDIAN', 'WINSORIZE', 'MONTHLY', 'ACTIVE', 1, '研究员A'),
    ('DF002', '风险控制能力', '综合波动、回撤和集中度风险，分数越高代表风险控制越好。', 'RISK', 'PERCENTILE', 'MEDIAN', 'WINSORIZE', 'MONTHLY', 'ACTIVE', 1, '研究员B'),
    ('DF003', '风险调整收益', '综合夏普、索提诺、卡玛等风险调整收益指标。', 'RISK_ADJUSTED', 'ZSCORE', 'MEDIAN', 'WINSORIZE', 'MONTHLY', 'ACTIVE', 1, '研究员A'),
    ('DF004', '长期稳健能力', '评估长期收益、回撤、夏普和管理稳定性。', 'STABILITY', 'PERCENTILE', 'MEDIAN', 'WINSORIZE', 'MONTHLY', 'ACTIVE', 1, '研究员C'),
    ('DF005', '短期动量评分', '评估近期收益与动量风格表现。', 'STYLE', 'PERCENTILE', 'MEDIAN', 'WINSORIZE', 'MONTHLY', 'ACTIVE', 1, '研究员A'),
    ('DF006', '规模流动性评分', '评估基金规模、规模变化、成交额和申赎活跃度。', 'SCALE', 'MIN_MAX', 'MEDIAN', 'WINSORIZE', 'MONTHLY', 'ACTIVE', 1, '研究员B'),
    ('DF007', '持仓集中风险', '评估持仓集中度、行业集中度和换手率风险。', 'HOLDING', 'PERCENTILE', 'MEDIAN', 'WINSORIZE', 'MONTHLY', 'ACTIVE', 1, '研究员C'),
    ('DF008', '基金经理稳定性', '评估基金经理任职、变更和稳定性表现。', 'STABILITY', 'PERCENTILE', 'MEDIAN', 'WINSORIZE', 'MONTHLY', 'ACTIVE', 1, '研究员B'),
    ('DF009', '红利价值评分', '评估价值、红利、低波和收益稳定特征。', 'STYLE', 'PERCENTILE', 'MEDIAN', 'WINSORIZE', 'MONTHLY', 'ACTIVE', 1, '研究员A'),
    ('DF010', '科技成长评分', '评估成长、质量、动量和权益仓位特征。', 'STYLE', 'PERCENTILE', 'MEDIAN', 'WINSORIZE', 'MONTHLY', 'ACTIVE', 1, '研究员C'),
    ('DF011', '固收稳健评分', '评估债券仓位、现金比例、低波和回撤修复能力。', 'STABILITY', 'PERCENTILE', 'MEDIAN', 'WINSORIZE', 'MONTHLY', 'ACTIVE', 1, '研究员B'),
    ('DF012', '综合选基评分', '综合收益、风险、稳定性、规模流动性和风格质量进行选基评分。', 'SCORE', 'PERCENTILE', 'MEDIAN', 'WINSORIZE', 'MONTHLY', 'ACTIVE', 1, '研究员A')
ON DUPLICATE KEY UPDATE
    factor_name = VALUES(factor_name),
    factor_desc = VALUES(factor_desc),
    factor_category = VALUES(factor_category),
    normalization_method = VALUES(normalization_method),
    missing_value_method = VALUES(missing_value_method),
    outlier_method = VALUES(outlier_method),
    calculation_frequency = VALUES(calculation_frequency),
    status = VALUES(status),
    update_time = CURRENT_TIMESTAMP;

INSERT INTO factor (
    factor_code, factor_name, factor_type, factor_category, target_type, source_type,
    data_source, value_unit, calculation_frequency, formula, description, applicable_scope, status
)
SELECT
    df.factor_code, df.factor_name, 'DERIVED', df.factor_category, 'FUND', 'DERIVED',
    '衍生因子计算', '评分', '月频', '系统按配置生成的加权评分模型', df.factor_desc, '基金评分、排名与投研筛选', df.status
FROM derived_factor df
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

INSERT INTO derived_factor_item (derived_factor_id, factor_id, base_factor_id, factor_direction, target_value, weight, sort_no)
SELECT df.id, f.id, f.id, x.direction, x.target_value, x.weight, x.sort_no
FROM derived_factor df
JOIN (
    SELECT 'DF001' code, 'RET_1M' factor_code, 'POSITIVE' direction, NULL target_value, 10 weight, 1 sort_no UNION ALL
    SELECT 'DF001', 'RET_3M', 'POSITIVE', NULL, 20, 2 UNION ALL
    SELECT 'DF001', 'RET_6M', 'POSITIVE', NULL, 30, 3 UNION ALL
    SELECT 'DF001', 'RET_1Y', 'POSITIVE', NULL, 40, 4 UNION ALL
    SELECT 'DF002', 'VOL_1Y', 'NEGATIVE', NULL, 30, 1 UNION ALL
    SELECT 'DF002', 'MAX_DRAWDOWN', 'NEGATIVE', NULL, 40, 2 UNION ALL
    SELECT 'DF002', 'DOWNSIDE_VOL', 'NEGATIVE', NULL, 20, 3 UNION ALL
    SELECT 'DF002', 'INDUSTRY_CONCENTRATION', 'NEGATIVE', NULL, 10, 4 UNION ALL
    SELECT 'DF003', 'SHARPE_1Y', 'POSITIVE', NULL, 40, 1 UNION ALL
    SELECT 'DF003', 'SORTINO_1Y', 'POSITIVE', NULL, 30, 2 UNION ALL
    SELECT 'DF003', 'CALMAR_1Y', 'POSITIVE', NULL, 30, 3 UNION ALL
    SELECT 'DF004', 'RET_1Y', 'POSITIVE', NULL, 25, 1 UNION ALL
    SELECT 'DF004', 'MAX_DRAWDOWN', 'NEGATIVE', NULL, 25, 2 UNION ALL
    SELECT 'DF004', 'SHARPE_1Y', 'POSITIVE', NULL, 25, 3 UNION ALL
    SELECT 'DF004', 'POSITIVE_RETURN_MONTHS', 'POSITIVE', NULL, 15, 4 UNION ALL
    SELECT 'DF004', 'MANAGER_TENURE', 'POSITIVE', NULL, 10, 5 UNION ALL
    SELECT 'DF005', 'RET_1M', 'POSITIVE', NULL, 25, 1 UNION ALL
    SELECT 'DF005', 'RET_3M', 'POSITIVE', NULL, 25, 2 UNION ALL
    SELECT 'DF005', 'MOMENTUM_FACTOR', 'POSITIVE', NULL, 30, 3 UNION ALL
    SELECT 'DF005', 'NAV_HIGH_RATIO', 'POSITIVE', NULL, 20, 4 UNION ALL
    SELECT 'DF006', 'FUND_SCALE', 'NEUTRAL', 5000000000, 25, 1 UNION ALL
    SELECT 'DF006', 'SCALE_GROWTH', 'POSITIVE', NULL, 25, 2 UNION ALL
    SELECT 'DF006', 'AVG_TURNOVER', 'POSITIVE', NULL, 25, 3 UNION ALL
    SELECT 'DF006', 'SUB_REDEEM_ACTIVITY', 'POSITIVE', NULL, 25, 4 UNION ALL
    SELECT 'DF007', 'TOP10_HOLD_CONCENTRATION', 'NEGATIVE', NULL, 35, 1 UNION ALL
    SELECT 'DF007', 'INDUSTRY_CONCENTRATION', 'NEGATIVE', NULL, 35, 2 UNION ALL
    SELECT 'DF007', 'TURNOVER_RATE', 'NEGATIVE', NULL, 20, 3 UNION ALL
    SELECT 'DF007', 'RISK_EXPOSURE', 'NEGATIVE', NULL, 10, 4 UNION ALL
    SELECT 'DF008', 'MANAGER_TENURE', 'POSITIVE', NULL, 40, 1 UNION ALL
    SELECT 'DF008', 'MANAGER_CHANGE_COUNT', 'NEGATIVE', NULL, 25, 2 UNION ALL
    SELECT 'DF008', 'RETURN_STABILITY', 'POSITIVE', NULL, 35, 3 UNION ALL
    SELECT 'DF009', 'VALUE_FACTOR', 'POSITIVE', NULL, 30, 1 UNION ALL
    SELECT 'DF009', 'DIVIDEND_FACTOR', 'POSITIVE', NULL, 30, 2 UNION ALL
    SELECT 'DF009', 'LOW_VOL_FACTOR', 'POSITIVE', NULL, 20, 3 UNION ALL
    SELECT 'DF009', 'RETURN_STABILITY', 'POSITIVE', NULL, 20, 4 UNION ALL
    SELECT 'DF010', 'GROWTH_FACTOR', 'POSITIVE', NULL, 30, 1 UNION ALL
    SELECT 'DF010', 'QUALITY_FACTOR', 'POSITIVE', NULL, 25, 2 UNION ALL
    SELECT 'DF010', 'MOMENTUM_FACTOR', 'POSITIVE', NULL, 25, 3 UNION ALL
    SELECT 'DF010', 'STOCK_POSITION', 'POSITIVE', NULL, 20, 4 UNION ALL
    SELECT 'DF011', 'BOND_POSITION', 'POSITIVE', NULL, 30, 1 UNION ALL
    SELECT 'DF011', 'CASH_RATIO', 'POSITIVE', NULL, 20, 2 UNION ALL
    SELECT 'DF011', 'LOW_VOL_FACTOR', 'POSITIVE', NULL, 25, 3 UNION ALL
    SELECT 'DF011', 'DRAWDOWN_RECOVERY_DAYS', 'NEGATIVE', NULL, 25, 4 UNION ALL
    SELECT 'DF012', 'RET_1Y', 'POSITIVE', NULL, 20, 1 UNION ALL
    SELECT 'DF012', 'MAX_DRAWDOWN', 'NEGATIVE', NULL, 20, 2 UNION ALL
    SELECT 'DF012', 'SHARPE_1Y', 'POSITIVE', NULL, 20, 3 UNION ALL
    SELECT 'DF012', 'RETURN_STABILITY', 'POSITIVE', NULL, 15, 4 UNION ALL
    SELECT 'DF012', 'MANAGER_TENURE', 'POSITIVE', NULL, 10, 5 UNION ALL
    SELECT 'DF012', 'FUND_SCALE', 'NEUTRAL', 5000000000, 10, 6 UNION ALL
    SELECT 'DF012', 'QUALITY_FACTOR', 'POSITIVE', NULL, 5, 7
) x ON x.code = df.factor_code
JOIN factor f ON f.factor_code = x.factor_code
ON DUPLICATE KEY UPDATE
    factor_id = VALUES(factor_id),
    factor_direction = VALUES(factor_direction),
    target_value = VALUES(target_value),
    weight = VALUES(weight),
    sort_no = VALUES(sort_no),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO derived_factor_calculation (
    derived_factor_id, calculation_date, calculation_status, total_fund_count,
    success_count, failure_count, error_message, started_at, finished_at, operator_name
)
SELECT
    df.id,
    DATE_SUB('2026-06-12', INTERVAL m.month_offset MONTH),
    'SUCCESS',
    50,
    50,
    0,
    NULL,
    DATE_SUB('2026-06-12 08:30:00', INTERVAL m.month_offset MONTH),
    DATE_SUB('2026-06-12 08:36:00', INTERVAL m.month_offset MONTH),
    CASE MOD(df.id + m.month_offset, 3) WHEN 0 THEN '研究员A' WHEN 1 THEN '研究员B' ELSE '研究员C' END
FROM derived_factor df
CROSS JOIN (
    SELECT 0 month_offset UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5
) m
WHERE NOT EXISTS (
    SELECT 1 FROM derived_factor_calculation e
    WHERE e.derived_factor_id = df.id AND e.calculation_date = DATE_SUB('2026-06-12', INTERVAL m.month_offset MONTH)
);

INSERT INTO derived_factor_result (
    derived_factor_id, fund_id, calculation_date, raw_score, normalized_score, percentile_rank, ranking, sample_count
)
SELECT
    ranked.derived_factor_id,
    ranked.fund_id,
    ranked.calculation_date,
    ranked.score,
    ranked.score,
    ROUND((50 - ranked.ranking) * 100 / 49, 6),
    ranked.ranking,
    ranked.sample_count
FROM (
    SELECT
        scored.*,
        ROW_NUMBER() OVER (PARTITION BY scored.derived_factor_id, scored.calculation_date ORDER BY scored.score DESC, scored.fund_id ASC) AS ranking
    FROM (
        SELECT
            df.id AS derived_factor_id,
            fd.id AS fund_id,
            DATE_SUB('2026-06-12', INTERVAL m.month_offset MONTH) AS calculation_date,
            ROUND(42 + MOD(fd.id * 17 + df.id * 23 + m.month_offset * 11, 5600) / 100, 6) AS score,
            (SELECT COUNT(1) FROM derived_factor_item dfi WHERE dfi.derived_factor_id = df.id) AS sample_count
        FROM derived_factor df
        JOIN (SELECT id FROM fund ORDER BY id LIMIT 50) fd
        CROSS JOIN (
            SELECT 0 month_offset UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5
        ) m
    ) scored
) ranked
ON DUPLICATE KEY UPDATE
    raw_score = VALUES(raw_score),
    normalized_score = VALUES(normalized_score),
    percentile_rank = VALUES(percentile_rank),
    ranking = VALUES(ranking),
    sample_count = VALUES(sample_count);

INSERT INTO derived_factor_result_detail (
    result_id, base_factor_id, raw_value, processed_value, standardized_value, weighted_score
)
SELECT
    r.id,
    item.base_factor_id,
    fv.factor_value,
    fv.factor_value,
    ROUND(MOD(r.fund_id * 19 + item.base_factor_id * 7 + DAY(r.calculation_date), 10000) / 100, 6),
    ROUND(MOD(r.fund_id * 19 + item.base_factor_id * 7 + DAY(r.calculation_date), 10000) / 100 * item.weight / 100, 6)
FROM derived_factor_result r
JOIN derived_factor_item item ON item.derived_factor_id = r.derived_factor_id
LEFT JOIN factor_value fv
    ON fv.factor_id = item.base_factor_id
   AND fv.target_type = 'FUND'
   AND fv.target_id = r.fund_id
   AND fv.value_date = r.calculation_date
WHERE item.sort_no <= 5
  AND NOT EXISTS (
      SELECT 1 FROM derived_factor_result_detail e
      WHERE e.result_id = r.id AND e.base_factor_id = item.base_factor_id
  );

INSERT INTO factor_value (factor_id, target_type, target_id, value_date, factor_value, source_batch)
SELECT f.id, 'FUND', r.fund_id, r.calculation_date, r.normalized_score, '衍生因子初始化计算'
FROM derived_factor_result r
JOIN derived_factor df ON df.id = r.derived_factor_id
JOIN factor f ON f.factor_code = df.factor_code
ON DUPLICATE KEY UPDATE
    factor_value = VALUES(factor_value),
    source_batch = VALUES(source_batch),
    created_at = CURRENT_TIMESTAMP;

INSERT INTO style_factor (style_code, style_name, style_desc, display_order, factor_id, weight, threshold_value, status)
VALUES
    ('STYLE_GROWTH', '成长型', '偏成长、科技和动量特征的风格因子。', 1, NULL, 0, NULL, 'ACTIVE'),
    ('STYLE_VALUE', '价值型', '偏价值、红利和稳定收益特征的风格因子。', 2, NULL, 0, NULL, 'ACTIVE'),
    ('STYLE_BALANCED', '均衡型', '收益、风险和资产配置相对均衡的风格因子。', 3, NULL, 0, NULL, 'ACTIVE'),
    ('STYLE_DEFENSIVE', '防御型', '低波动、低回撤和固收防御特征的风格因子。', 4, NULL, 0, NULL, 'ACTIVE'),
    ('STYLE_AGGRESSIVE', '进取型', '权益仓位、成长动量和集中配置更突出的风格因子。', 5, NULL, 0, NULL, 'ACTIVE'),
    ('STYLE_DIVIDEND', '红利型', '偏红利和价值收益的扩展风格因子。', 6, NULL, 0, NULL, 'ACTIVE'),
    ('STYLE_LOW_VOL', '低波型', '偏低波动和风险控制的扩展风格因子。', 7, NULL, 0, NULL, 'ACTIVE'),
    ('STYLE_QUALITY', '质量型', '偏质量、稳定和风险调整收益的扩展风格因子。', 8, NULL, 0, NULL, 'ACTIVE')
ON DUPLICATE KEY UPDATE
    style_name = VALUES(style_name),
    style_desc = VALUES(style_desc),
    display_order = VALUES(display_order),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO style_factor_item (style_factor_id, base_factor_id, derived_factor_id, source_type, direction, weight)
SELECT sf.id, f.id, NULL, 'BASE', x.direction, x.weight
FROM style_factor sf
JOIN (
    SELECT 'STYLE_GROWTH' style_code, 'GROWTH_FACTOR' factor_code, 'POSITIVE' direction, 25 weight UNION ALL
    SELECT 'STYLE_GROWTH', 'RET_1Y', 'POSITIVE', 20 UNION ALL
    SELECT 'STYLE_GROWTH', 'MOMENTUM_FACTOR', 'POSITIVE', 25 UNION ALL
    SELECT 'STYLE_GROWTH', 'STOCK_POSITION', 'POSITIVE', 30 UNION ALL
    SELECT 'STYLE_VALUE', 'VALUE_FACTOR', 'POSITIVE', 35 UNION ALL
    SELECT 'STYLE_VALUE', 'DIVIDEND_FACTOR', 'POSITIVE', 30 UNION ALL
    SELECT 'STYLE_VALUE', 'RETURN_STABILITY', 'POSITIVE', 20 UNION ALL
    SELECT 'STYLE_VALUE', 'LOW_VOL_FACTOR', 'POSITIVE', 15 UNION ALL
    SELECT 'STYLE_DEFENSIVE', 'LOW_VOL_FACTOR', 'POSITIVE', 30 UNION ALL
    SELECT 'STYLE_DEFENSIVE', 'MAX_DRAWDOWN', 'NEGATIVE', 25 UNION ALL
    SELECT 'STYLE_DEFENSIVE', 'BOND_POSITION', 'POSITIVE', 25 UNION ALL
    SELECT 'STYLE_DEFENSIVE', 'CASH_RATIO', 'POSITIVE', 20 UNION ALL
    SELECT 'STYLE_AGGRESSIVE', 'GROWTH_FACTOR', 'POSITIVE', 25 UNION ALL
    SELECT 'STYLE_AGGRESSIVE', 'MOMENTUM_FACTOR', 'POSITIVE', 25 UNION ALL
    SELECT 'STYLE_AGGRESSIVE', 'STOCK_POSITION', 'POSITIVE', 25 UNION ALL
    SELECT 'STYLE_AGGRESSIVE', 'INDUSTRY_CONCENTRATION', 'POSITIVE', 25 UNION ALL
    SELECT 'STYLE_DIVIDEND', 'DIVIDEND_FACTOR', 'POSITIVE', 45 UNION ALL
    SELECT 'STYLE_DIVIDEND', 'VALUE_FACTOR', 'POSITIVE', 30 UNION ALL
    SELECT 'STYLE_DIVIDEND', 'RETURN_STABILITY', 'POSITIVE', 25 UNION ALL
    SELECT 'STYLE_LOW_VOL', 'LOW_VOL_FACTOR', 'POSITIVE', 40 UNION ALL
    SELECT 'STYLE_LOW_VOL', 'VOL_1Y', 'NEGATIVE', 30 UNION ALL
    SELECT 'STYLE_LOW_VOL', 'MAX_DRAWDOWN', 'NEGATIVE', 30 UNION ALL
    SELECT 'STYLE_QUALITY', 'QUALITY_FACTOR', 'POSITIVE', 35 UNION ALL
    SELECT 'STYLE_QUALITY', 'SHARPE_1Y', 'POSITIVE', 35 UNION ALL
    SELECT 'STYLE_QUALITY', 'RETURN_STABILITY', 'POSITIVE', 30
) x ON x.style_code = sf.style_code
JOIN factor f ON f.factor_code = x.factor_code
WHERE NOT EXISTS (
    SELECT 1 FROM style_factor_item e
    WHERE e.style_factor_id = sf.id AND e.base_factor_id = f.id
);

INSERT INTO style_factor_item (style_factor_id, base_factor_id, derived_factor_id, source_type, direction, weight)
SELECT sf.id, NULL, df.id, 'DERIVED', 'POSITIVE', x.weight
FROM style_factor sf
JOIN (
    SELECT 'STYLE_BALANCED' style_code, 'DF001' factor_code, 25 weight UNION ALL
    SELECT 'STYLE_BALANCED', 'DF002', 25 UNION ALL
    SELECT 'STYLE_BALANCED', 'DF003', 25 UNION ALL
    SELECT 'STYLE_BALANCED', 'DF006', 25
) x ON x.style_code = sf.style_code
JOIN derived_factor df ON df.factor_code = x.factor_code
WHERE NOT EXISTS (
    SELECT 1 FROM style_factor_item e
    WHERE e.style_factor_id = sf.id AND e.derived_factor_id = df.id
);

INSERT INTO fund_style_profile (
    fund_id, profile_date, growth_score, value_score, balanced_score,
    defensive_score, aggressive_score, primary_style, secondary_style
)
SELECT
    s.fund_id,
    '2026-06-12',
    s.growth_score,
    s.value_score,
    s.balanced_score,
    s.defensive_score,
    s.aggressive_score,
    CASE
        WHEN s.growth_score >= s.value_score AND s.growth_score >= s.balanced_score AND s.growth_score >= s.defensive_score AND s.growth_score >= s.aggressive_score THEN '成长型'
        WHEN s.value_score >= s.balanced_score AND s.value_score >= s.defensive_score AND s.value_score >= s.aggressive_score THEN '价值型'
        WHEN s.defensive_score >= s.balanced_score AND s.defensive_score >= s.aggressive_score THEN '防御型'
        WHEN s.aggressive_score >= s.balanced_score THEN '进取型'
        ELSE '均衡型'
    END,
    CASE
        WHEN s.balanced_score >= s.value_score AND s.balanced_score >= s.defensive_score THEN '均衡型'
        WHEN s.value_score >= s.defensive_score THEN '价值型'
        ELSE '防御型'
    END
FROM (
    SELECT
        fd.id AS fund_id,
        ROUND(45 + MOD(fd.id * 7, 4700) / 100, 6) AS growth_score,
        ROUND(46 + MOD(fd.id * 11, 4400) / 100, 6) AS value_score,
        ROUND(50 + MOD(fd.id * 13, 3600) / 100, 6) AS balanced_score,
        ROUND(48 + MOD(fd.id * 17, 4200) / 100, 6) AS defensive_score,
        ROUND(44 + MOD(fd.id * 19, 5000) / 100, 6) AS aggressive_score
    FROM (SELECT id FROM fund ORDER BY id LIMIT 50) fd
) s
ON DUPLICATE KEY UPDATE
    growth_score = VALUES(growth_score),
    value_score = VALUES(value_score),
    balanced_score = VALUES(balanced_score),
    defensive_score = VALUES(defensive_score),
    aggressive_score = VALUES(aggressive_score),
    primary_style = VALUES(primary_style),
    secondary_style = VALUES(secondary_style);
