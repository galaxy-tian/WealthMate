-- Additive migration. Never rewrite holdings, portfolio definitions or the market release.
USE advisor_unified_v3;
CREATE TABLE IF NOT EXISTS ua_handoff (
  digest CHAR(64) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
  stage ENUM('RESEARCH','SIGNAL') NOT NULL,
  parent_digest CHAR(64) CHARACTER SET ascii COLLATE ascii_bin,
  packet MEDIUMTEXT NOT NULL,
  received_by BIGINT NOT NULL,
  received_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  origin ENUM('LOCAL','FILE') NOT NULL,
  strategy_id BIGINT UNIQUE, backtest_id BIGINT UNIQUE, product_id BIGINT UNIQUE,
  strategy_by BIGINT, backtest_by BIGINT, submitted_by BIGINT,
  strategy_at DATETIME, backtest_at DATETIME, submitted_at DATETIME,
  INDEX inbox(stage,received_at),
  FOREIGN KEY(parent_digest) REFERENCES ua_handoff(digest),
  FOREIGN KEY(received_by) REFERENCES ua_user(id),
  FOREIGN KEY(strategy_by) REFERENCES ua_user(id),
  FOREIGN KEY(backtest_by) REFERENCES ua_user(id),
  FOREIGN KEY(submitted_by) REFERENCES ua_user(id),
  FOREIGN KEY(strategy_id) REFERENCES strategy(id),
  FOREIGN KEY(backtest_id) REFERENCES strategy_backtest(id),
  FOREIGN KEY(product_id) REFERENCES portfolio_product(id),
  CHECK(JSON_VALID(packet)),
  CHECK((stage='RESEARCH' AND parent_digest IS NULL AND strategy_id IS NULL) OR (stage='SIGNAL' AND parent_digest IS NOT NULL)),
  CHECK(backtest_id IS NULL OR strategy_id IS NOT NULL),
  CHECK(product_id IS NULL OR backtest_id IS NOT NULL)
) ENGINE=InnoDB;
INSERT INTO ua_release(release_id) VALUES('UA-HANDOFF-v1') ON DUPLICATE KEY UPDATE release_id=release_id;
