CREATE TABLE IF NOT EXISTS ai_conversation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    conversation_id VARCHAR(64) NOT NULL,
    customer_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    scene VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_conversation_id (conversation_id),
    KEY idx_ai_conversation_customer_update (customer_id, update_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ai_message (
    id BIGINT NOT NULL AUTO_INCREMENT,
    message_id VARCHAR(80) NOT NULL,
    conversation_id VARCHAR(64) NOT NULL,
    customer_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    scene VARCHAR(64) NOT NULL,
    content TEXT NOT NULL,
    client_request_id VARCHAR(80) NULL,
    model_status VARCHAR(32) NOT NULL DEFAULT 'OK',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_message_id (message_id),
    UNIQUE KEY uk_ai_message_request_role (customer_id, conversation_id, client_request_id, role),
    KEY idx_ai_message_conversation_time (conversation_id, create_time),
    KEY idx_ai_message_customer_time (customer_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
