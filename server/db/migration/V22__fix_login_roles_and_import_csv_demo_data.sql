-- V22 fixes client login role seed consistency and replaces English DEMO fund names with validated CSV-derived Chinese sample data.
-- Source CSV files checked under data/: RESSET_FDINFO_1, RESSET_FDNVRET_1, RESSET_FDFDRISKINDCSI300_1, RESSET_FDINDINV_1, RESSET_FDSTKPORTDETAIL_1.

INSERT INTO sys_role (role_code, role_name, status, remark) VALUES ('CLIENT', 'Client Demo User', 1, 'DEMO client role') ON DUPLICATE KEY UPDATE role_name = VALUES(role_name), status = VALUES(status), remark = VALUES(remark);
DELETE sur FROM sys_user_role sur JOIN sys_user u ON u.id = sur.user_id JOIN sys_role r ON r.id = sur.role_id WHERE u.username = 'client_demo' AND r.role_code IN ('ADMIN', 'SUPER_ADMIN');
DELETE sur FROM sys_user_role sur JOIN sys_user u ON u.id = sur.user_id JOIN sys_role r ON r.id = sur.role_id WHERE u.username = 'admin' AND r.role_code IN ('CLIENT', 'USER_CLIENT');
INSERT INTO sys_user_role (user_id, role_id) SELECT u.id, r.id FROM sys_user u JOIN sys_role r ON r.role_code = 'CLIENT' WHERE u.username = 'client_demo' ON DUPLICATE KEY UPDATE user_id = VALUES(user_id);
INSERT INTO sys_user_role (user_id, role_id) SELECT u.id, r.id FROM sys_user u JOIN sys_role r ON r.role_code = 'ADMIN' WHERE u.username = 'admin' ON DUPLICATE KEY UPDATE user_id = VALUES(user_id);

INSERT INTO fund_company (company_code, company_name, company_short_name, status) VALUES
    ('DEMO_RESSET_COMPANY_41511', '华夏基金管理有限公司', '华夏基金管理有限公司', 1),
    ('DEMO_RESSET_COMPANY_41634', '易方达基金管理有限公司', '易方达基金管理有限公司', 1),
    ('DEMO_RESSET_COMPANY_41509', '博时基金管理有限公司', '博时基金管理有限公司', 1),
    ('DEMO_RESSET_COMPANY_42001', '招商基金管理有限公司', '招商基金管理有限公司', 1),
    ('DEMO_RESSET_COMPANY_2011', '国联安基金管理有限公司', '国联安基金管理有限公司', 1),
    ('DEMO_RESSET_COMPANY_41514', '富国基金管理有限公司', '富国基金管理有限公司', 1),
    ('DEMO_RESSET_COMPANY_41516', '嘉实基金管理有限公司', '嘉实基金管理有限公司', 1),
    ('DEMO_RESSET_COMPANY_41510', '南方基金管理股份有限公司', '南方基金管理股份有限公司', 1),
    ('DEMO_RESSET_COMPANY_2020', '天弘基金管理有限公司', '天弘基金管理有限公司', 1),
    ('DEMO_RESSET_COMPANY_41515', '鹏华基金管理有限公司', '鹏华基金管理有限公司', 1),
    ('DEMO_RESSET_COMPANY_42023', '华宝基金管理有限公司', '华宝基金管理有限公司', 1),
    ('DEMO_RESSET_COMPANY_41508', '华安基金管理有限公司', '华安基金管理有限公司', 1)
ON DUPLICATE KEY UPDATE company_name = VALUES(company_name), company_short_name = VALUES(company_short_name), status = VALUES(status), updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_manager (manager_code, manager_name, qualification_date, introduction, status) VALUES
    ('DEMO_RESSET_MANAGER_159100', '华龙', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159105', '成曦', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159108', '王萌', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159118', '严筱娴', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159119', '侯昊', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159120', '章椹元 黄欣 储乐延', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159121', '刘依姗', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159122', '葛俊阳', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159123', '李直', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159125', '侯昊 房俊一', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159126', '张其思 王鑫', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159253', '赵云阳', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159127', '张其思 叶震南', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159128', '沙川 洪明华', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159129', '张超梁', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159130', '林嵩 张羽翔', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159131', '张放 曹旭辰', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159260', '赵云阳', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159133', '祁世超', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1),
    ('DEMO_RESSET_MANAGER_159285', '王超', '2020-01-01 00:00:00', 'DEMO source: data/RESSET CSV.', 1)
ON DUPLICATE KEY UPDATE manager_name = VALUES(manager_name), introduction = VALUES(introduction), status = VALUES(status), updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund (fund_code, fund_name, fund_type, risk_level, company_id, inception_date, currency_type, latest_nav, status) VALUES
    ('DEMO_FUND_001', '华夏布拉德斯科巴西伊博维斯帕ETF(QDII)', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41511' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 1.185, 1),
    ('DEMO_FUND_002', '易方达恒生生物科技ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41634' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.9618, 1),
    ('DEMO_FUND_003', '博时国证工业软件主题ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41509' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.9368, 1),
    ('DEMO_FUND_004', '华夏标普港股通低波红利ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41511' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.9992, 1),
    ('DEMO_FUND_005', '招商中证800自由现金流ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_42001' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 1.0838, 1),
    ('DEMO_FUND_006', '国联安港股通科技ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_2011' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.7579, 1),
    ('DEMO_FUND_007', '易方达恒生港股通汽车主题ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41634' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.9594, 1),
    ('DEMO_FUND_008', '富国创业板新能源ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41514' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 1.0007, 1),
    ('DEMO_FUND_009', '嘉实中证光伏产业ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41516' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 1.0946, 1),
    ('DEMO_FUND_010', '招商国证港股通科技ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_42001' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.7718, 1),
    ('DEMO_FUND_011', '南方中证港股通50ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41510' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.9336, 1),
    ('DEMO_FUND_012', '博时中证银行ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41509' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.9546, 1),
    ('DEMO_FUND_013', '南方中证港股通高股息投资ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41510' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.9734, 1),
    ('DEMO_FUND_014', '天弘国证港股通科技ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_2020' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.7823, 1),
    ('DEMO_FUND_015', '嘉实中证细分化工产业主题ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41516' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 1.1442, 1),
    ('DEMO_FUND_016', '鹏华恒生生物科技ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41515' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.9645, 1),
    ('DEMO_FUND_017', '华宝中证港股通信息技术综合ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_42023' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.7903, 1),
    ('DEMO_FUND_018', '博时证券公司ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41509' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.822, 1),
    ('DEMO_FUND_019', '天弘中证细分化工产业主题ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_2020' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 1.1779, 1),
    ('DEMO_FUND_020', '华安国证港股通消费主题ETF', 'INDEX', 4, (SELECT id FROM fund_company WHERE company_code = 'DEMO_RESSET_COMPANY_41508' LIMIT 1), '2025-01-01 00:00:00', 'CNY', 0.879, 1)
ON DUPLICATE KEY UPDATE fund_name = VALUES(fund_name), fund_type = VALUES(fund_type), risk_level = VALUES(risk_level), company_id = VALUES(company_id), latest_nav = VALUES(latest_nav), status = VALUES(status), updated_at = CURRENT_TIMESTAMP;

DELETE FROM fund_manager_rel WHERE fund_id IN (SELECT id FROM fund WHERE fund_code LIKE 'DEMO_FUND_%');
INSERT INTO fund_manager_rel (fund_id, manager_id, start_date, end_date, current_flag)
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159100' WHERE f.fund_code = 'DEMO_FUND_001'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159105' WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159108' WHERE f.fund_code = 'DEMO_FUND_003'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159118' WHERE f.fund_code = 'DEMO_FUND_004'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159119' WHERE f.fund_code = 'DEMO_FUND_005'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159120' WHERE f.fund_code = 'DEMO_FUND_006'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159121' WHERE f.fund_code = 'DEMO_FUND_007'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159122' WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159123' WHERE f.fund_code = 'DEMO_FUND_009'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159125' WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159126' WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159253' WHERE f.fund_code = 'DEMO_FUND_012'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159127' WHERE f.fund_code = 'DEMO_FUND_013'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159128' WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159129' WHERE f.fund_code = 'DEMO_FUND_015'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159130' WHERE f.fund_code = 'DEMO_FUND_016'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159131' WHERE f.fund_code = 'DEMO_FUND_017'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159260' WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159133' WHERE f.fund_code = 'DEMO_FUND_019'
UNION ALL
SELECT f.id, m.id, '2025-01-01 00:00:00', NULL, 1 FROM fund f JOIN fund_manager m ON m.manager_code = 'DEMO_RESSET_MANAGER_159285' WHERE f.fund_code = 'DEMO_FUND_020'
;

INSERT INTO fund_nav (fund_id, nav_date, nav, accumulated_nav, daily_growth_rate)
SELECT f.id, '2026-03-25 00:00:00', 1.1666, 1.1666, 2.2078 FROM fund f WHERE f.fund_code = 'DEMO_FUND_001'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 1.154, 1.154, -1.0801 FROM fund f WHERE f.fund_code = 'DEMO_FUND_001'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 1.1439, 1.1439, -0.8752 FROM fund f WHERE f.fund_code = 'DEMO_FUND_001'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 1.1486, 1.1486, 0.4109 FROM fund f WHERE f.fund_code = 'DEMO_FUND_001'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 1.185, 1.185, 3.1691 FROM fund f WHERE f.fund_code = 'DEMO_FUND_001'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.8606, 0.8606, -1.5332 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.9051, 0.9051, 5.1708 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.9045, 0.9045, -0.0663 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.9033, 0.9033, -0.1327 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.9618, 0.9618, 6.4763 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.9257, 0.9257, -2.0423 FROM fund f WHERE f.fund_code = 'DEMO_FUND_003'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.9353, 0.9353, 1.0371 FROM fund f WHERE f.fund_code = 'DEMO_FUND_003'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.9294, 0.9294, -0.6308 FROM fund f WHERE f.fund_code = 'DEMO_FUND_003'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.9145, 0.9145, -1.6032 FROM fund f WHERE f.fund_code = 'DEMO_FUND_003'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.9368, 0.9368, 2.4385 FROM fund f WHERE f.fund_code = 'DEMO_FUND_003'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.9975, 0.9975, -0.9336 FROM fund f WHERE f.fund_code = 'DEMO_FUND_004'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.9996, 0.9996, 0.2105 FROM fund f WHERE f.fund_code = 'DEMO_FUND_004'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.9958, 0.9958, -0.3802 FROM fund f WHERE f.fund_code = 'DEMO_FUND_004'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.9901, 0.9901, -0.5724 FROM fund f WHERE f.fund_code = 'DEMO_FUND_004'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.9992, 0.9992, 0.9191 FROM fund f WHERE f.fund_code = 'DEMO_FUND_004'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 1.0813, 1.0813, -0.7526 FROM fund f WHERE f.fund_code = 'DEMO_FUND_005'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 1.0864, 1.0864, 0.4716 FROM fund f WHERE f.fund_code = 'DEMO_FUND_005'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 1.0875, 1.0875, 0.1013 FROM fund f WHERE f.fund_code = 'DEMO_FUND_005'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 1.0779, 1.0779, -0.8827 FROM fund f WHERE f.fund_code = 'DEMO_FUND_005'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 1.0838, 1.0838, 0.5473 FROM fund f WHERE f.fund_code = 'DEMO_FUND_005'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.7651, 0.7651, -3.2009 FROM fund f WHERE f.fund_code = 'DEMO_FUND_006'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.7646, 0.7646, -0.0654 FROM fund f WHERE f.fund_code = 'DEMO_FUND_006'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.7492, 0.7492, -2.0141 FROM fund f WHERE f.fund_code = 'DEMO_FUND_006'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.7388, 0.7388, -1.3881 FROM fund f WHERE f.fund_code = 'DEMO_FUND_006'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.7579, 0.7579, 2.5853 FROM fund f WHERE f.fund_code = 'DEMO_FUND_006'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.9383, 0.9383, -2.0461 FROM fund f WHERE f.fund_code = 'DEMO_FUND_007'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.9509, 0.9509, 1.3429 FROM fund f WHERE f.fund_code = 'DEMO_FUND_007'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.9352, 0.9352, -1.6511 FROM fund f WHERE f.fund_code = 'DEMO_FUND_007'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.9251, 0.9251, -1.08 FROM fund f WHERE f.fund_code = 'DEMO_FUND_007'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.9594, 0.9594, 3.7077 FROM fund f WHERE f.fund_code = 'DEMO_FUND_007'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 1.0505, 1.0505, -0.1236 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 1.0652, 1.0652, 1.3993 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 1.0411, 1.0411, -2.2625 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 1.0036, 1.0036, -3.602 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 1.0007, 1.0007, -0.289 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 1.1646, 1.1646, -2.5602 FROM fund f WHERE f.fund_code = 'DEMO_FUND_009'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 1.1637, 1.1637, -0.0773 FROM fund f WHERE f.fund_code = 'DEMO_FUND_009'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 1.1234, 1.1234, -3.4631 FROM fund f WHERE f.fund_code = 'DEMO_FUND_009'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 1.0871, 1.0871, -3.2313 FROM fund f WHERE f.fund_code = 'DEMO_FUND_009'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 1.0946, 1.0946, 0.6899 FROM fund f WHERE f.fund_code = 'DEMO_FUND_009'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.7666, 0.7666, -2.9743 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.774, 0.774, 0.9653 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.7608, 0.7608, -1.7054 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.7533, 0.7533, -0.9858 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.7718, 0.7718, 2.4559 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.9215, 0.9215, -1.3806 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.9236, 0.9236, 0.2279 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.9162, 0.9162, -0.8012 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.9181, 0.9181, 0.2074 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.9336, 0.9336, 1.6883 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.9478, 0.9478, 0.3706 FROM fund f WHERE f.fund_code = 'DEMO_FUND_012'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.9432, 0.9432, -0.4853 FROM fund f WHERE f.fund_code = 'DEMO_FUND_012'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.9476, 0.9476, 0.4665 FROM fund f WHERE f.fund_code = 'DEMO_FUND_012'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.9535, 0.9535, 0.6226 FROM fund f WHERE f.fund_code = 'DEMO_FUND_012'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.9546, 0.9546, 0.1154 FROM fund f WHERE f.fund_code = 'DEMO_FUND_012'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.9724, 0.9724, -0.3893 FROM fund f WHERE f.fund_code = 'DEMO_FUND_013'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.9782, 0.9782, 0.5965 FROM fund f WHERE f.fund_code = 'DEMO_FUND_013'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.9773, 0.9773, -0.092 FROM fund f WHERE f.fund_code = 'DEMO_FUND_013'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.9645, 0.9645, -1.3097 FROM fund f WHERE f.fund_code = 'DEMO_FUND_013'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.9734, 0.9734, 0.9228 FROM fund f WHERE f.fund_code = 'DEMO_FUND_013'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.777, 0.777, -3.0084 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.7846, 0.7846, 0.9781 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.7711, 0.7711, -1.7206 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.7634, 0.7634, -0.9986 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.7823, 0.7823, 2.4758 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 1.1242, 1.1242, -0.0089 FROM fund f WHERE f.fund_code = 'DEMO_FUND_015'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 1.1524, 1.1524, 2.5085 FROM fund f WHERE f.fund_code = 'DEMO_FUND_015'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 1.1616, 1.1616, 0.7983 FROM fund f WHERE f.fund_code = 'DEMO_FUND_015'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 1.1298, 1.1298, -2.7376 FROM fund f WHERE f.fund_code = 'DEMO_FUND_015'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 1.1442, 1.1442, 1.2746 FROM fund f WHERE f.fund_code = 'DEMO_FUND_015'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.8633, 0.8633, -1.5172 FROM fund f WHERE f.fund_code = 'DEMO_FUND_016'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.9078, 0.9078, 5.1546 FROM fund f WHERE f.fund_code = 'DEMO_FUND_016'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.9072, 0.9072, -0.0661 FROM fund f WHERE f.fund_code = 'DEMO_FUND_016'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.906, 0.906, -0.1323 FROM fund f WHERE f.fund_code = 'DEMO_FUND_016'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.9645, 0.9645, 6.457 FROM fund f WHERE f.fund_code = 'DEMO_FUND_016'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.7934, 0.7934, -2.3628 FROM fund f WHERE f.fund_code = 'DEMO_FUND_017'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.7935, 0.7935, 0.0126 FROM fund f WHERE f.fund_code = 'DEMO_FUND_017'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.7755, 0.7755, -2.2684 FROM fund f WHERE f.fund_code = 'DEMO_FUND_017'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.7595, 0.7595, -2.0632 FROM fund f WHERE f.fund_code = 'DEMO_FUND_017'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.7903, 0.7903, 4.0553 FROM fund f WHERE f.fund_code = 'DEMO_FUND_017'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.8148, 0.8148, -2.2904 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.8202, 0.8202, 0.6627 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.8162, 0.8162, -0.4877 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.8097, 0.8097, -0.7964 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.822, 0.822, 1.5191 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 1.1573, 1.1573, -0.0086 FROM fund f WHERE f.fund_code = 'DEMO_FUND_019'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 1.1864, 1.1864, 2.5145 FROM fund f WHERE f.fund_code = 'DEMO_FUND_019'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 1.1958, 1.1958, 0.7923 FROM fund f WHERE f.fund_code = 'DEMO_FUND_019'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 1.163, 1.163, -2.7429 FROM fund f WHERE f.fund_code = 'DEMO_FUND_019'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 1.1779, 1.1779, 1.2812 FROM fund f WHERE f.fund_code = 'DEMO_FUND_019'
UNION ALL
SELECT f.id, '2026-03-26 00:00:00', 0.8633, 0.8633, -2.7815 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
UNION ALL
SELECT f.id, '2026-03-27 00:00:00', 0.8696, 0.8696, 0.7298 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
UNION ALL
SELECT f.id, '2026-03-30 00:00:00', 0.8623, 0.8623, -0.8395 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
UNION ALL
SELECT f.id, '2026-03-31 00:00:00', 0.8661, 0.8661, 0.4407 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
UNION ALL
SELECT f.id, '2026-04-01 00:00:00', 0.879, 0.879, 1.4894 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
ON DUPLICATE KEY UPDATE nav = VALUES(nav), accumulated_nav = VALUES(accumulated_nav), daily_growth_rate = VALUES(daily_growth_rate), updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_return (fund_id, return_date, return_1w, return_1m, return_3m, return_6m, return_1y, return_3y, return_since_inception)
SELECT f.id, '2026-03-31', 3.8199, -1.0025, 20.5739, NULL, NULL, NULL, 18.5 FROM fund f WHERE f.fund_code = 'DEMO_FUND_001'
UNION ALL
SELECT f.id, '2026-04-01', 10.0458, 1.3381, 6.2528, NULL, NULL, NULL, -3.82 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2026-04-01', -0.8677, -15.0295, -5.991, NULL, NULL, NULL, -6.32 FROM fund f WHERE f.fund_code = 'DEMO_FUND_003'
UNION ALL
SELECT f.id, '2026-04-01', -0.7647, -4.7383, 3.0528, NULL, NULL, NULL, -0.08 FROM fund f WHERE f.fund_code = 'DEMO_FUND_004'
UNION ALL
SELECT f.id, '2026-04-01', -0.5232, -3.2543, 6.5518, NULL, NULL, NULL, 8.9599 FROM fund f WHERE f.fund_code = 'DEMO_FUND_005'
UNION ALL
SELECT f.id, '2026-04-01', -4.1118, -11.6975, -17.7269, NULL, NULL, NULL, -24.21 FROM fund f WHERE f.fund_code = 'DEMO_FUND_006'
UNION ALL
SELECT f.id, '2026-04-01', 0.1566, 1.8904, -0.8372, NULL, NULL, NULL, -4.06 FROM fund f WHERE f.fund_code = 'DEMO_FUND_007'
UNION ALL
SELECT f.id, '2026-04-01', -4.8583, -2.5419, 1.3983, NULL, NULL, NULL, 0.07 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2026-04-01', -8.417, -8.325, 8.3655, NULL, NULL, NULL, 9.46 FROM fund f WHERE f.fund_code = 'DEMO_FUND_009'
UNION ALL
SELECT f.id, '2026-04-01', -2.3162, -7.6684, -14.0917, NULL, NULL, NULL, -22.82 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2026-04-01', -0.0856, -5.1509, -3.8517, NULL, NULL, NULL, -6.64 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2026-04-01', 1.0908, 3.727, -2.8792, NULL, NULL, NULL, -4.54 FROM fund f WHERE f.fund_code = 'DEMO_FUND_012'
UNION ALL
SELECT f.id, '2026-04-01', -0.2868, -2.5138, 5.0394, NULL, NULL, NULL, -2.66 FROM fund f WHERE f.fund_code = 'DEMO_FUND_013'
UNION ALL
SELECT f.id, '2026-04-01', -2.3468, -7.7476, -14.2685, NULL, NULL, NULL, -21.77 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2026-04-01', 1.77, -9.14, 6.6058, NULL, NULL, NULL, 14.42 FROM fund f WHERE f.fund_code = 'DEMO_FUND_015'
UNION ALL
SELECT f.id, '2026-04-01', 10.0274, 1.4836, 6.41, NULL, NULL, NULL, -3.55 FROM fund f WHERE f.fund_code = 'DEMO_FUND_016'
UNION ALL
SELECT f.id, '2026-04-01', -2.7443, -13.5339, -13.8638, NULL, NULL, NULL, -20.97 FROM fund f WHERE f.fund_code = 'DEMO_FUND_017'
UNION ALL
SELECT f.id, '2026-04-01', -1.427, -10.5355, -13.8365, NULL, NULL, NULL, -17.8 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2026-04-01', 1.7712, -9.1827, 6.5298, NULL, NULL, NULL, 17.79 FROM fund f WHERE f.fund_code = 'DEMO_FUND_019'
UNION ALL
SELECT f.id, '2026-04-01', -1.0135, -10.1227, -4.3213, NULL, NULL, NULL, -12.1 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
ON DUPLICATE KEY UPDATE return_1w = VALUES(return_1w), return_1m = VALUES(return_1m), return_3m = VALUES(return_3m), return_6m = VALUES(return_6m), return_1y = VALUES(return_1y), return_since_inception = VALUES(return_since_inception), updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_risk_metric (fund_id, metric_date, volatility, max_drawdown, sharpe_ratio, standard_deviation, downside_deviation, beta)
SELECT f.id, '2026-03-31', 0.000673, 0.001354, 1.200000, 0.000673, 0.001354, -0.412 FROM fund f WHERE f.fund_code = 'DEMO_FUND_001'
UNION ALL
SELECT f.id, '2026-04-01', 0.035221, 0.00681, 1.200000, 0.035221, 0.00681, 1.812 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2026-04-01', 0.030603, 0.002002, 1.200000, 0.030603, 0.002002, 1.4921 FROM fund f WHERE f.fund_code = 'DEMO_FUND_003'
UNION ALL
SELECT f.id, '2026-04-01', 0.014343, 0.000948, 1.200000, 0.014343, 0.000948, 0.6922 FROM fund f WHERE f.fund_code = 'DEMO_FUND_004'
UNION ALL
SELECT f.id, '2026-04-01', 0.017699, 0.001456, 1.200000, 0.017699, 0.001456, 0.6297 FROM fund f WHERE f.fund_code = 'DEMO_FUND_005'
UNION ALL
SELECT f.id, '2026-04-01', 0.018827, 0.000729, 1.200000, 0.018827, 0.000729, 1.3118 FROM fund f WHERE f.fund_code = 'DEMO_FUND_006'
UNION ALL
SELECT f.id, '2026-04-01', 0.027613, 0.00468, 1.200000, 0.027613, 0.00468, 0.905 FROM fund f WHERE f.fund_code = 'DEMO_FUND_007'
UNION ALL
SELECT f.id, '2026-04-01', 0.002399, 0.001335, 1.200000, 0.002399, 0.001335, 0.8058 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2026-04-01', 0.022498, 0.001935, 1.200000, 0.022498, 0.001935, 0.7343 FROM fund f WHERE f.fund_code = 'DEMO_FUND_009'
UNION ALL
SELECT f.id, '2026-04-01', 0.00556, 0.000867, 1.200000, 0.00556, 0.000867, 1.2353 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2026-04-01', 0.004869, 0.000745, 1.200000, 0.004869, 0.000745, 1.0707 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2026-04-01', 0.008323, 0.00176, 1.200000, 0.008323, 0.00176, 0.5463 FROM fund f WHERE f.fund_code = 'DEMO_FUND_012'
UNION ALL
SELECT f.id, '2026-04-01', 0.007774, 0.000185, 1.200000, 0.007774, 0.000185, 0.6323 FROM fund f WHERE f.fund_code = 'DEMO_FUND_013'
UNION ALL
SELECT f.id, '2026-04-01', 0.00567, 0.000867, 1.200000, 0.00567, 0.000867, 1.2456 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2026-04-01', 0.027976, 0.002328, 1.200000, 0.027976, 0.002328, 0.9743 FROM fund f WHERE f.fund_code = 'DEMO_FUND_015'
UNION ALL
SELECT f.id, '2026-04-01', 0.035632, 0.006858, 1.200000, 0.035632, 0.006858, 1.8088 FROM fund f WHERE f.fund_code = 'DEMO_FUND_016'
UNION ALL
SELECT f.id, '2026-04-01', 0.019136, 0.000595, 1.200000, 0.019136, 0.000595, 1.4476 FROM fund f WHERE f.fund_code = 'DEMO_FUND_017'
UNION ALL
SELECT f.id, '2026-04-01', 0.032389, 0.002811, 1.200000, 0.032389, 0.002811, 1.0368 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2026-04-01', 0.028129, 0.002345, 1.200000, 0.028129, 0.002345, 0.9757 FROM fund f WHERE f.fund_code = 'DEMO_FUND_019'
UNION ALL
SELECT f.id, '2026-04-01', 0.020283, 0.001471, 1.200000, 0.020283, 0.001471, 0.8758 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
ON DUPLICATE KEY UPDATE volatility = VALUES(volatility), max_drawdown = VALUES(max_drawdown), sharpe_ratio = VALUES(sharpe_ratio), standard_deviation = VALUES(standard_deviation), downside_deviation = VALUES(downside_deviation), beta = VALUES(beta), updated_at = CURRENT_TIMESTAMP;

DELETE FROM fund_holding WHERE fund_id IN (SELECT id FROM fund WHERE fund_code LIKE 'DEMO_FUND_%');
INSERT INTO fund_holding (fund_id, report_date, holding_name, holding_code, holding_type, market_value, ratio)
SELECT f.id, '2025-12-31', '药明生物技术有限公司', '02269', 'STOCK', 10464381.76, 0.1088 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2025-12-31', '百济神州有限公司', '06160', 'STOCK', 9360556.6, 0.0973 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2025-12-31', '信达生物制药', '01801', 'STOCK', 8471074.58, 0.0881 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2025-12-31', '康方生物科技(开曼)有限公司', '09926', 'STOCK', 8063044.94, 0.0838 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2025-12-31', '石药集团有限公司', '01093', 'STOCK', 6609077.51, 0.0687 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2025-12-31', '阳光电源', '300274', 'STOCK', 5575904, 0.1443 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2025-12-31', '宁德时代', '300750', 'STOCK', 5325637.26, 0.1378 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2025-12-31', '汇川技术', '300124', 'STOCK', 4608162.09, 0.1192 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2025-12-31', '亿纬锂能', '300014', 'STOCK', 2698264.32, 0.0698 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2025-12-31', '先导智能', '300450', 'STOCK', 1722010.92, 0.0446 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2025-12-31', '腾讯控股有限公司', '00700', 'STOCK', 105121891.95, 0.1531 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2025-12-31', '阿里巴巴集团控股有限公司', '09988', 'STOCK', 98837233, 0.1439 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2025-12-31', '小米集团', '01810', 'STOCK', 91808266.57, 0.1337 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2025-12-31', '美团', '03690', 'STOCK', 70434152.37, 0.1026 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2025-12-31', '中芯国际集成电路制造有限公司', '00981', 'STOCK', 44787337.89, 0.0652 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2025-12-31', '汇丰控股有限公司', '00005', 'STOCK', 22376155.51, 0.1115 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2025-12-31', '腾讯控股有限公司', '00700', 'STOCK', 19693447.59, 0.0982 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2025-12-31', '阿里巴巴集团控股有限公司', '09988', 'STOCK', 18560195.52, 0.0925 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2025-12-31', '中国建设银行股份有限公司', '00939', 'STOCK', 11661934.06, 0.0581 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2025-12-31', '友邦保险控股有限公司', '01299', 'STOCK', 10579722.95, 0.0527 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2025-12-31', '腾讯控股有限公司', '00700', 'STOCK', 251578382.7, 0.154 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2025-12-31', '阿里巴巴集团控股有限公司', '09988', 'STOCK', 236548982.54, 0.1448 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2025-12-31', '小米集团', '01810', 'STOCK', 219737818.36, 0.1345 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2025-12-31', '美团', '03690', 'STOCK', 168579184.66, 0.1032 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2025-12-31', '中芯国际集成电路制造有限公司', '00981', 'STOCK', 107257284.68, 0.0656 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2025-12-31', '东方财富', '300059', 'STOCK', 122951356, 0.1408 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2025-12-31', '中信证券', '600030', 'STOCK', 117662193, 0.1348 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2025-12-31', '国泰海通', '601211', 'STOCK', 97464540, 0.1116 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2025-12-31', '华泰证券', '601688', 'STOCK', 57868629, 0.0663 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2025-12-31', '广发证券', '000776', 'STOCK', 27280578, 0.0312 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2025-12-31', '百胜中国控股有限公司', '09987', 'STOCK', 38436409.68, 0.0823 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
UNION ALL
SELECT f.id, '2025-12-31', '农夫山泉股份有限公司', '09633', 'STOCK', 37551537.69, 0.0804 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
UNION ALL
SELECT f.id, '2025-12-31', '安踏体育用品有限公司', '02020', 'STOCK', 37395746.69, 0.08 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
UNION ALL
SELECT f.id, '2025-12-31', '泡泡玛特国际集团有限公司', '09992', 'STOCK', 35330967.71, 0.0756 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
UNION ALL
SELECT f.id, '2025-12-31', '万洲国际有限公司', '00288', 'STOCK', 27036242.32, 0.0579 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
;

DELETE FROM fund_industry_allocation WHERE fund_id IN (SELECT id FROM fund WHERE fund_code LIKE 'DEMO_FUND_%');
INSERT INTO fund_industry_allocation (fund_id, report_date, industry_name, ratio)
SELECT f.id, '2025-10-27', '医疗保健', 0.1174 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2025-10-27', '日常消费品', 0.007 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2025-12-31', '医疗保健', 0.9467 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2025-12-31', '日常消费品', 0.0479 FROM fund f WHERE f.fund_code = 'DEMO_FUND_002'
UNION ALL
SELECT f.id, '2025-11-17', '信息传输、软件和信息技术服务业', 0.34 FROM fund f WHERE f.fund_code = 'DEMO_FUND_003'
UNION ALL
SELECT f.id, '2025-11-17', '制造业', 0.1275 FROM fund f WHERE f.fund_code = 'DEMO_FUND_003'
UNION ALL
SELECT f.id, '2025-11-20', '房地产', 0.054 FROM fund f WHERE f.fund_code = 'DEMO_FUND_004'
UNION ALL
SELECT f.id, '2025-11-20', '公用事业', 0.054 FROM fund f WHERE f.fund_code = 'DEMO_FUND_004'
UNION ALL
SELECT f.id, '2025-11-20', '通讯业务', 0.0263 FROM fund f WHERE f.fund_code = 'DEMO_FUND_004'
UNION ALL
SELECT f.id, '2025-11-20', '信息技术', 0.0013 FROM fund f WHERE f.fund_code = 'DEMO_FUND_004'
UNION ALL
SELECT f.id, '2025-11-20', '金融', 0.0641 FROM fund f WHERE f.fund_code = 'DEMO_FUND_004'
UNION ALL
SELECT f.id, '2025-11-06', '住宿和餐饮业', 0.0018 FROM fund f WHERE f.fund_code = 'DEMO_FUND_005'
UNION ALL
SELECT f.id, '2025-11-06', '交通运输、仓储和邮政业', 0.0567 FROM fund f WHERE f.fund_code = 'DEMO_FUND_005'
UNION ALL
SELECT f.id, '2025-11-06', '批发和零售业', 0.0045 FROM fund f WHERE f.fund_code = 'DEMO_FUND_005'
UNION ALL
SELECT f.id, '2025-11-06', '制造业', 0.2801 FROM fund f WHERE f.fund_code = 'DEMO_FUND_005'
UNION ALL
SELECT f.id, '2025-11-06', '采矿业', 0.0884 FROM fund f WHERE f.fund_code = 'DEMO_FUND_005'
UNION ALL
SELECT f.id, '2025-11-06', '信息技术', 0.0006 FROM fund f WHERE f.fund_code = 'DEMO_FUND_006'
UNION ALL
SELECT f.id, '2025-11-17', '信息技术', 0.015 FROM fund f WHERE f.fund_code = 'DEMO_FUND_007'
UNION ALL
SELECT f.id, '2025-11-17', '非日常生活消费品', 0.1615 FROM fund f WHERE f.fund_code = 'DEMO_FUND_007'
UNION ALL
SELECT f.id, '2025-11-17', '工业', 0.0157 FROM fund f WHERE f.fund_code = 'DEMO_FUND_007'
UNION ALL
SELECT f.id, '2025-11-17', '原材料', 0.006 FROM fund f WHERE f.fund_code = 'DEMO_FUND_007'
UNION ALL
SELECT f.id, '2025-10-27', '水利、环境和公共设施管理业', 0.0011 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2025-10-27', '科学研究和技术服务业', 0.0026 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2025-10-27', '制造业', 0.7109 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2025-12-31', '水利、环境和公共设施管理业', 0.0024 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2025-12-31', '科学研究和技术服务业', 0.0034 FROM fund f WHERE f.fund_code = 'DEMO_FUND_008'
UNION ALL
SELECT f.id, '2025-11-20', '科学研究和技术服务业', 0.0009 FROM fund f WHERE f.fund_code = 'DEMO_FUND_009'
UNION ALL
SELECT f.id, '2025-11-20', '电力、热力、燃气及水生产和供应业', 0.0074 FROM fund f WHERE f.fund_code = 'DEMO_FUND_009'
UNION ALL
SELECT f.id, '2025-11-20', '制造业', 0.1842 FROM fund f WHERE f.fund_code = 'DEMO_FUND_009'
UNION ALL
SELECT f.id, '2025-10-30', '房地产', 0.0072 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2025-10-30', '通讯业务', 0.0857 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2025-10-30', '信息技术', 0.1089 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2025-10-30', '医疗保健', 0.0413 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2025-10-30', '日常消费品', 0.0054 FROM fund f WHERE f.fund_code = 'DEMO_FUND_010'
UNION ALL
SELECT f.id, '2025-10-27', '房地产', 0.0133 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2025-10-27', '公用事业', 0.0053 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2025-10-27', '通讯业务', 0.0834 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2025-10-27', '信息技术', 0.0325 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2025-10-27', '金融', 0.1669 FROM fund f WHERE f.fund_code = 'DEMO_FUND_011'
UNION ALL
SELECT f.id, '2025-12-01', '金融业', 0.3014 FROM fund f WHERE f.fund_code = 'DEMO_FUND_012'
UNION ALL
SELECT f.id, '2025-11-13', '房地产', 0.0037 FROM fund f WHERE f.fund_code = 'DEMO_FUND_013'
UNION ALL
SELECT f.id, '2025-11-13', '公用事业', 0.02 FROM fund f WHERE f.fund_code = 'DEMO_FUND_013'
UNION ALL
SELECT f.id, '2025-11-13', '通讯业务', 0.0199 FROM fund f WHERE f.fund_code = 'DEMO_FUND_013'
UNION ALL
SELECT f.id, '2025-11-13', '金融', 0.0897 FROM fund f WHERE f.fund_code = 'DEMO_FUND_013'
UNION ALL
SELECT f.id, '2025-11-13', '工业', 0.0537 FROM fund f WHERE f.fund_code = 'DEMO_FUND_013'
UNION ALL
SELECT f.id, '2025-11-06', '房地产', 0.002 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2025-11-06', '通讯业务', 0.0253 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2025-11-06', '信息技术', 0.031 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2025-11-06', '医疗保健', 0.0119 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2025-11-06', '日常消费品', 0.0016 FROM fund f WHERE f.fund_code = 'DEMO_FUND_014'
UNION ALL
SELECT f.id, '2025-11-07', '制造业', 0.1974 FROM fund f WHERE f.fund_code = 'DEMO_FUND_015'
UNION ALL
SELECT f.id, '2025-11-07', '采矿业', 0.0025 FROM fund f WHERE f.fund_code = 'DEMO_FUND_015'
UNION ALL
SELECT f.id, '2025-11-20', '医疗保健', 0.0143 FROM fund f WHERE f.fund_code = 'DEMO_FUND_016'
UNION ALL
SELECT f.id, '2025-11-20', '日常消费品', 0.0008 FROM fund f WHERE f.fund_code = 'DEMO_FUND_016'
UNION ALL
SELECT f.id, '2025-11-06', '通讯业务', 0.0116 FROM fund f WHERE f.fund_code = 'DEMO_FUND_017'
UNION ALL
SELECT f.id, '2025-11-06', '信息技术', 0.1647 FROM fund f WHERE f.fund_code = 'DEMO_FUND_017'
UNION ALL
SELECT f.id, '2025-11-06', '金融', 0.0018 FROM fund f WHERE f.fund_code = 'DEMO_FUND_017'
UNION ALL
SELECT f.id, '2025-11-06', '非日常生活消费品', 0.0018 FROM fund f WHERE f.fund_code = 'DEMO_FUND_017'
UNION ALL
SELECT f.id, '2025-11-06', '工业', 0.0096 FROM fund f WHERE f.fund_code = 'DEMO_FUND_017'
UNION ALL
SELECT f.id, '2025-10-28', '金融业', 0.701 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2025-12-31', '金融业', 0.9959 FROM fund f WHERE f.fund_code = 'DEMO_FUND_018'
UNION ALL
SELECT f.id, '2025-11-18', '制造业', 0.1137 FROM fund f WHERE f.fund_code = 'DEMO_FUND_019'
UNION ALL
SELECT f.id, '2025-11-18', '采矿业', 0.0016 FROM fund f WHERE f.fund_code = 'DEMO_FUND_019'
UNION ALL
SELECT f.id, '2025-10-13', '日常消费品', 0.0647 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
UNION ALL
SELECT f.id, '2025-10-13', '非日常生活消费品', 0.088 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
UNION ALL
SELECT f.id, '2025-12-31', '日常消费品', 0.4184 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
UNION ALL
SELECT f.id, '2025-12-31', '非日常生活消费品', 0.5723 FROM fund f WHERE f.fund_code = 'DEMO_FUND_020'
;

UPDATE portfolio_product SET product_name = CASE product_code WHEN 'DEMO_STABLE_INCOME_PRODUCT' THEN '稳健收益演示组合' WHEN 'DEMO_BALANCED_GROWTH_PRODUCT' THEN '均衡成长演示组合' WHEN 'DEMO_ACTIVE_EQUITY_PRODUCT' THEN '积极权益演示组合' ELSE product_name END, description = 'DEMO: course demo portfolio based on validated RESSET CSV samples under data/. Not investment advice.' WHERE product_code IN ('DEMO_STABLE_INCOME_PRODUCT', 'DEMO_BALANCED_GROWTH_PRODUCT', 'DEMO_ACTIVE_EQUITY_PRODUCT');
UPDATE portfolio_product_rule SET fee_rule = 'DEMO: subscription fee rule from acceptance dataset.', redeem_rule = 'DEMO: redemption rule from acceptance dataset.' WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code LIKE 'DEMO_%');
UPDATE portfolio_product_disclosure SET title = CONCAT('DEMO_', (SELECT p.product_code FROM portfolio_product p WHERE p.id = portfolio_product_disclosure.product_id), '_DISCLOSURE'), content = 'DEMO: disclosure content for acceptance review, based on demo dataset. Not investment advice.' WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code LIKE 'DEMO_%');
