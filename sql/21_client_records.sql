USE advisor_unified_v3;
CREATE TABLE IF NOT EXISTS wm_kyc_draft (
 customer_id BIGINT PRIMARY KEY, answers JSON NOT NULL, updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 FOREIGN KEY(customer_id) REFERENCES customer(id)
);
CREATE TABLE IF NOT EXISTS wm_course_settings (
 id TINYINT PRIMARY KEY, opening_cash DECIMAL(20,2) NOT NULL CHECK(opening_cash>=0)
);
INSERT IGNORE INTO wm_course_settings VALUES (1,10000);
SET @wm_ddl=IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='investment_agreement' AND column_name='signed_version'),
 'DO 0','ALTER TABLE investment_agreement ADD COLUMN signed_version VARCHAR(32), ADD COLUMN signed_content TEXT, ADD COLUMN signed_title VARCHAR(128)');
PREPARE s FROM @wm_ddl;
EXECUTE s;
DEALLOCATE PREPARE s;