-- Trade only. No inferred links for historical approvals.
USE advisor_unified_v3;
CREATE TABLE IF NOT EXISTS trade_review_version (
 task_id BIGINT NOT NULL,
 revision INT NOT NULL,
 account_rebalance_id BIGINT NULL,
 applicant_id BIGINT NOT NULL,
 submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 snapshot JSON NOT NULL,
 PRIMARY KEY (task_id, revision),
 UNIQUE KEY uk_review_account_plan (account_rebalance_id),
 FOREIGN KEY (task_id) REFERENCES rebalance_task(id),
 FOREIGN KEY (account_rebalance_id) REFERENCES account_rebalance(id)
) ENGINE=InnoDB;
