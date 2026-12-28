CREATE TABLE IF NOT EXISTS fund_company (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_code VARCHAR(64) NOT NULL,
    company_name VARCHAR(128) NOT NULL,
    company_short_name VARCHAR(64) DEFAULT NULL,
    status TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_fund_company_code (company_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund_manager (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    manager_code VARCHAR(64) NOT NULL,
    manager_name VARCHAR(64) NOT NULL,
    qualification_date DATETIME DEFAULT NULL,
    introduction TEXT DEFAULT NULL,
    status TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_fund_manager_code (manager_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fund_code VARCHAR(32) NOT NULL,
    fund_name VARCHAR(128) NOT NULL,
    fund_type VARCHAR(64) NOT NULL,
    risk_level TINYINT NOT NULL,
    company_id BIGINT NOT NULL,
    inception_date DATETIME DEFAULT NULL,
    currency_type VARCHAR(16) DEFAULT 'CNY',
    latest_nav DECIMAL(18, 6) DEFAULT NULL,
    status TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_fund_code (fund_code),
    KEY idx_fund_company_id (company_id),
    KEY idx_fund_type (fund_type),
    KEY idx_fund_risk_level (risk_level),
    CONSTRAINT fk_fund_company FOREIGN KEY (company_id) REFERENCES fund_company (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund_manager_rel (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fund_id BIGINT NOT NULL,
    manager_id BIGINT NOT NULL,
    start_date DATETIME DEFAULT NULL,
    end_date DATETIME DEFAULT NULL,
    current_flag TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_fund_manager_rel (fund_id, manager_id, start_date),
    KEY idx_fund_manager_rel_manager_id (manager_id),
    CONSTRAINT fk_fund_manager_rel_fund FOREIGN KEY (fund_id) REFERENCES fund (id),
    CONSTRAINT fk_fund_manager_rel_manager FOREIGN KEY (manager_id) REFERENCES fund_manager (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund_nav (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fund_id BIGINT NOT NULL,
    nav_date DATETIME NOT NULL,
    nav DECIMAL(18, 6) NOT NULL,
    accumulated_nav DECIMAL(18, 6) DEFAULT NULL,
    daily_growth_rate DECIMAL(8, 4) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_fund_nav_date (fund_id, nav_date),
    KEY idx_fund_nav_nav_date (nav_date),
    CONSTRAINT fk_fund_nav_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund_tag (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tag_code VARCHAR(64) NOT NULL,
    tag_name VARCHAR(64) NOT NULL,
    tag_type VARCHAR(64) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_fund_tag_code (tag_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund_tag_rel (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fund_id BIGINT NOT NULL,
    tag_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_fund_tag_rel (fund_id, tag_id),
    KEY idx_fund_tag_rel_tag_id (tag_id),
    CONSTRAINT fk_fund_tag_rel_fund FOREIGN KEY (fund_id) REFERENCES fund (id),
    CONSTRAINT fk_fund_tag_rel_tag FOREIGN KEY (tag_id) REFERENCES fund_tag (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
