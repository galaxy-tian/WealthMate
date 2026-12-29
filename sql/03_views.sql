USE advisor_unified_v3;
-- Compatibility projections. Source data is physically stored only under ua_*.
CREATE VIEW fund AS SELECT f.id,f.fund_code,f.fund_name,f.fund_type,f.risk_level,f.company_id,f.inception_date,f.currency_type,(SELECT n.nav FROM ua_nav n WHERE n.fund_id=f.id ORDER BY nav_date DESC LIMIT 1) latest_nav,f.status,f.created_at,f.updated_at FROM ua_fund f;
CREATE VIEW fund_info AS SELECT id fund_id,fund_code,fund_name,full_name,fund_type,ELT(risk_level,'LOW','MEDIUM_LOW','MEDIUM','MEDIUM_HIGH','HIGH') risk_level,company_id,aum_100m fund_scale,inception_date establish_date,benchmark,custodian,status,source,updated_at updated_time FROM ua_fund;
CREATE VIEW fund_nav AS SELECT n.*,n.id nav_id,n.nav unit_nav,n.accumulated_nav acc_nav,n.daily_growth_rate daily_return,n.created_at created_time FROM ua_nav n;
CREATE VIEW fund_company AS SELECT c.*,c.id company_id,c.company_short_name short_name,c.description profile,c.updated_at updated_time,'EASTMONEY' source,
 (SELECT SUM(aum_100m) FROM ua_fund WHERE company_id=c.id) manage_scale,(SELECT SUM(aum_100m) FROM ua_fund WHERE company_id=c.id) asset_scale,(SELECT COUNT(*) FROM ua_fund WHERE company_id=c.id) fund_count,
 (SELECT COUNT(DISTINCT l.manager_id) FROM ua_manager_link l JOIN ua_fund f ON f.id=l.fund_id WHERE f.company_id=c.id) manager_count FROM ua_company c;
CREATE VIEW fund_manager AS SELECT m.*,m.id manager_id,m.updated_at updated_time,m.qualification_date start_work_date,NULL experience_years,
 (SELECT MIN(f.company_id) FROM ua_manager_link l JOIN ua_fund f ON f.id=l.fund_id WHERE l.manager_id=m.id) company_id,
 (SELECT COUNT(*) FROM ua_manager_link WHERE manager_id=m.id AND current_flag=1) current_fund_count,
 (SELECT SUM(f.aum_100m) FROM ua_manager_link l JOIN ua_fund f ON f.id=l.fund_id WHERE l.manager_id=m.id) manage_scale FROM ua_manager m;
CREATE VIEW fund_manager_rel AS SELECT * FROM ua_manager_link;
CREATE VIEW fund_manager_relation AS SELECT id relation_id,fund_id,manager_id,start_date,end_date,current_flag is_current FROM ua_manager_link;
CREATE VIEW ak_fund_profile AS SELECT f.fund_code,f.fund_name,f.fund_type,c.company_name, (SELECT GROUP_CONCAT(m.manager_name ORDER BY m.id SEPARATOR '、') FROM ua_manager m JOIN ua_manager_link l ON m.id=l.manager_id WHERE l.fund_id=f.id AND l.current_flag=1) manager_name,NULL issue_date,f.inception_date setup_date,CAST(f.aum_100m AS CHAR) fund_size,NULL fee_rate,s.profile_url source_url,f.source source_system,f.created_at,f.updated_at FROM ua_fund f JOIN ua_company c ON c.id=f.company_id JOIN ua_source s ON s.code=f.fund_code;
CREATE VIEW ak_fund_nav AS SELECT f.fund_code,f.fund_name,n.nav_date trade_date,n.nav nav_value,n.accumulated_nav accum_nav_value,n.daily_growth_rate,f.source source_system,n.created_at,n.updated_at FROM ua_nav n JOIN ua_fund f ON f.id=n.fund_id;
CREATE VIEW fund_tag AS SELECT t.*,id tag_id,tag_type tag_category,created_at created_time,updated_at updated_time FROM ua_tag t;
CREATE VIEW fund_tag_rel AS SELECT * FROM ua_tag_link;
CREATE VIEW fund_tag_relation AS SELECT id relation_id,fund_id,tag_id,confidence,source,tag_date FROM ua_tag_link;
CREATE VIEW company_tag_relation AS SELECT DISTINCT f.company_id,t.tag_id FROM ua_tag_link t JOIN ua_fund f ON f.id=t.fund_id;
CREATE VIEW manager_tag_relation AS SELECT DISTINCT m.manager_id,t.tag_id FROM ua_tag_link t JOIN ua_manager_link m ON m.fund_id=t.fund_id;
CREATE VIEW research_announcement AS SELECT id announcement_id,title,publish_date announcement_date,announcement_type category,source_url,content summary,fund_id FROM fund_announcement;
CREATE VIEW sys_user AS SELECT id,username,password_hash,display_name,phone,email,status,created_at,updated_at,customer_id FROM ua_user;
CREATE VIEW ua_primary_role AS SELECT user_id,MIN(role_id) role_id FROM sys_user_role GROUP BY user_id;
CREATE VIEW fund_user AS SELECT u.id user_id,u.username,u.password_hash,IF(EXISTS(SELECT 1 FROM sys_user_role a JOIN sys_role r ON a.role_id=r.id WHERE a.user_id=u.id AND r.role_code='ADMIN'),'ADMIN','USER') role_code,u.risk_preference,u.avatar,u.gender,u.location_name,u.invest_years,u.birthday,u.signature,u.status,u.created_at created_time,u.updated_at updated_time FROM ua_user u;
CREATE VIEW app_factor_role AS SELECT id,role_code code,role_name name,CASE role_code WHEN 'ADMIN' THEN 'SYSTEM_ADMIN' WHEN 'OPERATOR' THEN 'TRADER' WHEN 'RESEARCHER' THEN 'RESEARCHER' ELSE 'CUSTOMER' END user_type,'BUSINESS' scope, IF(role_code IN ('ADMIN','RESEARCHER'),'FACTOR_READ,FACTOR_MANAGE,FACTOR_TREE_MANAGE,DERIVED_FACTOR_MANAGE,STYLE_FACTOR_MANAGE','FACTOR_READ') permissions,TRUE built_in FROM sys_role;
CREATE VIEW account AS SELECT u.id,u.username,u.password_hash,COALESCE(u.display_name,u.username) display_name,r.user_type,r.id role_id,'local' tenant_id,u.status enabled FROM ua_user u LEFT JOIN ua_primary_role a ON a.user_id=u.id JOIN app_factor_role r ON r.id=COALESCE(a.role_id,4);
CREATE VIEW research_basket AS SELECT id,name basket_name,description,owner_id created_by,created_at,updated_at FROM ua_portfolio;
CREATE VIEW research_basket_fund AS SELECT id,portfolio_id basket_id,fund_id,sort_no,created_at,weight FROM ua_portfolio_item;
CREATE VIEW fund_portfolio AS SELECT id portfolio_id,owner_id user_id,name portfolio_name,portfolio_type,source_dimension,source_condition,description,portfolio_style,risk_level,avg_risk_score,avg_total_score,tracking_enabled,created_at created_time,updated_at updated_time FROM ua_portfolio;
CREATE VIEW portfolio_fund_relation AS SELECT id relation_id,portfolio_id,fund_id,weight,add_source,snapshot_score,snapshot_max_drawdown,snapshot_return_1y,remark,created_at created_time FROM ua_portfolio_item;
CREATE VIEW factor AS SELECT * FROM ua_factor;
CREATE VIEW factor_value AS SELECT * FROM ua_factor_value;
CREATE VIEW base_factor AS SELECT id,factor_code code,factor_name name,factor_category category_id,data_type,value_unit unit,calculation_frequency update_frequency,data_source,formula fetch_logic,status='ACTIVE' enabled,derivable,description,created_at,updated_at FROM ua_factor WHERE factor_type='BASE';
CREATE VIEW derivative_factor AS SELECT id,factor_code code,factor_name name,creator_name created_by,created_at,description,formula,status='ACTIVE' enabled FROM ua_factor WHERE factor_type='DERIVED';
CREATE VIEW app_style AS SELECT id,factor_name name,creator_name created_by,created_at,description,status='ACTIVE' enabled FROM ua_factor WHERE factor_type='STYLE';
CREATE VIEW derived_factor AS SELECT id,factor_code,factor_name,description factor_desc,factor_category,normalization_method,missing_value_method,outlier_method,calculation_frequency,status,version,creator_id,creator_name,created_at create_time,updated_at update_time FROM ua_factor WHERE factor_type='DERIVED';
CREATE VIEW style_factor AS SELECT id,factor_code style_code,factor_name style_name,description style_desc,display_order,factor_id,weight,threshold_value,status,created_at,updated_at FROM ua_factor WHERE factor_type='STYLE';
CREATE VIEW derivative_factor_item AS SELECT id,parent_id derivative_factor_id,child_id base_factor_id,weight FROM ua_component WHERE parent_id IN (SELECT id FROM ua_factor WHERE factor_type='DERIVED');
CREATE VIEW app_style_item AS SELECT id,parent_id style_factor_id,child_id derivative_factor_id,weight FROM ua_component WHERE parent_id IN (SELECT id FROM ua_factor WHERE factor_type='STYLE');
CREATE VIEW derived_factor_item AS SELECT id,parent_id derived_factor_id,child_id factor_id,child_id base_factor_id,direction factor_direction,target_value,weight,sort_no,created_at,updated_at FROM ua_component WHERE parent_id IN (SELECT id FROM ua_factor WHERE factor_type='DERIVED');
CREATE VIEW style_factor_item AS SELECT id,parent_id style_factor_id,NULL base_factor_id,child_id derived_factor_id,'DERIVED' source_type,direction,weight,created_at create_time FROM ua_component WHERE parent_id IN (SELECT id FROM ua_factor WHERE factor_type='STYLE');
CREATE VIEW ua_series AS SELECT v.id,f.fund_code,v.factor_id,d.factor_type,v.value_date data_date,v.factor_value value,v.created_at FROM ua_factor_value v JOIN ua_fund f ON v.target_id=f.id JOIN ua_factor d ON d.id=v.factor_id;
CREATE VIEW base_factor_value AS SELECT id,fund_code,factor_id base_factor_id,data_date,value,created_at updated_at FROM ua_series WHERE factor_type='BASE';
CREATE VIEW derivative_factor_value AS SELECT id,fund_code,factor_id derivative_factor_id,data_date,value,created_at calculated_at FROM ua_series WHERE factor_type='DERIVED';
CREATE VIEW style_factor_value AS SELECT id,fund_code,factor_id style_factor_id,data_date,value,created_at calculated_at FROM ua_series WHERE factor_type='STYLE';
CREATE VIEW derived_factor_result AS SELECT v.id,v.factor_id derived_factor_id,v.target_id fund_id,v.value_date calculation_date,v.factor_value raw_score,v.factor_value normalized_score,100*PERCENT_RANK() OVER w percentile_rank,RANK() OVER w ranking,COUNT(*) OVER(PARTITION BY v.factor_id,v.value_date) sample_count,v.created_at create_time FROM ua_factor_value v JOIN ua_factor d ON d.id=v.factor_id WHERE d.factor_type='DERIVED' WINDOW w AS (PARTITION BY v.factor_id,v.value_date ORDER BY v.factor_value DESC);
CREATE VIEW ua_daily AS SELECT target_id fund_id,value_date d,MAX(IF(factor_id=1,factor_value,NULL)) w1,MAX(IF(factor_id=2,factor_value,NULL)) m1,MAX(IF(factor_id=3,factor_value,NULL)) m3,MAX(IF(factor_id=4,factor_value,NULL)) m6,MAX(IF(factor_id=5,factor_value,NULL)) y1,MAX(IF(factor_id=6,factor_value,NULL)) vol,MAX(IF(factor_id=7,factor_value,NULL)) dd,MAX(IF(factor_id=8,factor_value,NULL)) sharpe,MAX(IF(factor_id=9,factor_value,NULL)) momentum,MAX(IF(factor_id=10,factor_value,NULL)) stability,MAX(IF(factor_id=11,factor_value,NULL)) score FROM ua_factor_value WHERE factor_id BETWEEN 1 AND 11 GROUP BY target_id,value_date;
CREATE VIEW fund_return AS SELECT fund_id*100000000+DATE_FORMAT(d,'%Y%m%d') id,fund_id,d return_date,w1 return_1w,m1 return_1m,m3 return_3m,m6 return_6m,y1 return_1y,NULL return_3y,NULL return_since_inception,d created_at,d updated_at FROM ua_daily;
CREATE VIEW fund_risk_metric AS SELECT fund_id*100000000+DATE_FORMAT(d,'%Y%m%d') id,fund_id,d metric_date,vol volatility,dd max_drawdown,sharpe sharpe_ratio,vol standard_deviation,NULL downside_deviation,NULL beta,d created_at,d updated_at FROM ua_daily;
CREATE VIEW fund_style_profile AS SELECT fund_id*100000000+DATE_FORMAT(d,'%Y%m%d') id,fund_id,d profile_date,momentum growth_score,NULL value_score,score balanced_score,stability defensive_score,NULL aggressive_score,IF(momentum>stability,'动量','稳健') primary_style,'均衡' secondary_style,d create_time FROM ua_daily;
CREATE VIEW fund_performance_metric AS
SELECT v.id metric_id,v.target_id fund_id,v.value_date stat_date,ELT(v.factor_id,'1W','1M','3M','6M','1Y') period_code,
 v.factor_value return_rate,IF(v.factor_id=5,v.factor_value,NULL) annual_return,
 a.factor_value volatility,b.factor_value max_drawdown,c.factor_value sharpe_ratio,NULL rank_in_category,NULL rank_total
FROM ua_factor_value v
LEFT JOIN ua_factor_value a ON v.factor_id=5 AND a.factor_id=6 AND a.target_type='FUND' AND a.target_id=v.target_id AND a.value_date=v.value_date
LEFT JOIN ua_factor_value b ON v.factor_id=5 AND b.factor_id=7 AND b.target_type='FUND' AND b.target_id=v.target_id AND b.value_date=v.value_date
LEFT JOIN ua_factor_value c ON v.factor_id=5 AND c.factor_id=8 AND c.target_type='FUND' AND c.target_id=v.target_id AND c.value_date=v.value_date
WHERE v.factor_id BETWEEN 1 AND 5;
CREATE VIEW fund_score AS
SELECT v.id score_id,v.target_id fund_id,v.value_date score_date,m.factor_value yield_score,s.factor_value risk_score,s.factor_value stability_score,
 NULL manager_score,NULL scale_score,v.factor_value total_score,CASE WHEN v.factor_value>=70 THEN 'A' WHEN v.factor_value>=45 THEN 'B' ELSE 'C' END recommend_level,
 '基于公开净值的动量与波动得分' explain_text
FROM ua_factor_value v
JOIN ua_factor_value m ON m.factor_id=9 AND m.target_type='FUND' AND m.target_id=v.target_id AND m.value_date=v.value_date
JOIN ua_factor_value s ON s.factor_id=10 AND s.target_type='FUND' AND s.target_id=v.target_id AND s.value_date=v.value_date WHERE v.factor_id=11;
CREATE VIEW unified_health AS SELECT (SELECT COUNT(*) FROM ua_fund) funds,(SELECT COUNT(*) FROM ua_nav) nav_rows,(SELECT COUNT(*) FROM ua_factor) factors,(SELECT COUNT(*) FROM ua_factor_value) factor_rows,(SELECT COUNT(*) FROM ua_user) users_count,(SELECT COUNT(*) FROM trade_order) orders,(SELECT MAX(nav_date) FROM ua_nav) last_nav;
