USE advisor_unified_v3;

-- Serialize updates to the preference and simulated card collections as a single profile.
CREATE TABLE IF NOT EXISTS wm_activity_revision (
    customer_id BIGINT PRIMARY KEY,
    revision BIGINT NOT NULL DEFAULT 0,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY(customer_id) REFERENCES customer(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
