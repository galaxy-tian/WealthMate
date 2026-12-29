USE advisor_unified_v3;
SET NAMES utf8mb4;
CREATE TABLE IF NOT EXISTS ua_factor_pin (
 owner_id BIGINT NOT NULL, factor_id BIGINT NOT NULL, pinned_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY(owner_id,factor_id), FOREIGN KEY(owner_id) REFERENCES ua_user(id),
 FOREIGN KEY(factor_id) REFERENCES ua_factor(id) ON DELETE CASCADE
);
CREATE TABLE IF NOT EXISTS ua_model_pool (
 owner_id BIGINT PRIMARY KEY, items JSON NOT NULL, updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 FOREIGN KEY(owner_id) REFERENCES ua_user(id)
);
CREATE TABLE IF NOT EXISTS ua_model_run (
 id CHAR(36) PRIMARY KEY, owner_id BIGINT NOT NULL, items JSON NOT NULL, result_json JSON NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), KEY ix_model_owner(owner_id,created_at),
 FOREIGN KEY(owner_id) REFERENCES ua_user(id)
);
CREATE TABLE IF NOT EXISTS ua_factor_job (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, batch_no VARCHAR(80) NOT NULL, factor_id BIGINT, factor_code VARCHAR(100),
 actor_id BIGINT NOT NULL, action_type VARCHAR(24) NOT NULL, factor_version INT, value_count INT NOT NULL,
 latest_date DATE, created_at DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6), INDEX ix_factor_job(factor_id,created_at)
);
-- Only ACTIVE definitions contribute to the current published results. Historical rows remain in ua_factor.
CREATE OR REPLACE VIEW base_factor AS SELECT id,factor_code code,factor_name name,factor_category category_id,data_type,value_unit unit,calculation_frequency update_frequency,data_source,formula fetch_logic,status='ACTIVE' enabled,derivable,description,created_at,updated_at FROM ua_factor WHERE factor_type='BASE' AND status<>'ARCHIVED';
CREATE OR REPLACE VIEW derivative_factor AS SELECT id,factor_code code,factor_name name,creator_name created_by,created_at,description,formula,status='ACTIVE' enabled FROM ua_factor WHERE factor_type='DERIVED' AND status<>'ARCHIVED';
CREATE OR REPLACE VIEW app_style AS SELECT id,factor_name name,creator_name created_by,created_at,description,status='ACTIVE' enabled FROM ua_factor WHERE factor_type='STYLE' AND status<>'ARCHIVED';
CREATE OR REPLACE VIEW derived_factor AS SELECT id,factor_code,factor_name,description factor_desc,factor_category,normalization_method,missing_value_method,outlier_method,calculation_frequency,status,version,creator_id,creator_name,created_at create_time,updated_at update_time FROM ua_factor WHERE factor_type='DERIVED' AND status<>'ARCHIVED';
CREATE OR REPLACE VIEW style_factor AS SELECT id,factor_code style_code,factor_name style_name,description style_desc,display_order,factor_id,weight,threshold_value,status,created_at,updated_at FROM ua_factor WHERE factor_type='STYLE' AND status<>'ARCHIVED';

-- Cross-sectional percentile, best rank = 100. Equal raw values receive equal scores.
CREATE OR REPLACE VIEW derived_factor_result AS
 SELECT v.id,v.factor_id derived_factor_id,v.target_id fund_id,v.value_date calculation_date,v.factor_value raw_score,
 CAST(100*(1-PERCENT_RANK() OVER w) AS DECIMAL(12,6)) normalized_score,
 CAST(100*(1-PERCENT_RANK() OVER w) AS DECIMAL(12,6)) percentile_rank,
 RANK() OVER w ranking,COUNT(*) OVER(PARTITION BY v.factor_id,v.value_date) sample_count,v.created_at create_time
 FROM ua_factor_value v JOIN ua_factor d ON d.id=v.factor_id WHERE d.factor_type='DERIVED' AND d.status='ACTIVE'
 WINDOW w AS (PARTITION BY v.factor_id,v.value_date ORDER BY v.factor_value DESC);
CREATE OR REPLACE VIEW fund_style_profile AS
 SELECT fund_id*100000000+DATE_FORMAT(d,'%Y%m%d') id,fund_id,d profile_date,momentum growth_score,
 NULL value_score,score balanced_score,stability defensive_score,NULL aggressive_score,
 CASE WHEN momentum>stability THEN '成长型' WHEN momentum<stability THEN '防御型' ELSE '均衡型' END primary_style,
 CASE WHEN momentum>stability THEN '防御型' WHEN momentum<stability THEN '成长型' ELSE NULL END secondary_style,d create_time
 FROM ua_daily WHERE momentum IS NOT NULL AND stability IS NOT NULL AND score IS NOT NULL;
