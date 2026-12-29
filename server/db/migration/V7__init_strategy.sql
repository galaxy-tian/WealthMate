CREATE TABLE IF NOT EXISTS strategy (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    strategy_code VARCHAR(64) NOT NULL,
    strategy_name VARCHAR(128) NOT NULL,
    strategy_type VARCHAR(64) NOT NULL COMMENT 'ASSET_ALLOC / FOF / FUND_INDEX / TIMING',
    risk_level VARCHAR(32) NOT NULL,
    description VARCHAR(500) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_strategy_code (strategy_code),
    KEY idx_strategy_type (strategy_type),
    KEY idx_strategy_risk_level (risk_level),
    KEY idx_strategy_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS strategy_holding (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    strategy_id BIGINT NOT NULL,
    fund_id BIGINT NOT NULL,
    target_weight DECIMAL(10, 6) NOT NULL,
    sort_no INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_strategy_fund (strategy_id, fund_id),
    KEY idx_strategy_holding_fund_id (fund_id),
    CONSTRAINT fk_strategy_holding_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id),
    CONSTRAINT fk_strategy_holding_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS strategy_backtest (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    strategy_id BIGINT NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    annual_return DECIMAL(20, 6) DEFAULT NULL,
    max_drawdown DECIMAL(20, 6) DEFAULT NULL,
    volatility DECIMAL(20, 6) DEFAULT NULL,
    sharpe_ratio DECIMAL(20, 6) DEFAULT NULL,
    description VARCHAR(500) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_strategy_backtest_strategy_id (strategy_id),
    CONSTRAINT fk_strategy_backtest_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS strategy_factor_score (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    strategy_id BIGINT NOT NULL,
    fund_id BIGINT NOT NULL,
    score_date DATE NOT NULL,
    total_score DECIMAL(20, 6) NOT NULL,
    detail_json TEXT DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_strategy_fund_score (strategy_id, fund_id, score_date),
    KEY idx_strategy_factor_score_fund_id (fund_id),
    CONSTRAINT fk_strategy_factor_score_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id),
    CONSTRAINT fk_strategy_factor_score_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
