USE advisor_unified_v3;
CREATE TABLE IF NOT EXISTS ua_strategy_risk_observation (
 strategy_id BIGINT PRIMARY KEY,
 previous_level VARCHAR(32),
 risk_level VARCHAR(32) NOT NULL,
 observed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 FOREIGN KEY(strategy_id) REFERENCES strategy(id) ON DELETE CASCADE
);
INSERT IGNORE INTO ua_strategy_risk_observation(strategy_id,risk_level)
SELECT id,risk_level FROM strategy WHERE risk_level IS NOT NULL;
