USE advisor_unified_v3;

-- Historical reports remain readable without inventing a creator for imported records.
CREATE TABLE IF NOT EXISTS wm_report_event (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    report_id BIGINT NOT NULL,
    user_id BIGINT,
    event_type VARCHAR(16) NOT NULL,
    event_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX report_event_idx(report_id,event_type,id),
    FOREIGN KEY(report_id) REFERENCES client_investment_report(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
