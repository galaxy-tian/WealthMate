CREATE TABLE IF NOT EXISTS factor (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    factor_code VARCHAR(64) NOT NULL,
    factor_name VARCHAR(128) NOT NULL,
    factor_type VARCHAR(64) NOT NULL,
    target_type VARCHAR(64) NOT NULL COMMENT 'FUND / MANAGER / COMPANY',
    source_type VARCHAR(64) NOT NULL COMMENT 'MANUAL / SQL / PYTHON / DERIVED',
    formula VARCHAR(1000) DEFAULT NULL,
    description VARCHAR(500) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_factor_code (factor_code),
    KEY idx_factor_type (factor_type),
    KEY idx_factor_target_type (target_type),
    KEY idx_factor_source_type (source_type),
    KEY idx_factor_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS factor_value (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    factor_id BIGINT NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_id BIGINT NOT NULL,
    value_date DATE NOT NULL,
    factor_value DECIMAL(20, 6) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_factor_value (factor_id, target_type, target_id, value_date),
    KEY idx_factor_value_target (target_type, target_id),
    KEY idx_factor_value_date (value_date),
    CONSTRAINT fk_factor_value_factor FOREIGN KEY (factor_id) REFERENCES factor (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS factor_tree (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tree_code VARCHAR(64) NOT NULL,
    tree_name VARCHAR(128) NOT NULL,
    scene_code VARCHAR(64) DEFAULT NULL COMMENT 'SELECT_FUND / QUANT_RESEARCH / STYLE_INVEST',
    description VARCHAR(500) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_factor_tree_code (tree_code),
    KEY idx_factor_tree_scene_code (scene_code),
    KEY idx_factor_tree_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS factor_tree_node (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tree_id BIGINT NOT NULL,
    parent_id BIGINT DEFAULT NULL,
    node_name VARCHAR(128) NOT NULL,
    node_type VARCHAR(32) NOT NULL COMMENT 'CATEGORY / FACTOR',
    factor_id BIGINT DEFAULT NULL,
    sort_no INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_factor_tree_node_tree_id (tree_id),
    KEY idx_factor_tree_node_parent_id (parent_id),
    KEY idx_factor_tree_node_factor_id (factor_id),
    CONSTRAINT fk_factor_tree_node_tree FOREIGN KEY (tree_id) REFERENCES factor_tree (id),
    CONSTRAINT fk_factor_tree_node_parent FOREIGN KEY (parent_id) REFERENCES factor_tree_node (id),
    CONSTRAINT fk_factor_tree_node_factor FOREIGN KEY (factor_id) REFERENCES factor (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
