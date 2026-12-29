USE advisor_unified_v3;
CREATE TABLE IF NOT EXISTS wm_portfolio_archive (
 pid BIGINT PRIMARY KEY, archived_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS wm_portfolio_journal (
 pid BIGINT NOT NULL, rev BIGINT NOT NULL, snapshot JSON NOT NULL,
 PRIMARY KEY(pid,rev)
);
