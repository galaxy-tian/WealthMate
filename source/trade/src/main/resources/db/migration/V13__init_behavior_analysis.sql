CREATE TABLE IF NOT EXISTS behavior_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_no VARCHAR(64) NOT NULL,
    user_name VARCHAR(128) DEFAULT NULL,
    gender VARCHAR(16) DEFAULT NULL,
    age INT DEFAULT NULL,
    region VARCHAR(128) DEFAULT NULL,
    risk_level VARCHAR(32) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_behavior_user_no (user_no),
    KEY idx_behavior_user_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS behavior_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL,
    user_no VARCHAR(64) DEFAULT NULL,
    anonymous_id VARCHAR(128) DEFAULT NULL,
    session_id VARCHAR(128) DEFAULT NULL,
    channel VARCHAR(32) NOT NULL COMMENT 'WEB / MINI_PROGRAM / HARMONY',
    event_type VARCHAR(64) NOT NULL COMMENT 'PAGE_VIEW / CLICK / SEARCH / FORM_SUBMIT / PRODUCT_VIEW / TRADE_INTENT',
    page_code VARCHAR(128) DEFAULT NULL,
    page_name VARCHAR(128) DEFAULT NULL,
    element_code VARCHAR(128) DEFAULT NULL,
    element_name VARCHAR(128) DEFAULT NULL,
    keyword VARCHAR(255) DEFAULT NULL,
    biz_type VARCHAR(64) DEFAULT NULL,
    biz_id VARCHAR(64) DEFAULT NULL,
    event_time DATETIME NOT NULL,
    ip VARCHAR(64) DEFAULT NULL,
    user_agent VARCHAR(500) DEFAULT NULL,
    properties_json TEXT DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_behavior_event_id (event_id),
    KEY idx_behavior_event_user_no (user_no),
    KEY idx_behavior_event_anonymous_id (anonymous_id),
    KEY idx_behavior_event_session_id (session_id),
    KEY idx_behavior_event_channel (channel),
    KEY idx_behavior_event_type (event_type),
    KEY idx_behavior_event_time (event_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_session (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id VARCHAR(128) NOT NULL,
    user_no VARCHAR(64) DEFAULT NULL,
    anonymous_id VARCHAR(128) DEFAULT NULL,
    channel VARCHAR(32) NOT NULL,
    start_time DATETIME NOT NULL,
    last_active_time DATETIME NOT NULL,
    end_time DATETIME DEFAULT NULL,
    duration_seconds BIGINT DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_session_id (session_id),
    KEY idx_user_session_user_no (user_no),
    KEY idx_user_session_last_active_time (last_active_time),
    KEY idx_user_session_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_profile (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_no VARCHAR(64) NOT NULL,
    active_score DECIMAL(20, 6) NOT NULL DEFAULT 0,
    invest_intent_score DECIMAL(20, 6) NOT NULL DEFAULT 0,
    preferred_channel VARCHAR(32) DEFAULT NULL,
    preferred_product_type VARCHAR(64) DEFAULT NULL,
    last_visit_time DATETIME DEFAULT NULL,
    total_page_views BIGINT NOT NULL DEFAULT 0,
    total_clicks BIGINT NOT NULL DEFAULT 0,
    total_searches BIGINT NOT NULL DEFAULT 0,
    total_trade_intents BIGINT NOT NULL DEFAULT 0,
    profile_json TEXT DEFAULT NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_profile_user_no (user_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_segment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    segment_code VARCHAR(64) NOT NULL,
    segment_name VARCHAR(128) NOT NULL,
    description VARCHAR(500) DEFAULT NULL,
    rule_json TEXT DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_segment_code (segment_code),
    KEY idx_user_segment_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_segment_rel (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    segment_id BIGINT NOT NULL,
    user_no VARCHAR(64) NOT NULL,
    score DECIMAL(20, 6) DEFAULT NULL,
    calculated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_segment_user (segment_id, user_no),
    KEY idx_user_segment_rel_user_no (user_no),
    CONSTRAINT fk_user_segment_rel_segment FOREIGN KEY (segment_id) REFERENCES user_segment (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS realtime_metric (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    metric_code VARCHAR(64) NOT NULL,
    metric_name VARCHAR(128) NOT NULL,
    metric_value DECIMAL(20, 6) NOT NULL,
    dimension_key VARCHAR(128) DEFAULT NULL,
    dimension_value VARCHAR(128) DEFAULT NULL,
    window_start DATETIME NOT NULL,
    window_end DATETIME NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_realtime_metric_code (metric_code),
    KEY idx_realtime_metric_window (window_start, window_end)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
