USE advisor_unified_v3;
CREATE TABLE IF NOT EXISTS wm_close_strategy(
    run_id BIGINT NOT NULL, strategy_id BIGINT NOT NULL, strategy_version INT NOT NULL,
    nav_date DATE NOT NULL, base_date DATE NULL, nav DECIMAL(20,6) NOT NULL,
    PRIMARY KEY(run_id,strategy_id), KEY idx_strategy_date(strategy_id,nav_date),
    FOREIGN KEY(run_id) REFERENCES wm_close_run(id)
) ENGINE=InnoDB;
