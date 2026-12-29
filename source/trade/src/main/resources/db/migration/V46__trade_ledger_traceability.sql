ALTER TABLE transaction_flow
    ADD COLUMN trade_order_id BIGINT DEFAULT NULL AFTER product_id,
    ADD COLUMN delivery_order_id BIGINT DEFAULT NULL AFTER trade_order_id,
    ADD COLUMN business_key VARCHAR(128) DEFAULT NULL AFTER delivery_order_id,
    ADD COLUMN source_type VARCHAR(64) DEFAULT NULL AFTER business_key,
    ADD COLUMN source_id BIGINT DEFAULT NULL AFTER source_type,
    ADD COLUMN reversal_of_flow_id BIGINT DEFAULT NULL AFTER source_id,
    ADD COLUMN idempotency_key VARCHAR(160) DEFAULT NULL AFTER reversal_of_flow_id;

CREATE INDEX idx_transaction_flow_trade_order_id ON transaction_flow (trade_order_id);
CREATE INDEX idx_transaction_flow_delivery_order_id ON transaction_flow (delivery_order_id);
CREATE INDEX idx_transaction_flow_business_key ON transaction_flow (business_key);
CREATE INDEX idx_transaction_flow_source ON transaction_flow (source_type, source_id);
CREATE INDEX idx_transaction_flow_reversal ON transaction_flow (reversal_of_flow_id);
CREATE UNIQUE INDEX uk_transaction_flow_idempotency_key ON transaction_flow (idempotency_key);

ALTER TABLE fee_detail
    ADD COLUMN transaction_flow_id BIGINT DEFAULT NULL AFTER settlement_id,
    ADD COLUMN delivery_order_id BIGINT DEFAULT NULL AFTER transaction_flow_id,
    ADD COLUMN business_key VARCHAR(128) DEFAULT NULL AFTER delivery_order_id,
    ADD COLUMN source_type VARCHAR(64) DEFAULT NULL AFTER business_key,
    ADD COLUMN source_id BIGINT DEFAULT NULL AFTER source_type,
    ADD COLUMN reversal_of_fee_id BIGINT DEFAULT NULL AFTER source_id,
    ADD COLUMN idempotency_key VARCHAR(160) DEFAULT NULL AFTER reversal_of_fee_id;

CREATE INDEX idx_fee_detail_transaction_flow_id ON fee_detail (transaction_flow_id);
CREATE INDEX idx_fee_detail_delivery_order_id ON fee_detail (delivery_order_id);
CREATE INDEX idx_fee_detail_business_key ON fee_detail (business_key);
CREATE INDEX idx_fee_detail_source ON fee_detail (source_type, source_id);
CREATE INDEX idx_fee_detail_reversal ON fee_detail (reversal_of_fee_id);
CREATE UNIQUE INDEX uk_fee_detail_idempotency_key ON fee_detail (idempotency_key);

CREATE TABLE position_change_log (
    id BIGINT NOT NULL AUTO_INCREMENT,
    wealth_account_id BIGINT NOT NULL,
    fund_id BIGINT NOT NULL,
    trade_order_id BIGINT DEFAULT NULL,
    delivery_order_id BIGINT DEFAULT NULL,
    business_key VARCHAR(128) DEFAULT NULL,
    source_type VARCHAR(64) DEFAULT NULL,
    source_id BIGINT DEFAULT NULL,
    change_type VARCHAR(64) NOT NULL,
    before_quantity DECIMAL(20, 6) NOT NULL DEFAULT 0.000000,
    change_quantity DECIMAL(20, 6) NOT NULL DEFAULT 0.000000,
    after_quantity DECIMAL(20, 6) NOT NULL DEFAULT 0.000000,
    unit_nav DECIMAL(20, 6) DEFAULT NULL,
    change_amount DECIMAL(20, 6) NOT NULL DEFAULT 0.000000,
    before_cost_amount DECIMAL(20, 6) NOT NULL DEFAULT 0.000000,
    cost_change_amount DECIMAL(20, 6) NOT NULL DEFAULT 0.000000,
    after_cost_amount DECIMAL(20, 6) NOT NULL DEFAULT 0.000000,
    is_reversal TINYINT(1) NOT NULL DEFAULT 0,
    reversal_of_log_id BIGINT DEFAULT NULL,
    remark VARCHAR(500) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_position_change_delivery (delivery_order_id, wealth_account_id, fund_id, change_type),
    KEY idx_position_change_account_fund_time (wealth_account_id, fund_id, created_at),
    KEY idx_position_change_trade_order (trade_order_id),
    KEY idx_position_change_delivery_order (delivery_order_id),
    KEY idx_position_change_business_key (business_key),
    KEY idx_position_change_source (source_type, source_id),
    KEY idx_position_change_reversal (reversal_of_log_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE trade_reconciliation_issue (
    id BIGINT NOT NULL AUTO_INCREMENT,
    issue_code VARCHAR(64) NOT NULL,
    issue_type VARCHAR(64) NOT NULL,
    risk_level VARCHAR(16) NOT NULL,
    status VARCHAR(64) NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    wealth_account_id BIGINT DEFAULT NULL,
    source_trade_order_id BIGINT DEFAULT NULL,
    source_delivery_order_id BIGINT DEFAULT NULL,
    source_audit_no VARCHAR(64) DEFAULT NULL,
    blocking_reasons VARCHAR(500) DEFAULT NULL,
    evidence_level VARCHAR(64) DEFAULT NULL,
    detail_json JSON DEFAULT NULL,
    discovered_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_reviewed_at DATETIME DEFAULT NULL,
    resolution_note VARCHAR(500) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_trade_reconciliation_issue_code (issue_code),
    KEY idx_trade_reconciliation_issue_status (status),
    KEY idx_trade_reconciliation_issue_account (wealth_account_id),
    KEY idx_trade_reconciliation_issue_source_order (source_trade_order_id),
    KEY idx_trade_reconciliation_issue_source_delivery (source_delivery_order_id),
    KEY idx_trade_reconciliation_issue_audit_no (source_audit_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO trade_reconciliation_issue (
    issue_code,
    issue_type,
    risk_level,
    status,
    title,
    description,
    wealth_account_id,
    source_trade_order_id,
    source_delivery_order_id,
    source_audit_no,
    blocking_reasons,
    evidence_level,
    detail_json,
    discovered_at,
    last_reviewed_at,
    resolution_note
) VALUES (
    'ERR-062',
    'HISTORICAL_LINKAGE_CONFLICT',
    'P0',
    'PENDING_MANUAL_EVIDENCE',
    'ERR-062 历史补单关联错误隔离',
    '账户 78 的历史补单错误关联到订单 364、交割 674；原订单和原交割实际属于账户 2。现金影响 UNPROVEN，禁止自动冲正。',
    78,
    364,
    674,
    'ERR-062',
    'HISTORICAL_LINKAGE_CONFLICT,CASH_EVIDENCE_UNPROVEN',
    'UNPROVEN',
    JSON_OBJECT(
        'suspected_excess_shares', JSON_ARRAY(
            JSON_OBJECT('fund_id', 6, 'share', 4814.992787),
            JSON_OBJECT('fund_id', 7, 'share', 4978.065995)
        ),
        'record_only_fees', JSON_ARRAY(362, 366),
        'original_order_account_id', 2,
        'original_delivery_account_id', 2,
        'auto_repair_allowed', false,
        'approval_conclusion', 'PENDING_MANUAL_APPROVAL'
    ),
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    '证据不足，禁止自动修复；等待人工补证和审批'
) ON DUPLICATE KEY UPDATE issue_code = issue_code;

INSERT INTO trade_reconciliation_issue (
    issue_code,
    issue_type,
    risk_level,
    status,
    title,
    description,
    wealth_account_id,
    source_trade_order_id,
    source_delivery_order_id,
    source_audit_no,
    blocking_reasons,
    evidence_level,
    detail_json,
    discovered_at,
    last_reviewed_at,
    resolution_note
) VALUES (
    'ERR-063',
    'HISTORICAL_LINKAGE_CONFLICT',
    'P0',
    'PENDING_MANUAL_EVIDENCE',
    'ERR-063 历史补单关联错误隔离',
    '账户 80 的历史补单错误关联到订单 364、交割 674；原订单和原交割实际属于账户 2。现金影响 UNPROVEN，禁止自动冲正。',
    80,
    364,
    674,
    'ERR-063',
    'HISTORICAL_LINKAGE_CONFLICT,CASH_EVIDENCE_UNPROVEN',
    'UNPROVEN',
    JSON_OBJECT(
        'suspected_excess_shares', JSON_ARRAY(
            JSON_OBJECT('fund_id', 13, 'share', 557.854392),
            JSON_OBJECT('fund_id', 14, 'share', 5513.174165)
        ),
        'record_only_fees', JSON_ARRAY(360),
        'original_order_account_id', 2,
        'original_delivery_account_id', 2,
        'auto_repair_allowed', false,
        'approval_conclusion', 'PENDING_MANUAL_APPROVAL'
    ),
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    '证据不足，禁止自动修复；等待人工补证和审批'
) ON DUPLICATE KEY UPDATE issue_code = issue_code;
