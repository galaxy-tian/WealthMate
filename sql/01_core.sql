-- Single source of truth. Install in a new dedicated database. Existing installations are never overwritten.
CREATE DATABASE advisor_unified_v3 CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE advisor_unified_v3;
CREATE TABLE ua_release(release_id VARCHAR(64) PRIMARY KEY,installed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE ua_source (
 code CHAR(6) PRIMARY KEY, profile_url VARCHAR(255) NOT NULL, profile_sha256 CHAR(64) NOT NULL,
 nav_url VARCHAR(255) NOT NULL, nav_sha256 CHAR(64) NOT NULL, fetched_at VARCHAR(35) NOT NULL,
 CHECK (code REGEXP '^[0-9]{6}$'));
CREATE TABLE ua_company (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, company_code VARCHAR(32) NOT NULL UNIQUE, company_name VARCHAR(160) NOT NULL,
 company_short_name VARCHAR(128), establish_date DATE, description TEXT, status TINYINT NOT NULL DEFAULT 1,
 created_at DATETIME DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP);
CREATE TABLE ua_manager (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, manager_code VARCHAR(32) NOT NULL UNIQUE, manager_name VARCHAR(96) NOT NULL,
 education VARCHAR(100), profile TEXT, qualification_date DATE, introduction TEXT,status TINYINT NOT NULL DEFAULT 1,
 created_at DATETIME DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP);
CREATE TABLE ua_fund (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, fund_code CHAR(6) NOT NULL UNIQUE, fund_name VARCHAR(160) NOT NULL,full_name VARCHAR(350),
 fund_type VARCHAR(60) NOT NULL, risk_level TINYINT NOT NULL, company_id BIGINT NOT NULL, inception_date DATE,
 currency_type CHAR(3) NOT NULL DEFAULT 'CNY', custodian VARCHAR(120),benchmark TEXT,aum_100m DECIMAL(20,4),aum_date DATE,
 status TINYINT NOT NULL DEFAULT 1,source VARCHAR(40) NOT NULL DEFAULT 'EASTMONEY',
 created_at DATETIME DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 CHECK (fund_code REGEXP '^[0-9]{6}$'),CHECK(risk_level BETWEEN 1 AND 5), FOREIGN KEY(company_id) REFERENCES ua_company(id),FOREIGN KEY(fund_code) REFERENCES ua_source(code));
CREATE TABLE ua_manager_link (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, fund_id BIGINT NOT NULL, manager_id BIGINT NOT NULL,start_date DATE,end_date DATE,current_flag TINYINT DEFAULT 1,
 created_at DATETIME DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 UNIQUE(fund_id,manager_id),FOREIGN KEY(fund_id) REFERENCES ua_fund(id),FOREIGN KEY(manager_id) REFERENCES ua_manager(id));
CREATE TABLE ua_nav (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, fund_id BIGINT NOT NULL, nav_date DATE NOT NULL,nav DECIMAL(20,8) NOT NULL,
 accumulated_nav DECIMAL(20,8),daily_growth_rate DECIMAL(14,6),distribution VARCHAR(255),
 created_at DATETIME DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 UNIQUE(fund_id,nav_date), CHECK(nav>0),CHECK(accumulated_nav>0),CHECK(daily_growth_rate>-100), FOREIGN KEY(fund_id) REFERENCES ua_fund(id));
CREATE TABLE ua_tag(id BIGINT PRIMARY KEY AUTO_INCREMENT,tag_code VARCHAR(80) UNIQUE NOT NULL,tag_name VARCHAR(128) NOT NULL,tag_type VARCHAR(64),enabled TINYINT DEFAULT 1,description TEXT,rule_expression TEXT,created_at DATETIME DEFAULT CURRENT_TIMESTAMP,updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP);
CREATE TABLE ua_tag_link(id BIGINT PRIMARY KEY AUTO_INCREMENT,fund_id BIGINT NOT NULL,tag_id BIGINT NOT NULL,confidence DECIMAL(8,4),source VARCHAR(32) DEFAULT 'NAV-v1',tag_date DATE,created_at DATETIME DEFAULT CURRENT_TIMESTAMP,updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,UNIQUE(fund_id,tag_id), FOREIGN KEY(fund_id) REFERENCES ua_fund(id),FOREIGN KEY(tag_id) REFERENCES ua_tag(id));
CREATE TABLE ua_user (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, username VARCHAR(64) UNIQUE NOT NULL,password_hash VARCHAR(128) NOT NULL,display_name VARCHAR(100),
 phone VARCHAR(32),email VARCHAR(128), status TINYINT NOT NULL DEFAULT 1,customer_id BIGINT UNIQUE, risk_preference VARCHAR(40),avatar MEDIUMTEXT,gender VARCHAR(12),location_name VARCHAR(96),invest_years DECIMAL(5,2),birthday DATE,signature VARCHAR(255),
 created_at DATETIME DEFAULT CURRENT_TIMESTAMP,updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 CHECK (CHAR_LENGTH(password_hash)=60 AND LEFT(password_hash,2)='$2'));
CREATE TABLE factor_category(id VARCHAR(64) PRIMARY KEY,parent_id VARCHAR(64),name VARCHAR(96),cat_level INT DEFAULT 1,sort_no INT DEFAULT 0,description TEXT,enabled BOOLEAN NOT NULL DEFAULT 1,FOREIGN KEY(parent_id) REFERENCES factor_category(id));
CREATE TABLE ua_factor (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, factor_code VARCHAR(100) NOT NULL UNIQUE,factor_name VARCHAR(180) NOT NULL,factor_type VARCHAR(20) NOT NULL DEFAULT 'BASE',
 factor_category VARCHAR(64),target_type VARCHAR(20) NOT NULL DEFAULT 'FUND',source_type VARCHAR(50) DEFAULT 'CALCULATED',data_source VARCHAR(100) DEFAULT 'ua_nav',value_unit VARCHAR(32),calculation_frequency VARCHAR(32) DEFAULT 'DAILY',formula TEXT,description TEXT,applicable_scope VARCHAR(255),
 status VARCHAR(20) DEFAULT 'ACTIVE',version INT DEFAULT 1,creator_id BIGINT,creator_name VARCHAR(64),data_type VARCHAR(32) DEFAULT 'DECIMAL',derivable BOOLEAN DEFAULT TRUE,
 normalization_method VARCHAR(60),missing_value_method VARCHAR(60),outlier_method VARCHAR(60),display_order INT DEFAULT 0,factor_id BIGINT,weight DECIMAL(18,8),threshold_value DECIMAL(20,8),
 created_at DATETIME DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 UNIQUE(id,target_type),CHECK(factor_type IN ('BASE','DERIVED','STYLE')), CHECK(target_type='FUND'));
CREATE TABLE ua_factor_value (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,factor_id BIGINT NOT NULL,target_type VARCHAR(20) NOT NULL DEFAULT 'FUND',target_id BIGINT NOT NULL,value_date DATE NOT NULL,
 factor_value DECIMAL(25,8) NOT NULL,source_batch VARCHAR(96) NOT NULL DEFAULT 'LOCAL',created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(factor_id,target_type,target_id,value_date), INDEX by_date(factor_id,value_date,target_id),INDEX by_fund(target_id,value_date),
 FOREIGN KEY(factor_id,target_type) REFERENCES ua_factor(id,target_type),FOREIGN KEY(target_id,value_date) REFERENCES ua_nav(fund_id,nav_date));
CREATE TABLE ua_component (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,parent_id BIGINT NOT NULL, child_id BIGINT NOT NULL,weight DECIMAL(14,8) NOT NULL,
 direction VARCHAR(30) DEFAULT 'POSITIVE',target_value DECIMAL(24,8),sort_no INT DEFAULT 0,created_at DATETIME DEFAULT CURRENT_TIMESTAMP,updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 UNIQUE(parent_id,child_id),CHECK(parent_id<>child_id AND weight BETWEEN 0 AND 100),FOREIGN KEY(parent_id) REFERENCES ua_factor(id),FOREIGN KEY(child_id) REFERENCES ua_factor(id));
CREATE TABLE ua_portfolio (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, owner_id BIGINT NOT NULL,name VARCHAR(160) NOT NULL,portfolio_type VARCHAR(40) DEFAULT 'RESEARCH_POOL',source_dimension VARCHAR(60),source_condition TEXT,description TEXT,portfolio_style VARCHAR(80),risk_level VARCHAR(40),avg_risk_score DECIMAL(10,4),avg_total_score DECIMAL(10,4),tracking_enabled BOOLEAN DEFAULT TRUE,
 created_at DATETIME DEFAULT CURRENT_TIMESTAMP,updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, FOREIGN KEY(owner_id) REFERENCES ua_user(id));
CREATE TABLE ua_portfolio_item (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,portfolio_id BIGINT NOT NULL,fund_id BIGINT NOT NULL,weight DECIMAL(12,6),sort_no INT DEFAULT 0,add_source VARCHAR(64),snapshot_score DECIMAL(15,6),snapshot_max_drawdown DECIMAL(15,6),snapshot_return_1y DECIMAL(15,6),remark TEXT,created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(portfolio_id,fund_id),CHECK(weight BETWEEN 0 AND 100), FOREIGN KEY(portfolio_id) REFERENCES ua_portfolio(id) ON DELETE CASCADE,FOREIGN KEY(fund_id) REFERENCES ua_fund(id));
