USE advisor_unified_v3;
SET NAMES utf8mb4;
CREATE TABLE IF NOT EXISTS ua_factor_run (
 batch_no VARCHAR(80) PRIMARY KEY,
 actor_id BIGINT NOT NULL,
 nav_batch VARCHAR(48) NULL,
 latest_day DATE NULL,
 state VARCHAR(16) NOT NULL,
 detail VARCHAR(300) NULL,
 started_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 finished_at DATETIME(6) NULL,
 KEY ix_factor_run_time(started_at),
 FOREIGN KEY(actor_id) REFERENCES ua_user(id),
 FOREIGN KEY(nav_batch) REFERENCES ua_research_batch(batch_no)
);
