USE advisor_unified_v3;
-- One V4 installation corresponds to one institution. Retire entries without deleting research evidence.
CREATE TABLE IF NOT EXISTS wm_team_fund(
 fund BIGINT PRIMARY KEY, rev INT NOT NULL, state VARCHAR(12) NOT NULL, thesis VARCHAR(800) NOT NULL,
 risk VARCHAR(600) NOT NULL, cycle INT NOT NULL, due DATE NOT NULL, last_review DATE,
 dd DECIMAL(9,3), vol DECIMAL(9,3), floor_ret DECIMAL(9,3), editor BIGINT NOT NULL,
 added DATETIME DEFAULT CURRENT_TIMESTAMP, changed DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 FOREIGN KEY(fund) REFERENCES ua_fund(id), FOREIGN KEY(editor) REFERENCES ua_user(id));
CREATE TABLE IF NOT EXISTS wm_team_log(
 id BIGINT PRIMARY KEY AUTO_INCREMENT,fund BIGINT NOT NULL,actor BIGINT NOT NULL, verb VARCHAR(40) NOT NULL,
 payload JSON NOT NULL, created DATETIME DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(fund) REFERENCES wm_team_fund(fund), FOREIGN KEY(actor) REFERENCES ua_user(id));
CREATE TABLE IF NOT EXISTS wm_team_event(
 id BIGINT PRIMARY KEY AUTO_INCREMENT,fund BIGINT NOT NULL,kind VARCHAR(40) NOT NULL,
 event_day DATE NOT NULL, detail VARCHAR(1000) NOT NULL, reporter BIGINT, evidence JSON NOT NULL,
 fingerprint CHAR(64) NOT NULL UNIQUE, created DATETIME DEFAULT CURRENT_TIMESTAMP,
 reviewer BIGINT, closed DATETIME, result JSON,
 FOREIGN KEY(fund) REFERENCES wm_team_fund(fund), FOREIGN KEY(reporter) REFERENCES ua_user(id),
 FOREIGN KEY(reviewer) REFERENCES ua_user(id),INDEX (fund,closed));
CREATE TABLE IF NOT EXISTS wm_team_plan(
 pid BIGINT NOT NULL, rev BIGINT NOT NULL, reasons JSON NOT NULL, event_id BIGINT, source_key VARCHAR(120),
 PRIMARY KEY(pid,rev),FOREIGN KEY(event_id) REFERENCES wm_team_event(id));
