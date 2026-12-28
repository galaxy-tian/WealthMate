USE advisor_unified_v3;
CREATE TABLE IF NOT EXISTS wm_publication (
  portfolio_id BIGINT NOT NULL, revision BIGINT NOT NULL, publisher BIGINT NOT NULL,
  request_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  digest CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  published_at DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY(portfolio_id,revision), UNIQUE KEY published_once(publisher,request_id),
  UNIQUE KEY source_digest(digest), FOREIGN KEY(digest) REFERENCES ua_handoff(digest),
  FOREIGN KEY(publisher) REFERENCES ua_user(id)
);
CREATE TABLE IF NOT EXISTS wm_pool_source (
  portfolio_id BIGINT PRIMARY KEY, pool_id BIGINT NOT NULL, source_funds JSON NOT NULL,
  created_at DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6)
);