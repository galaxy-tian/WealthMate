USE advisor_unified_v3;
CREATE TABLE IF NOT EXISTS wm_screen_rule(
 version INT PRIMARY KEY, config JSON NOT NULL, author BIGINT, created DATETIME DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(author) REFERENCES ua_user(id));
INSERT IGNORE INTO wm_screen_rule(version,config) VALUES(1,'{"name":"均衡配置","weights":[25,25,20,20,10],"formal":68,"observe":48,"risk":5,"days":90,"limits":[[1,12,16],[1,50,55],[1,40,45],[1,40,45],[0,30,35]]}');
CREATE TABLE IF NOT EXISTS wm_screen_entry(
 fund BIGINT NOT NULL, rev INT NOT NULL, snapshot JSON NOT NULL, created DATETIME DEFAULT CURRENT_TIMESTAMP,
 PRIMARY KEY(fund,rev), FOREIGN KEY(fund) REFERENCES wm_team_fund(fund));
CREATE TABLE IF NOT EXISTS wm_screen_monitor(
 fund BIGINT PRIMARY KEY, assessment JSON NOT NULL, updated DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 FOREIGN KEY(fund) REFERENCES wm_team_fund(fund));
