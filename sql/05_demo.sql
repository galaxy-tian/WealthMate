USE advisor_unified_v3;
SET NAMES utf8mb4;
START TRANSACTION;
-- Fictional identities and simulated positions. Public NAVs are never overwritten by scenarios.
INSERT INTO sys_role(id,role_code,role_name) VALUES (1,'ADMIN','管理员'),(2,'RESEARCHER','研究员'),(3,'OPERATOR','交易运营'),(4,'CLIENT','个人客户');
INSERT INTO customer(id,customer_no,customer_name,email,risk_level,status) VALUES(1,'C26001837','林知夏','lin.zhixia@example.com','HIGH','ACTIVE');
INSERT INTO ua_user(id,username,password_hash,display_name,customer_id,email) VALUES
 (1,'admin','$2a$10$zXAdshG8Em9lf4Kfjme6mOyNN2muOlRcEHRgICMuL2pLu6t2woc4q','周景明',NULL,NULL),(2,'research','$2a$10$HmoBmaw2hPLupcMFTFDqve4XOk8fJViCNE4frApvR4B2sqA29qjqG','蒋若宁',NULL,NULL),
 (3,'trader','$2a$10$3Rctg8gDCCFEE7hx6SKUCe4lg.iJND6EaZqpbYtzKylWwh0qZBxnC','许承远',NULL,NULL),(4,'client','$2a$10$SWI49ChYQrwcZiNAd7i4g.c1dgEMLwEsG7KwhS6lS7ApkbcWlYfWS','林知夏',1,'lin.zhixia@example.com');
INSERT INTO sys_user_role(user_id,role_id) VALUES (1,1),(2,2),(3,3),(4,4);
INSERT INTO sys_menu(id,menu_name,menu_code,path,sort_no) VALUES (1,'基金研究','fund','/funds',1),(2,'因子管理','factor','/factors',2),(3,'运营工作台','operation','/operation/workbench',3),(4,'客户首页','client','/client/home',4);
INSERT INTO sys_role_menu(role_id,menu_id) VALUES (1,1),(1,2),(1,3),(2,1),(2,2),(3,3),(4,4);
INSERT INTO factor_tree(id,tree_code,tree_name,scene_code,status) VALUES(1,'PUBLIC_NAV','公募基金净值因子','FUND','ACTIVE');
INSERT INTO factor_tree_node(tree_id,node_name,node_type,factor_id,sort_no) SELECT 1,factor_name,'FACTOR',id,id FROM ua_factor;
INSERT INTO factor_data_source(source_name,source_type,config_summary,status,last_sync_time) VALUES ('天天基金公开净值','API','本地冻结快照，来源见 ua_source','ACTIVE',CURRENT_TIMESTAMP);
INSERT INTO fund_pool(fund_id,pool_status,in_reason,created_by) SELECT id,'IN_POOL','已核对来源及净值日期',2 FROM ua_fund;
-- A fictional completed questionnaire for the fictional customer. Not a production KYC instrument.
INSERT INTO customer_kyc_question(id,questionnaire_code,questionnaire_title,effective_from,question_code,question_text,sort_no) VALUES
 (1,'RISK_ASSESSMENT_UA_V1','个人投资者风险承受能力测评','2025-12-01','UA1','这部分资金预计可投资多长时间？',1),
 (2,'RISK_ASSESSMENT_UA_V1','个人投资者风险承受能力测评','2025-12-01','UA2','您对基金净值波动的了解程度？',2),
 (3,'RISK_ASSESSMENT_UA_V1','个人投资者风险承受能力测评','2025-12-01','UA3','您对这笔资金短期亏损的承受程度？',3),
 (4,'RISK_ASSESSMENT_UA_V1','个人投资者风险承受能力测评','2025-12-01','UA4','若资金暂时不能取回，日常开支受影响程度？',4),
 (5,'RISK_ASSESSMENT_UA_V1','个人投资者风险承受能力测评','2025-12-01','UA5','您的投资目标是？',5);
INSERT INTO customer_kyc_option(question_id,option_code,option_text,score,sort_no) VALUES
 (1,'A','一年以内',0,1),(1,'B','一至三年',10,2),(1,'C','三年以上',20,3),
 (2,'A','尚不了解',0,1),(2,'B','了解基础概念',10,2),(2,'C','有较多研究经验',20,3),
 (3,'A','不希望发生亏损',0,1),(3,'B','可承受一定亏损',10,2),(3,'C','可承受较大亏损',20,3),
 (4,'A','影响较大',0,1),(4,'B','部分影响',10,2),(4,'C','基本不受影响',20,3),
 (5,'A','保留流动性',0,1),(5,'B','兼顾波动与增长',15,2),(5,'C','追求长期增长',20,3);
INSERT INTO customer_kyc_answer(customer_id,question_id,option_id,answer_text,batch_no)
SELECT 1,question_id,id,option_text,'RA202601050071' FROM customer_kyc_option
WHERE question_id BETWEEN 1 AND 5 AND option_code=IF(question_id IN (3,5),'B','C');
INSERT INTO customer_risk_assessment(customer_id,batch_no,total_score,risk_level,assess_time,expire_time,status) VALUES(1,'RA202601050071',85,'HIGH','2026-01-05 09:26:07','2027-01-05 09:26:07','VALID');
-- Shared, non-personalized research examples. Scores are frozen at the same release as the NAV inputs.
INSERT INTO ai_recommend_record(recommend_id,user_id,recommend_scene,status) VALUES(1,NULL,'PUBLIC_SAMPLE','SUCCESS');
INSERT INTO ai_recommend_item(recommend_id,fund_id,display_order,total_score_snapshot,recommend_level,reason,risk_warning,suitable_user,tags)
SELECT 1,s.fund_id,ROW_NUMBER() OVER(ORDER BY s.total_score DESC,s.fund_id),s.total_score,s.recommend_level,
 '按统一均衡评分降序展示，综合近期动量与历史波动。','过往业绩不代表未来表现。','研究样本',
 (SELECT GROUP_CONCAT(t.tag_name ORDER BY t.id) FROM ua_tag_link l JOIN ua_tag t ON t.id=l.tag_id WHERE l.fund_id=s.fund_id)
FROM fund_score s JOIN (SELECT target_id,MAX(value_date) d FROM ua_factor_value WHERE factor_id=11 GROUP BY target_id) recent ON s.fund_id=recent.target_id AND s.score_date=recent.d
ORDER BY s.total_score DESC,s.fund_id LIMIT 6;
UPDATE customer SET gender='FEMALE', age=32, region='浙江省杭州市', mobile='13900002658',created_at='2026-01-05 09:14:08',updated_at='2026-11-06 10:18:52' WHERE id=1;
UPDATE ua_user SET gender='FEMALE',phone='13900002658',birthday='1994-05-16',invest_years=6,location_name='杭州',signature='长期配置，按季复盘。',risk_preference='HIGH',created_at='2026-01-05 09:14:08',updated_at='2026-11-06 10:18:52' WHERE id=4;
UPDATE customer_kyc_answer SET answered_at='2026-01-05 09:26:07',updated_at='2026-01-05 09:26:07',created_at='2026-01-05 09:26:07' WHERE customer_id=1;
COMMIT;

