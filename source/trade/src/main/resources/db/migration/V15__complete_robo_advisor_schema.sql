CREATE TABLE IF NOT EXISTS customer (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_no VARCHAR(64) NOT NULL,
    customer_name VARCHAR(128) NOT NULL,
    mobile VARCHAR(32) DEFAULT NULL,
    email VARCHAR(128) DEFAULT NULL,
    gender VARCHAR(16) DEFAULT NULL,
    age INT DEFAULT NULL,
    region VARCHAR(128) DEFAULT NULL,
    risk_level VARCHAR(32) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_customer_no (customer_no),
    KEY idx_customer_mobile (mobile),
    KEY idx_customer_risk_level (risk_level),
    KEY idx_customer_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS customer_kyc_question (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    question_code VARCHAR(64) NOT NULL,
    question_text VARCHAR(500) NOT NULL,
    question_type VARCHAR(32) NOT NULL DEFAULT 'SINGLE',
    sort_no INT NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_customer_kyc_question_code (question_code),
    KEY idx_customer_kyc_question_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS customer_kyc_option (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    question_id BIGINT NOT NULL,
    option_code VARCHAR(64) NOT NULL,
    option_text VARCHAR(500) NOT NULL,
    score DECIMAL(10, 2) NOT NULL DEFAULT 0,
    sort_no INT NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_customer_kyc_option_code (question_id, option_code),
    KEY idx_customer_kyc_option_question_id (question_id),
    CONSTRAINT fk_customer_kyc_option_question FOREIGN KEY (question_id) REFERENCES customer_kyc_question (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS customer_kyc_answer (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    option_id BIGINT DEFAULT NULL,
    answer_text VARCHAR(500) DEFAULT NULL,
    batch_no VARCHAR(64) NOT NULL,
    answered_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_customer_kyc_answer_customer_id (customer_id),
    KEY idx_customer_kyc_answer_batch_no (batch_no),
    KEY idx_customer_kyc_answer_question_id (question_id),
    CONSTRAINT fk_customer_kyc_answer_customer FOREIGN KEY (customer_id) REFERENCES customer (id),
    CONSTRAINT fk_customer_kyc_answer_question FOREIGN KEY (question_id) REFERENCES customer_kyc_question (id),
    CONSTRAINT fk_customer_kyc_answer_option FOREIGN KEY (option_id) REFERENCES customer_kyc_option (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS customer_risk_assessment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    batch_no VARCHAR(64) NOT NULL,
    total_score DECIMAL(20, 6) NOT NULL DEFAULT 0,
    risk_level VARCHAR(32) NOT NULL,
    assess_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expire_time DATETIME DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'VALID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_customer_risk_assessment_batch (batch_no),
    KEY idx_customer_risk_assessment_customer_id (customer_id),
    KEY idx_customer_risk_assessment_status (status),
    CONSTRAINT fk_customer_risk_assessment_customer FOREIGN KEY (customer_id) REFERENCES customer (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS suitability_check (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    customer_risk_level VARCHAR(32) DEFAULT NULL,
    product_risk_level VARCHAR(32) DEFAULT NULL,
    check_result VARCHAR(32) NOT NULL COMMENT 'PASS / FAIL / CONFIRM_REQUIRED',
    mismatch_reason VARCHAR(500) DEFAULT NULL,
    confirm_required TINYINT NOT NULL DEFAULT 0,
    customer_confirmed TINYINT NOT NULL DEFAULT 0,
    checked_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_suitability_check_customer_id (customer_id),
    KEY idx_suitability_check_product_id (product_id),
    KEY idx_suitability_check_result (check_result),
    CONSTRAINT fk_suitability_check_customer FOREIGN KEY (customer_id) REFERENCES customer (id),
    CONSTRAINT fk_suitability_check_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS agreement_template (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    template_code VARCHAR(64) NOT NULL,
    template_name VARCHAR(128) NOT NULL,
    template_content TEXT NOT NULL,
    version VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_agreement_template_code_version (template_code, version),
    KEY idx_agreement_template_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS investment_agreement (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    agreement_no VARCHAR(64) NOT NULL,
    customer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    template_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'SIGNED' COMMENT 'SIGNED / REVOKED / TERMINATED',
    signed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at DATETIME DEFAULT NULL,
    terminated_at DATETIME DEFAULT NULL,
    remark VARCHAR(500) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_investment_agreement_no (agreement_no),
    KEY idx_investment_agreement_customer_id (customer_id),
    KEY idx_investment_agreement_product_id (product_id),
    KEY idx_investment_agreement_status (status),
    CONSTRAINT fk_investment_agreement_customer FOREIGN KEY (customer_id) REFERENCES customer (id),
    CONSTRAINT fk_investment_agreement_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id),
    CONSTRAINT fk_investment_agreement_template FOREIGN KEY (template_id) REFERENCES agreement_template (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE wealth_account
    ADD COLUMN customer_id BIGINT DEFAULT NULL AFTER id,
    ADD COLUMN frozen_amount DECIMAL(20, 6) NOT NULL DEFAULT 0 AFTER available_cash,
    ADD KEY idx_wealth_account_customer_id (customer_id),
    ADD CONSTRAINT fk_wealth_account_customer FOREIGN KEY (customer_id) REFERENCES customer (id);

CREATE TABLE IF NOT EXISTS wealth_account_asset (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    asset_date DATE NOT NULL,
    total_asset DECIMAL(20, 6) NOT NULL DEFAULT 0,
    available_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    frozen_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    market_value DECIMAL(20, 6) NOT NULL DEFAULT 0,
    accumulated_income DECIMAL(20, 6) NOT NULL DEFAULT 0,
    daily_income DECIMAL(20, 6) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_wealth_account_asset_date (account_id, asset_date),
    KEY idx_wealth_account_asset_date (asset_date),
    CONSTRAINT fk_wealth_account_asset_account FOREIGN KEY (account_id) REFERENCES wealth_account (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS income_detail (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    fund_id BIGINT DEFAULT NULL,
    income_date DATE NOT NULL,
    income_type VARCHAR(64) NOT NULL,
    income_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    accumulated_income DECIMAL(20, 6) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_income_detail_account_id (account_id),
    KEY idx_income_detail_product_id (product_id),
    KEY idx_income_detail_fund_id (fund_id),
    KEY idx_income_detail_date (income_date),
    CONSTRAINT fk_income_detail_account FOREIGN KEY (account_id) REFERENCES wealth_account (id),
    CONSTRAINT fk_income_detail_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id),
    CONSTRAINT fk_income_detail_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fee_detail (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    fee_type VARCHAR(64) NOT NULL,
    fee_amount DECIMAL(20, 6) NOT NULL DEFAULT 0,
    fee_date DATE NOT NULL,
    fee_rate DECIMAL(10, 6) DEFAULT NULL,
    remark VARCHAR(500) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_fee_detail_account_id (account_id),
    KEY idx_fee_detail_product_id (product_id),
    KEY idx_fee_detail_date (fee_date),
    CONSTRAINT fk_fee_detail_account FOREIGN KEY (account_id) REFERENCES wealth_account (id),
    CONSTRAINT fk_fee_detail_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS transaction_flow (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    customer_id BIGINT DEFAULT NULL,
    product_id BIGINT NOT NULL,
    flow_no VARCHAR(64) NOT NULL,
    flow_type VARCHAR(64) NOT NULL COMMENT 'BUY / REDEEM / FEE / DIVIDEND / TRANSFER',
    amount DECIMAL(20, 6) NOT NULL,
    before_amount DECIMAL(20, 6) DEFAULT NULL,
    after_amount DECIMAL(20, 6) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'SUCCESS',
    flow_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark VARCHAR(500) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_transaction_flow_no (flow_no),
    KEY idx_transaction_flow_account_id (account_id),
    KEY idx_transaction_flow_customer_id (customer_id),
    KEY idx_transaction_flow_product_id (product_id),
    KEY idx_transaction_flow_time (flow_time),
    CONSTRAINT fk_transaction_flow_account FOREIGN KEY (account_id) REFERENCES wealth_account (id),
    CONSTRAINT fk_transaction_flow_customer FOREIGN KEY (customer_id) REFERENCES customer (id),
    CONSTRAINT fk_transaction_flow_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund_return (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fund_id BIGINT NOT NULL,
    return_date DATE NOT NULL,
    return_1w DECIMAL(20, 6) DEFAULT NULL,
    return_1m DECIMAL(20, 6) DEFAULT NULL,
    return_3m DECIMAL(20, 6) DEFAULT NULL,
    return_6m DECIMAL(20, 6) DEFAULT NULL,
    return_1y DECIMAL(20, 6) DEFAULT NULL,
    return_3y DECIMAL(20, 6) DEFAULT NULL,
    return_since_inception DECIMAL(20, 6) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_fund_return_date (fund_id, return_date),
    KEY idx_fund_return_date (return_date),
    CONSTRAINT fk_fund_return_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund_risk_metric (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fund_id BIGINT NOT NULL,
    metric_date DATE NOT NULL,
    volatility DECIMAL(20, 6) DEFAULT NULL,
    max_drawdown DECIMAL(20, 6) DEFAULT NULL,
    sharpe_ratio DECIMAL(20, 6) DEFAULT NULL,
    standard_deviation DECIMAL(20, 6) DEFAULT NULL,
    downside_deviation DECIMAL(20, 6) DEFAULT NULL,
    beta DECIMAL(20, 6) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_fund_risk_metric_date (fund_id, metric_date),
    KEY idx_fund_risk_metric_date (metric_date),
    CONSTRAINT fk_fund_risk_metric_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund_holding (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fund_id BIGINT NOT NULL,
    report_date DATE NOT NULL,
    holding_name VARCHAR(128) NOT NULL,
    holding_code VARCHAR(64) DEFAULT NULL,
    holding_type VARCHAR(64) NOT NULL,
    market_value DECIMAL(20, 6) DEFAULT NULL,
    ratio DECIMAL(10, 6) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_fund_holding_fund_id (fund_id),
    KEY idx_fund_holding_report_date (report_date),
    CONSTRAINT fk_fund_holding_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund_industry_allocation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fund_id BIGINT NOT NULL,
    report_date DATE NOT NULL,
    industry_name VARCHAR(128) NOT NULL,
    ratio DECIMAL(10, 6) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_fund_industry_allocation (fund_id, report_date, industry_name),
    KEY idx_fund_industry_allocation_date (report_date),
    CONSTRAINT fk_fund_industry_allocation_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund_announcement (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fund_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    announcement_type VARCHAR(64) DEFAULT NULL,
    publish_date DATE NOT NULL,
    content TEXT DEFAULT NULL,
    source_url VARCHAR(500) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_fund_announcement_fund_id (fund_id),
    KEY idx_fund_announcement_publish_date (publish_date),
    CONSTRAINT fk_fund_announcement_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund_pool (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fund_id BIGINT NOT NULL,
    pool_status VARCHAR(32) NOT NULL DEFAULT 'IN_POOL',
    in_reason VARCHAR(500) DEFAULT NULL,
    out_reason VARCHAR(500) DEFAULT NULL,
    created_by BIGINT DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_fund_pool_fund (fund_id),
    KEY idx_fund_pool_status (pool_status),
    CONSTRAINT fk_fund_pool_fund FOREIGN KEY (fund_id) REFERENCES fund (id),
    CONSTRAINT fk_fund_pool_created_by FOREIGN KEY (created_by) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fund_pool_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fund_pool_id BIGINT NOT NULL,
    audit_type VARCHAR(32) NOT NULL COMMENT 'IN / OUT',
    audit_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    auditor_id BIGINT DEFAULT NULL,
    audit_opinion VARCHAR(500) DEFAULT NULL,
    audit_time DATETIME DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_fund_pool_audit_pool_id (fund_pool_id),
    KEY idx_fund_pool_audit_status (audit_status),
    CONSTRAINT fk_fund_pool_audit_pool FOREIGN KEY (fund_pool_id) REFERENCES fund_pool (id),
    CONSTRAINT fk_fund_pool_audit_auditor FOREIGN KEY (auditor_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS factor_import_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    batch_no VARCHAR(64) NOT NULL,
    file_name VARCHAR(255) DEFAULT NULL,
    source_type VARCHAR(64) DEFAULT NULL,
    import_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    total_count INT NOT NULL DEFAULT 0,
    success_count INT NOT NULL DEFAULT 0,
    fail_count INT NOT NULL DEFAULT 0,
    error_message TEXT DEFAULT NULL,
    created_by BIGINT DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_factor_import_log_batch_no (batch_no),
    KEY idx_factor_import_log_status (import_status),
    CONSTRAINT fk_factor_import_log_created_by FOREIGN KEY (created_by) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS derived_factor_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    derived_factor_id BIGINT NOT NULL,
    factor_id BIGINT NOT NULL,
    weight DECIMAL(10, 6) NOT NULL DEFAULT 0,
    sort_no INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_derived_factor_item (derived_factor_id, factor_id),
    CONSTRAINT fk_derived_factor_item_derived FOREIGN KEY (derived_factor_id) REFERENCES factor (id),
    CONSTRAINT fk_derived_factor_item_factor FOREIGN KEY (factor_id) REFERENCES factor (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS style_factor (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    style_code VARCHAR(64) NOT NULL,
    style_name VARCHAR(128) NOT NULL,
    factor_id BIGINT NOT NULL,
    weight DECIMAL(10, 6) NOT NULL DEFAULT 0,
    threshold_value DECIMAL(20, 6) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_style_factor (style_code, factor_id),
    KEY idx_style_factor_status (status),
    CONSTRAINT fk_style_factor_factor FOREIGN KEY (factor_id) REFERENCES factor (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS strategy_asset_allocation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    strategy_id BIGINT NOT NULL,
    asset_type VARCHAR(64) NOT NULL,
    target_ratio DECIMAL(10, 6) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_strategy_asset_allocation (strategy_id, asset_type),
    CONSTRAINT fk_strategy_asset_allocation_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS strategy_rebalance_rule (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    strategy_id BIGINT NOT NULL,
    threshold_value DECIMAL(10, 6) DEFAULT NULL,
    cycle VARCHAR(64) DEFAULT NULL,
    min_trade_amount DECIMAL(20, 6) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_strategy_rebalance_rule_strategy_id (strategy_id),
    KEY idx_strategy_rebalance_rule_status (status),
    CONSTRAINT fk_strategy_rebalance_rule_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS strategy_rebalance_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    strategy_id BIGINT NOT NULL,
    before_snapshot TEXT DEFAULT NULL,
    after_snapshot TEXT DEFAULT NULL,
    reason VARCHAR(500) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    created_by BIGINT DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_strategy_rebalance_record_strategy_id (strategy_id),
    KEY idx_strategy_rebalance_record_status (status),
    CONSTRAINT fk_strategy_rebalance_record_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id),
    CONSTRAINT fk_strategy_rebalance_record_created_by FOREIGN KEY (created_by) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS strategy_backtest_nav (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    backtest_id BIGINT NOT NULL,
    nav_date DATE NOT NULL,
    nav_value DECIMAL(20, 6) NOT NULL,
    drawdown DECIMAL(20, 6) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_strategy_backtest_nav_date (backtest_id, nav_date),
    KEY idx_strategy_backtest_nav_date (nav_date),
    CONSTRAINT fk_strategy_backtest_nav_backtest FOREIGN KEY (backtest_id) REFERENCES strategy_backtest (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS strategy_warning (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    strategy_id BIGINT NOT NULL,
    warning_type VARCHAR(64) NOT NULL,
    warning_level VARCHAR(32) NOT NULL,
    warning_message VARCHAR(500) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    warning_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    handled_at DATETIME DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_strategy_warning_strategy_id (strategy_id),
    KEY idx_strategy_warning_status (status),
    KEY idx_strategy_warning_time (warning_time),
    CONSTRAINT fk_strategy_warning_strategy FOREIGN KEY (strategy_id) REFERENCES strategy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS rebalance_task_detail (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NOT NULL,
    fund_id BIGINT NOT NULL,
    old_weight DECIMAL(10, 6) DEFAULT NULL,
    new_weight DECIMAL(10, 6) NOT NULL DEFAULT 0,
    diff_weight DECIMAL(10, 6) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_rebalance_task_detail (task_id, fund_id),
    KEY idx_rebalance_task_detail_fund_id (fund_id),
    CONSTRAINT fk_rebalance_task_detail_task FOREIGN KEY (task_id) REFERENCES rebalance_task (id),
    CONSTRAINT fk_rebalance_task_detail_fund FOREIGN KEY (fund_id) REFERENCES fund (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS account_rebalance (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    rebalance_reason VARCHAR(500) DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_account_rebalance_account_id (account_id),
    KEY idx_account_rebalance_product_id (product_id),
    KEY idx_account_rebalance_status (status),
    CONSTRAINT fk_account_rebalance_account FOREIGN KEY (account_id) REFERENCES wealth_account (id),
    CONSTRAINT fk_account_rebalance_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS portfolio_product_rule (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    min_buy_amount DECIMAL(20, 6) DEFAULT NULL,
    min_append_amount DECIMAL(20, 6) DEFAULT NULL,
    min_redeem_amount DECIMAL(20, 6) DEFAULT NULL,
    lock_period_days INT DEFAULT NULL,
    fee_rule TEXT DEFAULT NULL,
    redeem_rule TEXT DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_portfolio_product_rule_product (product_id),
    CONSTRAINT fk_portfolio_product_rule_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS portfolio_product_disclosure (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    disclosure_type VARCHAR(64) NOT NULL,
    content TEXT DEFAULT NULL,
    file_url VARCHAR(500) DEFAULT NULL,
    publish_time DATETIME DEFAULT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PUBLISHED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_portfolio_product_disclosure_product_id (product_id),
    KEY idx_portfolio_product_disclosure_type (disclosure_type),
    CONSTRAINT fk_portfolio_product_disclosure_product FOREIGN KEY (product_id) REFERENCES portfolio_product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sys_menu (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    parent_id BIGINT DEFAULT NULL,
    menu_name VARCHAR(128) NOT NULL,
    menu_code VARCHAR(64) NOT NULL,
    path VARCHAR(255) DEFAULT NULL,
    component VARCHAR(255) DEFAULT NULL,
    icon VARCHAR(128) DEFAULT NULL,
    sort_no INT NOT NULL DEFAULT 0,
    status TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_sys_menu_code (menu_code),
    KEY idx_sys_menu_parent_id (parent_id),
    CONSTRAINT fk_sys_menu_parent FOREIGN KEY (parent_id) REFERENCES sys_menu (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sys_role_menu (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    role_id BIGINT NOT NULL,
    menu_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_sys_role_menu (role_id, menu_id),
    CONSTRAINT fk_sys_role_menu_role FOREIGN KEY (role_id) REFERENCES sys_role (id),
    CONSTRAINT fk_sys_role_menu_menu FOREIGN KEY (menu_id) REFERENCES sys_menu (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sys_operation_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT DEFAULT NULL,
    operation VARCHAR(128) NOT NULL,
    module VARCHAR(128) DEFAULT NULL,
    request_uri VARCHAR(255) DEFAULT NULL,
    request_method VARCHAR(16) DEFAULT NULL,
    ip VARCHAR(64) DEFAULT NULL,
    result VARCHAR(32) DEFAULT NULL,
    error_message VARCHAR(500) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_sys_operation_log_user_id (user_id),
    KEY idx_sys_operation_log_module (module),
    KEY idx_sys_operation_log_created_at (created_at),
    CONSTRAINT fk_sys_operation_log_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sys_dict (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dict_type VARCHAR(64) NOT NULL,
    dict_label VARCHAR(128) NOT NULL,
    dict_value VARCHAR(128) NOT NULL,
    sort_no INT NOT NULL DEFAULT 0,
    status TINYINT NOT NULL DEFAULT 1,
    remark VARCHAR(255) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_sys_dict_type_value (dict_type, dict_value),
    KEY idx_sys_dict_type (dict_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
