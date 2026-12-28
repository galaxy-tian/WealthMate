CREATE TABLE IF NOT EXISTS wealth_account (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_no VARCHAR(64) NOT NULL,
    customer_no VARCHAR(64) NOT NULL,
    customer_name VARCHAR(128) DEFAULT NULL,
    product_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    available_cash DECIMAL(20, 6) NOT NULL DEFAULT 0,
    total_asset DECIMAL(20, 6) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_wealth_account_no (account_no),
    KEY idx_wealth_account_product_id (product_id),
    KEY idx_wealth_account_status (status),
    CONSTRAINT fk_wealth_account_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS account_position (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    wealth_account_id BIGINT NOT NULL,
    fund_id BIGINT NOT NULL,
    share_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    market_value DECIMAL(20, 6) NOT NULL DEFAULT 0,
    cost_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_account_fund (wealth_account_id, fund_id),
    KEY idx_account_position_fund_id (fund_id),
    CONSTRAINT fk_account_position_account FOREIGN KEY (wealth_account_id) REFERENCES wealth_account (id),
    CONSTRAINT fk_account_position_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS rebalance_task (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_no VARCHAR(64) NOT NULL,
    task_name VARCHAR(128) NOT NULL,
    product_id BIGINT NOT NULL,
    trigger_reason VARCHAR(500) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED' COMMENT 'CREATED / ORDER_GENERATED / SUBMITTED / COMPLETED / CANCELLED',
    created_by BIGINT DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_rebalance_task_no (task_no),
    KEY idx_rebalance_task_product_id (product_id),
    KEY idx_rebalance_task_status (status),
    CONSTRAINT fk_rebalance_task_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS rebalance_task_account (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NOT NULL,
    wealth_account_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'MATCHED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_task_account (task_id, wealth_account_id),
    KEY idx_rebalance_task_account_account_id (wealth_account_id),
    CONSTRAINT fk_rebalance_task_account_task FOREIGN KEY (task_id) REFERENCES rebalance_task (id),
    CONSTRAINT fk_rebalance_task_account_account FOREIGN KEY (wealth_account_id) REFERENCES wealth_account (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS trade_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(64) NOT NULL,
    task_id BIGINT DEFAULT NULL,
    product_id BIGINT NOT NULL,
    wealth_account_id BIGINT NOT NULL,
    order_type VARCHAR(64) NOT NULL COMMENT 'REBALANCE / ACCOUNT_REBALANCE / ERROR_RETRY',
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED' COMMENT 'CREATED / SUBMITTED / REJECTED / CONFIRMED / FAILED',
    reject_reason VARCHAR(500) DEFAULT NULL,
    submitted_at DATETIME DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_trade_order_no (order_no),
    KEY idx_trade_order_task_id (task_id),
    KEY idx_trade_order_product_id (product_id),
    KEY idx_trade_order_account_id (wealth_account_id),
    KEY idx_trade_order_status (status),
    CONSTRAINT fk_trade_order_task FOREIGN KEY (task_id) REFERENCES rebalance_task (id),
    CONSTRAINT fk_trade_order_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id),
    CONSTRAINT fk_trade_order_account FOREIGN KEY (wealth_account_id) REFERENCES wealth_account (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS trade_order_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    fund_id BIGINT NOT NULL,
    direction VARCHAR(16) NOT NULL COMMENT 'BUY / SELL',
    amount DECIMAL(20, 6) DEFAULT NULL,
    share_amount DECIMAL(20, 6) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_trade_order_item_order_id (order_id),
    KEY idx_trade_order_item_fund_id (fund_id),
    CONSTRAINT fk_trade_order_item_order FOREIGN KEY (order_id) REFERENCES trade_order (id),
    CONSTRAINT fk_trade_order_item_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS delivery_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    delivery_no VARCHAR(64) NOT NULL,
    order_id BIGINT NOT NULL,
    order_item_id BIGINT NOT NULL,
    wealth_account_id BIGINT NOT NULL,
    fund_id BIGINT NOT NULL,
    direction VARCHAR(16) NOT NULL,
    confirmed_amount DECIMAL(20, 6) DEFAULT NULL,
    confirmed_share DECIMAL(20, 6) DEFAULT NULL,
    result VARCHAR(32) NOT NULL COMMENT 'SUCCESS / FAILED',
    error_code VARCHAR(64) DEFAULT NULL,
    error_reason VARCHAR(500) DEFAULT NULL,
    confirmed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_delivery_no (delivery_no),
    KEY idx_delivery_order_order_id (order_id),
    KEY idx_delivery_order_order_item_id (order_item_id),
    KEY idx_delivery_order_account_id (wealth_account_id),
    KEY idx_delivery_order_result (result),
    CONSTRAINT fk_delivery_order_order FOREIGN KEY (order_id) REFERENCES trade_order (id),
    CONSTRAINT fk_delivery_order_item FOREIGN KEY (order_item_id) REFERENCES trade_order_item (id),
    CONSTRAINT fk_delivery_order_account FOREIGN KEY (wealth_account_id) REFERENCES wealth_account (id),
    CONSTRAINT fk_delivery_order_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS error_handling_task (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    error_task_no VARCHAR(64) NOT NULL,
    delivery_order_id BIGINT NOT NULL,
    original_order_id BIGINT NOT NULL,
    original_order_item_id BIGINT NOT NULL,
    wealth_account_id BIGINT NOT NULL,
    original_fund_id BIGINT NOT NULL,
    replacement_fund_id BIGINT DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / REPLACED / RESUBMITTED / CLOSED',
    error_reason VARCHAR(500) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_error_task_no (error_task_no),
    KEY idx_error_handling_delivery_id (delivery_order_id),
    KEY idx_error_handling_order_id (original_order_id),
    KEY idx_error_handling_account_id (wealth_account_id),
    KEY idx_error_handling_status (status),
    CONSTRAINT fk_error_handling_delivery FOREIGN KEY (delivery_order_id) REFERENCES delivery_order (id),
    CONSTRAINT fk_error_handling_order FOREIGN KEY (original_order_id) REFERENCES trade_order (id),
    CONSTRAINT fk_error_handling_order_item FOREIGN KEY (original_order_item_id) REFERENCES trade_order_item (id),
    CONSTRAINT fk_error_handling_account FOREIGN KEY (wealth_account_id) REFERENCES wealth_account (id),
    CONSTRAINT fk_error_handling_original_fund FOREIGN KEY (original_fund_id) REFERENCES fund (id),
    CONSTRAINT fk_error_handling_replacement_fund FOREIGN KEY (replacement_fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
