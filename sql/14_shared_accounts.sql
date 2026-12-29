-- Incremental upgrade. Never recreate the market or business records.
USE advisor_unified_v3;
SET @wm_pref=IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=database() AND table_name='ua_user' AND column_name='research_preferences'),'DO 0','ALTER TABLE ua_user ADD COLUMN research_preferences JSON NULL');
PREPARE wm_migration FROM @wm_pref;
EXECUTE wm_migration;
DEALLOCATE PREPARE wm_migration;

CREATE OR REPLACE VIEW ua_primary_role AS
 SELECT ur.user_id, MIN(ur.role_id) role_id
 FROM sys_user_role ur JOIN sys_role r ON r.id=ur.role_id AND r.status=1 GROUP BY ur.user_id;

-- Research simulations share portfolio constituents with the data centre.
-- A stable external key and revision protect two windows editing the same draft.
CREATE TABLE IF NOT EXISTS ua_simulation (
 portfolio_id BIGINT NOT NULL PRIMARY KEY,
 owner_id BIGINT NOT NULL,
 client_key VARCHAR(64) NOT NULL,
 revision BIGINT NOT NULL DEFAULT 1,
 equal_weight BOOLEAN NOT NULL DEFAULT TRUE,
 UNIQUE (owner_id,client_key),
 FOREIGN KEY(portfolio_id) REFERENCES ua_portfolio(id) ON DELETE CASCADE,
 FOREIGN KEY(owner_id) REFERENCES ua_user(id)
) ENGINE=InnoDB;
START TRANSACTION;
INSERT INTO ua_portfolio(owner_id,name,portfolio_type,source_dimension)
 SELECT id,'富伴 · 均衡优选','SIMULATION','WEALTHMATE'
 FROM ua_user u WHERE username='research'
 AND NOT EXISTS(SELECT 1 FROM ua_simulation WHERE owner_id=u.id AND client_key='balanced');
INSERT IGNORE INTO ua_simulation(portfolio_id,owner_id,client_key)
 SELECT id,owner_id,'balanced' FROM ua_portfolio WHERE portfolio_type='SIMULATION' AND source_dimension='WEALTHMATE' AND name='富伴 · 均衡优选';
INSERT IGNORE INTO ua_portfolio_item(portfolio_id,fund_id,weight,sort_no,add_source)
 SELECT s.portfolio_id,f.id,20,FIELD(f.fund_code,'000001','000008','000015','000032','110020'),'WEALTHMATE'
 FROM ua_simulation s CROSS JOIN ua_fund f
 WHERE s.client_key='balanced' AND f.fund_code IN ('000001','000008','000015','000032','110020');
COMMIT;
