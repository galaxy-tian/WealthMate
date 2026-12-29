CREATE TABLE IF NOT EXISTS portfolio_product (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_code VARCHAR(64) NOT NULL,
    product_name VARCHAR(128) NOT NULL,
    strategy_id BIGINT NOT NULL,
    risk_level VARCHAR(32) NOT NULL,
    invest_period VARCHAR(32) DEFAULT NULL COMMENT 'SHORT / MID / LONG',
    product_type VARCHAR(64) DEFAULT NULL COMMENT 'FOF / FUND_INDEX / TIMING / ASSET_ALLOC',
    description VARCHAR(500) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PENDING_APPROVAL / APPROVED / REJECTED / LISTED / SUSPENDED / TERMINATED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_portfolio_product_code (product_code),
    KEY idx_portfolio_product_strategy_id (strategy_id),
    KEY idx_portfolio_product_status (status),
    CONSTRAINT fk_portfolio_product_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS portfolio_holding (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    fund_id BIGINT NOT NULL,
    target_weight DECIMAL(10, 6) NOT NULL,
    min_weight DECIMAL(10, 6) DEFAULT NULL,
    max_weight DECIMAL(10, 6) DEFAULT NULL,
    sort_no INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_product_fund (product_id, fund_id),
    KEY idx_portfolio_holding_fund_id (fund_id),
    CONSTRAINT fk_portfolio_holding_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id),
    CONSTRAINT fk_portfolio_holding_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS product_approval (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    approval_type VARCHAR(64) NOT NULL DEFAULT 'LISTING',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED',
    submitter_id BIGINT DEFAULT NULL,
    approver_id BIGINT DEFAULT NULL,
    opinion VARCHAR(500) DEFAULT NULL,
    submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at DATETIME DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_product_approval_product_id (product_id),
    KEY idx_product_approval_status (status),
    CONSTRAINT fk_product_approval_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS product_risk_rule (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    rule_code VARCHAR(64) NOT NULL,
    rule_name VARCHAR(128) NOT NULL,
    rule_value VARCHAR(255) DEFAULT NULL,
    enabled TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_product_risk_rule_product_id (product_id),
    CONSTRAINT fk_product_risk_rule_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS product_performance (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    performance_date DATE NOT NULL,
    nav DECIMAL(20, 6) NOT NULL,
    daily_return DECIMAL(20, 6) DEFAULT NULL,
    cumulative_return DECIMAL(20, 6) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_product_performance (product_id, performance_date),
    KEY idx_product_performance_date (performance_date),
    CONSTRAINT fk_product_performance_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
