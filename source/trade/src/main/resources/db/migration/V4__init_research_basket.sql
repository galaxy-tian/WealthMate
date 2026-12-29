ALTER TABLE fund_company
    ADD COLUMN establish_date DATETIME NULL AFTER company_short_name,
    ADD COLUMN manage_scale DECIMAL(18, 2) NULL AFTER establish_date,
    ADD COLUMN description VARCHAR(500) NULL AFTER manage_scale;

ALTER TABLE fund_manager
    ADD COLUMN education VARCHAR(255) NULL AFTER manager_name,
    ADD COLUMN profile VARCHAR(500) NULL AFTER education;

CREATE TABLE IF NOT EXISTS research_basket (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    basket_name VARCHAR(128) NOT NULL,
    description VARCHAR(500) DEFAULT NULL,
    created_by BIGINT DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS research_basket_fund (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    basket_id BIGINT NOT NULL,
    fund_id BIGINT NOT NULL,
    sort_no INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_basket_fund (basket_id, fund_id),
    KEY idx_research_basket_fund_fund_id (fund_id),
    CONSTRAINT fk_research_basket_fund_basket FOREIGN KEY (basket_id) REFERENCES research_basket (id),
    CONSTRAINT fk_research_basket_fund_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

UPDATE fund_company
SET establish_date = '2003-04-09 00:00:00',
    manage_scale = 3560.50,
    description = '聚焦指数与量化产品布局，覆盖宽基指数、行业主题与策略增强类基金。'
WHERE company_code = 'DEMO_FUND_COMPANY_001';

UPDATE fund_manager
SET education = '金融工程硕士',
    profile = '长期专注指数增强和量化配置研究，具备沪深300相关产品管理经验。'
WHERE manager_code = 'DEMO_FUND_MANAGER_001';

INSERT INTO fund_tag (
    tag_code,
    tag_name,
    tag_type
) VALUES
    ('CSI300', '沪深300', '指数'),
    ('INDEX_ENHANCED', '指数增强', '策略')
ON DUPLICATE KEY UPDATE
    tag_name = VALUES(tag_name),
    tag_type = VALUES(tag_type),
    updated_at = CURRENT_TIMESTAMP;

SET @demo_fund_id = (
    SELECT id
    FROM fund
    WHERE fund_code = '510300A'
    LIMIT 1
);

SET @csi300_tag_id = (
    SELECT id
    FROM fund_tag
    WHERE tag_code = 'CSI300'
    LIMIT 1
);

SET @index_enhanced_tag_id = (
    SELECT id
    FROM fund_tag
    WHERE tag_code = 'INDEX_ENHANCED'
    LIMIT 1
);

INSERT INTO fund_tag_rel (
    fund_id,
    tag_id
) VALUES
    (@demo_fund_id, @csi300_tag_id),
    (@demo_fund_id, @index_enhanced_tag_id)
ON DUPLICATE KEY UPDATE
    updated_at = CURRENT_TIMESTAMP;
