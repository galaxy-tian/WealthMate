USE advisor_unified_v3;

-- Both account and product history are immutable. Published tables hold the latest calculation.
CREATE TABLE IF NOT EXISTS wm_close_run (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, nav_date DATE NOT NULL, operator_id BIGINT NOT NULL,
  started_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), finished_at DATETIME(6),
  accounts INT NOT NULL DEFAULT 0, products INT NOT NULL DEFAULT 0, skipped INT NOT NULL DEFAULT 0,
  unchanged INT NOT NULL DEFAULT 0, issues TEXT, INDEX idx_close_date(nav_date,id)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS wm_close_position (
  run_id BIGINT NOT NULL, account_id BIGINT NOT NULL, fund_id BIGINT NOT NULL, nav_date DATE NOT NULL,
  shares DECIMAL(20,6) NOT NULL, price DECIMAL(20,8) NOT NULL,
  market_value DECIMAL(20,6) NOT NULL, change_amount DECIMAL(20,6) NOT NULL,
  PRIMARY KEY(run_id,account_id,fund_id), INDEX idx_close_account(account_id,nav_date,run_id),
  FOREIGN KEY(run_id) REFERENCES wm_close_run(id)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS wm_close_balance (
  run_id BIGINT NOT NULL, account_id BIGINT NOT NULL, nav_date DATE NOT NULL,
  total_asset DECIMAL(20,6) NOT NULL, daily_income DECIMAL(20,6) NOT NULL,
  accumulated_income DECIMAL(20,6) NOT NULL, market_value DECIMAL(20,6) NOT NULL,
  PRIMARY KEY(run_id,account_id), INDEX idx_close_balance(account_id,nav_date,run_id),
  FOREIGN KEY(run_id) REFERENCES wm_close_run(id)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS wm_close_product (
  run_id BIGINT NOT NULL, product_id BIGINT NOT NULL, nav_date DATE NOT NULL,
  base_date DATE NOT NULL, base_nav DECIMAL(20,6) NOT NULL, nav DECIMAL(20,6) NOT NULL,
  components JSON NOT NULL, PRIMARY KEY(run_id,product_id), INDEX idx_close_product(product_id,nav_date,run_id),
  FOREIGN KEY(run_id) REFERENCES wm_close_run(id)
) ENGINE=InnoDB;

-- Unknown benchmark or insufficient observation periods have no numeric value.
ALTER TABLE client_report_asset_summary MODIFY benchmark_return DECIMAL(12,6) NULL, MODIFY cumulative_return DECIMAL(14,6) NULL, MODIFY period_return DECIMAL(14,6) NULL;
ALTER TABLE client_report_curve MODIFY benchmark_return DECIMAL(12,6) NULL;
ALTER TABLE client_report_risk_metric MODIFY annual_volatility DECIMAL(16,6) NULL, MODIFY max_drawdown DECIMAL(16,6) NULL, MODIFY sharpe_ratio DECIMAL(16,6) NULL, MODIFY concentration DECIMAL(16,6) NULL;
ALTER TABLE client_report_position MODIFY income_contribution DECIMAL(16,6) NULL;

-- Keep previous published reports; a corrected statement is a new version of the same period.
SET @wm_report_index=IF(EXISTS(SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='client_investment_report' AND index_name='uk_client_report_effective'),
'ALTER TABLE client_investment_report DROP INDEX uk_client_report_effective, ADD UNIQUE KEY uk_report_version (customer_id,account_id,report_type,report_period,data_version)','DO 0');
PREPARE wm_report_stmt FROM @wm_report_index;
EXECUTE wm_report_stmt;
DEALLOCATE PREPARE wm_report_stmt;
