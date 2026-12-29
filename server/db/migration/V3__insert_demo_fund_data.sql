INSERT INTO fund_company (
    company_code,
    company_name,
    company_short_name,
    status
) VALUES (
    'DEMO_FUND_COMPANY_001',
    '华夏示例基金管理有限公司',
    '华夏示例基金',
    1
)
ON DUPLICATE KEY UPDATE
    company_name = '华夏示例基金管理有限公司',
    company_short_name = '华夏示例基金',
    status = 1,
    updated_at = CURRENT_TIMESTAMP;

SET @company_id = (
    SELECT id
    FROM fund_company
    WHERE company_code = 'DEMO_FUND_COMPANY_001'
    LIMIT 1
);

INSERT INTO fund_manager (
    manager_code,
    manager_name,
    qualification_date,
    introduction,
    status
) VALUES (
    'DEMO_FUND_MANAGER_001',
    '张晨',
    '2018-06-15 00:00:00',
    '长期专注于指数增强与量化选股策略研究，具备沪深300相关产品管理经验。',
    1
)
ON DUPLICATE KEY UPDATE
    manager_name = '张晨',
    qualification_date = '2018-06-15 00:00:00',
    introduction = '长期专注于指数增强与量化选股策略研究，具备沪深300相关产品管理经验。',
    status = 1,
    updated_at = CURRENT_TIMESTAMP;

SET @manager_id = (
    SELECT id
    FROM fund_manager
    WHERE manager_code = 'DEMO_FUND_MANAGER_001'
    LIMIT 1
);

INSERT INTO fund (
    fund_code,
    fund_name,
    fund_type,
    risk_level,
    company_id,
    inception_date,
    currency_type,
    latest_nav,
    status
) VALUES (
    '510300A',
    '华夏沪深300指数增强基金A',
    '指数型',
    2,
    @company_id,
    '2021-01-15 00:00:00',
    'CNY',
    1.285600,
    1
)
ON DUPLICATE KEY UPDATE
    fund_name = '华夏沪深300指数增强基金A',
    fund_type = '指数型',
    risk_level = 2,
    company_id = @company_id,
    inception_date = '2021-01-15 00:00:00',
    currency_type = 'CNY',
    latest_nav = 1.285600,
    status = 1,
    updated_at = CURRENT_TIMESTAMP;

SET @fund_id = (
    SELECT id
    FROM fund
    WHERE fund_code = '510300A'
    LIMIT 1
);

INSERT INTO fund_manager_rel (
    fund_id,
    manager_id,
    start_date,
    end_date,
    current_flag
) VALUES (
    @fund_id,
    @manager_id,
    '2021-01-15 00:00:00',
    NULL,
    1
)
ON DUPLICATE KEY UPDATE
    end_date = NULL,
    current_flag = 1,
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_tag (
    tag_code,
    tag_name,
    tag_type
) VALUES
    ('DEMO_TAG_HS300', '沪深300', '主题'),
    ('DEMO_TAG_INDEX_ENHANCED', '指数增强', '策略')
ON DUPLICATE KEY UPDATE
    tag_name = VALUES(tag_name),
    tag_type = VALUES(tag_type),
    updated_at = CURRENT_TIMESTAMP;

SET @tag_hs300_id = (
    SELECT id
    FROM fund_tag
    WHERE tag_code = 'DEMO_TAG_HS300'
    LIMIT 1
);

SET @tag_index_enhanced_id = (
    SELECT id
    FROM fund_tag
    WHERE tag_code = 'DEMO_TAG_INDEX_ENHANCED'
    LIMIT 1
);

INSERT INTO fund_tag_rel (
    fund_id,
    tag_id
) VALUES
    (@fund_id, @tag_hs300_id),
    (@fund_id, @tag_index_enhanced_id)
ON DUPLICATE KEY UPDATE
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_nav (
    fund_id,
    nav_date,
    nav,
    accumulated_nav,
    daily_growth_rate
) VALUES
    (@fund_id, '2026-05-09 00:00:00', 1.256800, 1.256800, 0.4200),
    (@fund_id, '2026-05-10 00:00:00', 1.263500, 1.263500, 0.5300),
    (@fund_id, '2026-05-11 00:00:00', 1.271200, 1.271200, 0.6100),
    (@fund_id, '2026-05-12 00:00:00', 1.279000, 1.279000, 0.6100),
    (@fund_id, '2026-05-13 00:00:00', 1.285600, 1.285600, 0.5200)
ON DUPLICATE KEY UPDATE
    nav = VALUES(nav),
    accumulated_nav = VALUES(accumulated_nav),
    daily_growth_rate = VALUES(daily_growth_rate),
    updated_at = CURRENT_TIMESTAMP;
