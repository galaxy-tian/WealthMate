ALTER TABLE strategy_backtest_nav
    ADD COLUMN daily_return DECIMAL(20, 6) DEFAULT NULL AFTER nav_value;

ALTER TABLE strategy_warning
    ADD COLUMN handled_by BIGINT DEFAULT NULL AFTER handled_at,
    ADD COLUMN handle_opinion VARCHAR(500) DEFAULT NULL AFTER handled_by,
    ADD KEY idx_strategy_warning_handled_by (handled_by);
