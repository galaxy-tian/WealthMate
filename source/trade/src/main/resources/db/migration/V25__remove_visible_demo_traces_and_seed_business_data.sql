SET NAMES utf8mb4;

UPDATE sys_user
SET display_name = '系统管理员',
    status = 1
WHERE username = 'admin';

INSERT INTO sys_role (role_code, role_name, status, remark)
VALUES ('CLIENT', '客户端普通用户', 1, '客户端访问角色')
ON DUPLICATE KEY UPDATE
    role_name = VALUES(role_name),
    status = VALUES(status),
    remark = VALUES(remark);

INSERT INTO sys_user (username, password_hash, display_name, phone, email, status)
VALUES (
    'client_demo',
    '5b9af6660c393d148419bed2a8bc5fb8e182dd33b300c95b53e02625b86b9dd5',
    '张明远',
    '13900000021',
    'zhangmingyuan@example.com',
    1
)
ON DUPLICATE KEY UPDATE
    password_hash = VALUES(password_hash),
    display_name = VALUES(display_name),
    phone = VALUES(phone),
    email = VALUES(email),
    status = VALUES(status);

DELETE sur
FROM sys_user_role sur
JOIN sys_user u ON sur.user_id = u.id
JOIN sys_role r ON sur.role_id = r.id
WHERE (u.username = 'client_demo' AND r.role_code <> 'CLIENT')
   OR (u.username = 'admin' AND r.role_code = 'CLIENT');

INSERT INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id
FROM sys_user u
JOIN sys_role r ON r.role_code = 'CLIENT'
WHERE u.username = 'client_demo'
ON DUPLICATE KEY UPDATE user_id = VALUES(user_id);

UPDATE strategy
SET strategy_name = '沪深300增强选基策略',
    description = '围绕指数增强、红利、固收与均衡配置构建的选基策略。',
    status = 'ACTIVE'
WHERE strategy_code = 'CSI300_ENHANCED_STRATEGY';

INSERT INTO strategy (strategy_code, strategy_name, strategy_type, risk_level, description, status)
VALUES (
    'CORE_ASSET_ALLOCATION',
    '核心资产配置策略',
    'FUND_ALLOCATION',
    'MEDIUM',
    '结合风险预算、资产相关性和组合波动控制进行多资产配置。',
    'ACTIVE'
)
ON DUPLICATE KEY UPDATE
    strategy_name = VALUES(strategy_name),
    strategy_type = VALUES(strategy_type),
    risk_level = VALUES(risk_level),
    description = VALUES(description),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @strategy_id = (SELECT id FROM strategy WHERE strategy_code = 'CORE_ASSET_ALLOCATION' LIMIT 1);

UPDATE fund_company SET company_code = 'FC0001', company_name = '华夏基金管理有限公司', company_short_name = '华夏基金' WHERE company_code = 'DEMO_COMPANY_HX';
UPDATE fund_company SET company_code = 'FC0002', company_name = '易方达基金管理有限公司', company_short_name = '易方达基金' WHERE company_code = 'DEMO_COMPANY_YFD';
UPDATE fund_company SET company_code = 'FC0003', company_name = '南方基金管理股份有限公司', company_short_name = '南方基金' WHERE company_code = 'DEMO_COMPANY_NF';
UPDATE fund_company SET company_code = 'FC0004', company_name = '博时基金管理有限公司', company_short_name = '博时基金' WHERE company_code = 'DEMO_COMPANY_BS';
UPDATE fund_company SET company_code = 'FC0005', company_name = '招商基金管理有限公司', company_short_name = '招商基金' WHERE company_code = 'DEMO_COMPANY_ZS';
UPDATE fund_company SET company_code = 'FC0006', company_name = '广发基金管理有限公司', company_short_name = '广发基金' WHERE company_code = 'DEMO_COMPANY_GF';
UPDATE fund_company SET company_code = 'FC0007', company_name = '富国基金管理有限公司', company_short_name = '富国基金' WHERE company_code = 'DEMO_COMPANY_FG';
UPDATE fund_company SET company_code = 'FC0008', company_name = '鹏华基金管理有限公司', company_short_name = '鹏华基金' WHERE company_code = 'DEMO_COMPANY_PH';
UPDATE fund_company SET company_code = 'FC0009', company_name = '汇添富基金管理股份有限公司', company_short_name = '汇添富基金' WHERE company_code = 'DEMO_COMPANY_HTF';
UPDATE fund_company SET company_code = 'FC0010', company_name = '工银瑞信基金管理有限公司', company_short_name = '工银瑞信基金' WHERE company_code = 'DEMO_COMPANY_GY';

INSERT INTO fund_company (company_code, company_name, company_short_name, establish_date, manage_scale, description, status)
VALUES
    ('FC0001', '华夏基金管理有限公司', '华夏基金', '1998-04-09', 12800.00, '综合型公募基金管理公司。', 1),
    ('FC0002', '易方达基金管理有限公司', '易方达基金', '2001-04-17', 16200.00, '覆盖权益、固收与多资产配置。', 1),
    ('FC0003', '南方基金管理股份有限公司', '南方基金', '1998-03-06', 11850.00, '长期提供多元化基金产品。', 1),
    ('FC0004', '博时基金管理有限公司', '博时基金', '1998-07-13', 10320.00, '固收与指数产品线较完整。', 1),
    ('FC0005', '招商基金管理有限公司', '招商基金', '2002-12-27', 9200.00, '资产配置与行业主题产品覆盖广泛。', 1),
    ('FC0006', '广发基金管理有限公司', '广发基金', '2003-08-05', 11080.00, '权益、海外与指数产品较丰富。', 1),
    ('FC0007', '富国基金管理有限公司', '富国基金', '1999-04-13', 9800.00, '权益投资与量化产品具备长期积累。', 1),
    ('FC0008', '鹏华基金管理有限公司', '鹏华基金', '1998-12-22', 8600.00, '固定收益和指数产品较成熟。', 1),
    ('FC0009', '汇添富基金管理股份有限公司', '汇添富基金', '2005-02-03', 9500.00, '消费、医药和均衡风格产品较多。', 1),
    ('FC0010', '工银瑞信基金管理有限公司', '工银瑞信基金', '2005-06-21', 9800.00, '稳健配置和核心资产产品体系完善。', 1),
    ('FC0011', '嘉实基金管理有限公司', '嘉实基金', '1999-03-25', 10400.00, '宽基指数和主动权益产品线完整。', 1),
    ('FC0012', '景顺长城基金管理有限公司', '景顺长城基金', '2003-06-12', 7200.00, '成长风格与行业主题产品较突出。', 1),
    ('FC0013', '银华基金管理股份有限公司', '银华基金', '2001-05-28', 6900.00, '红利、指数和养老目标产品布局较全。', 1),
    ('FC0014', '中欧基金管理有限公司', '中欧基金', '2006-07-19', 6500.00, '权益和固收产品管理经验较丰富。', 1),
    ('FC0015', '平安基金管理有限公司', '平安基金', '2011-01-07', 5800.00, '短债、货币和多资产配置产品覆盖完善。', 1)
ON DUPLICATE KEY UPDATE
    company_name = VALUES(company_name),
    company_short_name = VALUES(company_short_name),
    establish_date = VALUES(establish_date),
    manage_scale = VALUES(manage_scale),
    description = VALUES(description),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

UPDATE fund_manager SET manager_code = 'FM0001', introduction = '长期负责指数增强与量化策略研究。' WHERE manager_code = 'DEMO_MANAGER_001';
UPDATE fund_manager SET manager_code = 'FM0002', introduction = '专注多资产配置与稳健收益组合管理。' WHERE manager_code = 'DEMO_MANAGER_002';
UPDATE fund_manager SET manager_code = 'FM0003', introduction = '擅长权益行业轮动与成长风格配置。' WHERE manager_code = 'DEMO_MANAGER_003';
UPDATE fund_manager SET manager_code = 'FM0004', introduction = '负责固收、短债与现金管理策略。' WHERE manager_code = 'DEMO_MANAGER_004';
UPDATE fund_manager SET manager_code = 'FM0005', introduction = '负责海外资产与商品配置研究。' WHERE manager_code = 'DEMO_MANAGER_005';

INSERT INTO fund_manager (manager_code, manager_name, education, profile, qualification_date, introduction, status)
VALUES
    ('FM0001', '李明远', '硕士', '指数增强与量化投资', '2016-01-01', '长期负责指数增强与量化策略研究。', 1),
    ('FM0002', '周若琳', '硕士', '多资产配置', '2017-03-01', '专注多资产配置与稳健收益组合管理。', 1),
    ('FM0003', '陈思源', '硕士', '成长权益投资', '2015-06-01', '擅长权益行业轮动与成长风格配置。', 1),
    ('FM0004', '王嘉宁', '硕士', '固收投资', '2018-09-01', '负责固收、短债与现金管理策略。', 1),
    ('FM0005', '赵一航', '硕士', '海外资产配置', '2019-05-01', '负责海外资产与商品配置研究。', 1),
    ('FM0006', '孙雅琪', '硕士', '消费行业研究', '2016-07-01', '聚焦消费和核心资产长期配置。', 1),
    ('FM0007', '刘亦辰', '博士', '医药健康研究', '2014-09-01', '负责医药健康与创新成长领域研究。', 1),
    ('FM0008', '何雨桐', '硕士', '红利价值投资', '2017-11-01', '长期跟踪红利、价值和低波动策略。', 1),
    ('FM0009', '郑子墨', '硕士', '科技成长投资', '2018-04-01', '负责科技制造和创新主题配置。', 1),
    ('FM0010', '钱思涵', '硕士', '短债与货币市场', '2016-12-01', '专注现金管理和短久期债券投资。', 1),
    ('FM0011', '吴清扬', '硕士', '宽基指数投资', '2015-10-01', '负责宽基指数和指数增强产品管理。', 1),
    ('FM0012', '徐知远', '硕士', '养老目标配置', '2017-05-01', '负责生命周期和目标风险策略。', 1),
    ('FM0013', '马睿哲', '硕士', '可转债策略', '2018-08-01', '擅长可转债和固收增强投资。', 1),
    ('FM0014', '朱若溪', '硕士', '新能源研究', '2019-02-01', '聚焦新能源产业链和制造升级。', 1),
    ('FM0015', '胡承泽', '博士', '金融工程', '2016-05-01', '负责因子模型和组合风险预算。', 1),
    ('FM0016', '林书瑶', '硕士', 'QDII 投资', '2018-10-01', '负责全球权益和海外资产配置。', 1),
    ('FM0017', '郭景行', '硕士', '债券研究', '2015-12-01', '负责信用债和利率债组合管理。', 1),
    ('FM0018', '韩沐阳', '硕士', '行业轮动', '2019-07-01', '跟踪行业景气度与估值轮动。', 1),
    ('FM0019', '梁依诺', '硕士', '黄金与商品', '2020-01-01', '负责黄金、商品和避险资产配置。', 1),
    ('FM0020', '宋知秋', '硕士', '均衡混合投资', '2016-03-01', '负责均衡风格和风险平价组合。', 1)
ON DUPLICATE KEY UPDATE
    manager_name = VALUES(manager_name),
    education = VALUES(education),
    profile = VALUES(profile),
    qualification_date = VALUES(qualification_date),
    introduction = VALUES(introduction),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

UPDATE fund SET fund_code = 'F000001' WHERE fund_code = 'DEMO_FUND_001';
UPDATE fund SET fund_code = 'F000002' WHERE fund_code = 'DEMO_FUND_002';
UPDATE fund SET fund_code = 'F000003' WHERE fund_code = 'DEMO_FUND_003';
UPDATE fund SET fund_code = 'F000004' WHERE fund_code = 'DEMO_FUND_004';
UPDATE fund SET fund_code = 'F000005' WHERE fund_code = 'DEMO_FUND_005';
UPDATE fund SET fund_code = 'F000006' WHERE fund_code = 'DEMO_FUND_006';
UPDATE fund SET fund_code = 'F000007' WHERE fund_code = 'DEMO_FUND_007';
UPDATE fund SET fund_code = 'F000008' WHERE fund_code = 'DEMO_FUND_008';
UPDATE fund SET fund_code = 'F000009' WHERE fund_code = 'DEMO_FUND_009';
UPDATE fund SET fund_code = 'F000010' WHERE fund_code = 'DEMO_FUND_010';
UPDATE fund SET fund_code = 'F000011' WHERE fund_code = 'DEMO_FUND_011';
UPDATE fund SET fund_code = 'F000012' WHERE fund_code = 'DEMO_FUND_012';
UPDATE fund SET fund_code = 'F000013' WHERE fund_code = 'DEMO_FUND_013';
UPDATE fund SET fund_code = 'F000014' WHERE fund_code = 'DEMO_FUND_014';
UPDATE fund SET fund_code = 'F000015' WHERE fund_code = 'DEMO_FUND_015';
UPDATE fund SET fund_code = 'F000016' WHERE fund_code = 'DEMO_FUND_016';
UPDATE fund SET fund_code = 'F000017' WHERE fund_code = 'DEMO_FUND_017';
UPDATE fund SET fund_code = 'F000018' WHERE fund_code = 'DEMO_FUND_018';
UPDATE fund SET fund_code = 'F000019' WHERE fund_code = 'DEMO_FUND_019';
UPDATE fund SET fund_code = 'F000020' WHERE fund_code = 'DEMO_FUND_020';

INSERT INTO fund (fund_code, fund_name, fund_type, risk_level, company_id, inception_date, currency_type, latest_nav, status)
SELECT seed.fund_code, seed.fund_name, seed.fund_type, seed.risk_level, fc.id, seed.inception_date, 'CNY', seed.latest_nav, 1
FROM (
    SELECT 'F000001' fund_code, '华夏沪深300指数增强A' fund_name, 'INDEX' fund_type, 3 risk_level, 'FC0001' company_code, '2021-01-04' inception_date, 1.186000 latest_nav UNION ALL
    SELECT 'F000002', '易方达蓝筹精选混合', 'MIXED', 4, 'FC0002', '2021-02-08', 1.245000 UNION ALL
    SELECT 'F000003', '南方中证红利低波动ETF', 'INDEX', 3, 'FC0003', '2021-03-12', 1.128000 UNION ALL
    SELECT 'F000004', '博时信用债稳健收益A', 'BOND', 2, 'FC0004', '2021-04-16', 1.072000 UNION ALL
    SELECT 'F000005', '招商中证白酒指数A', 'INDEX', 5, 'FC0005', '2021-05-20', 1.318000 UNION ALL
    SELECT 'F000006', '广发纳斯达克100ETF联接', 'QDII', 5, 'FC0006', '2021-06-24', 1.276000 UNION ALL
    SELECT 'F000007', '富国天惠成长混合A', 'MIXED', 4, 'FC0007', '2021-07-28', 1.224000 UNION ALL
    SELECT 'F000008', '鹏华丰禄债券A', 'BOND', 1, 'FC0008', '2021-08-30', 1.041000 UNION ALL
    SELECT 'F000009', '汇添富消费行业混合', 'MIXED', 4, 'FC0009', '2021-09-10', 1.196000 UNION ALL
    SELECT 'F000010', '工银瑞信核心价值混合A', 'MIXED', 3, 'FC0010', '2021-10-15', 1.154000 UNION ALL
    SELECT 'F000011', '天弘现金稳健货币A', 'MONEY', 1, 'FC0015', '2022-01-05', 1.000800 UNION ALL
    SELECT 'F000012', '嘉实沪深300ETF联接A', 'INDEX', 3, 'FC0011', '2022-02-11', 1.109000 UNION ALL
    SELECT 'F000013', '景顺长城新兴成长混合A', 'MIXED', 4, 'FC0012', '2022-03-18', 1.238000 UNION ALL
    SELECT 'F000014', '银华中证央企红利ETF', 'INDEX', 3, 'FC0013', '2022-04-22', 1.086000 UNION ALL
    SELECT 'F000015', '中欧医疗健康混合A', 'STOCK', 5, 'FC0014', '2022-05-27', 1.168000 UNION ALL
    SELECT 'F000016', '华安黄金ETF联接A', 'COMMODITY', 3, 'FC0006', '2022-06-30', 1.092000 UNION ALL
    SELECT 'F000017', '兴全合润混合A', 'MIXED', 4, 'FC0007', '2022-07-12', 1.215000 UNION ALL
    SELECT 'F000018', '平安短债债券A', 'BOND', 1, 'FC0015', '2022-08-19', 1.026000 UNION ALL
    SELECT 'F000019', '交银趋势优先混合A', 'MIXED', 4, 'FC0010', '2022-09-23', 1.187000 UNION ALL
    SELECT 'F000020', '国泰中证全指证券公司ETF', 'INDEX', 5, 'FC0001', '2022-10-28', 1.146000 UNION ALL
    SELECT 'F000021', '南方稳健成长混合A', 'MIXED', 3, 'FC0003', '2023-01-06', 1.083000 UNION ALL
    SELECT 'F000022', '博时安盈债券A', 'BOND', 2, 'FC0004', '2023-01-13', 1.045000 UNION ALL
    SELECT 'F000023', '招商产业精选股票A', 'STOCK', 5, 'FC0005', '2023-01-20', 1.156000 UNION ALL
    SELECT 'F000024', '广发价值领先混合A', 'MIXED', 4, 'FC0006', '2023-02-03', 1.132000 UNION ALL
    SELECT 'F000025', '富国中证红利指数增强A', 'INDEX', 3, 'FC0007', '2023-02-10', 1.095000 UNION ALL
    SELECT 'F000026', '鹏华双债增利债券A', 'BOND', 2, 'FC0008', '2023-02-17', 1.038000 UNION ALL
    SELECT 'F000027', '汇添富均衡增长混合A', 'MIXED', 3, 'FC0009', '2023-02-24', 1.121000 UNION ALL
    SELECT 'F000028', '工银瑞信稳健回报混合A', 'MIXED', 3, 'FC0010', '2023-03-03', 1.076000 UNION ALL
    SELECT 'F000029', '嘉实中证500指数增强A', 'INDEX', 4, 'FC0011', '2023-03-10', 1.102000 UNION ALL
    SELECT 'F000030', '景顺长城核心竞争力混合A', 'MIXED', 4, 'FC0012', '2023-03-17', 1.184000 UNION ALL
    SELECT 'F000031', '银华稳健增利债券A', 'BOND', 2, 'FC0013', '2023-03-24', 1.049000 UNION ALL
    SELECT 'F000032', '中欧新蓝筹混合A', 'MIXED', 4, 'FC0014', '2023-03-31', 1.137000 UNION ALL
    SELECT 'F000033', '平安现金添利货币A', 'MONEY', 1, 'FC0015', '2023-04-07', 1.000600 UNION ALL
    SELECT 'F000034', '华夏恒生科技联接A', 'QDII', 5, 'FC0001', '2023-04-14', 1.088000 UNION ALL
    SELECT 'F000035', '易方达安心回馈混合A', 'MIXED', 3, 'FC0002', '2023-04-21', 1.066000 UNION ALL
    SELECT 'F000036', '南方高端制造股票A', 'STOCK', 5, 'FC0003', '2023-04-28', 1.142000 UNION ALL
    SELECT 'F000037', '博时月月享短债A', 'BOND', 1, 'FC0004', '2023-05-05', 1.019000 UNION ALL
    SELECT 'F000038', '招商丰泰灵活配置A', 'MIXED', 3, 'FC0005', '2023-05-12', 1.074000 UNION ALL
    SELECT 'F000039', '广发医药健康混合A', 'STOCK', 5, 'FC0006', '2023-05-19', 1.113000 UNION ALL
    SELECT 'F000040', '富国可转债增强A', 'BOND', 3, 'FC0007', '2023-05-26', 1.067000 UNION ALL
    SELECT 'F000041', '鹏华产业精选混合A', 'MIXED', 4, 'FC0008', '2023-06-02', 1.091000 UNION ALL
    SELECT 'F000042', '汇添富价值精选混合A', 'MIXED', 4, 'FC0009', '2023-06-09', 1.125000 UNION ALL
    SELECT 'F000043', '工银瑞信养老目标稳健A', 'FOF', 2, 'FC0010', '2023-06-16', 1.052000 UNION ALL
    SELECT 'F000044', '嘉实稳华纯债债券A', 'BOND', 1, 'FC0011', '2023-06-23', 1.028000 UNION ALL
    SELECT 'F000045', '景顺长城量化精选股票A', 'STOCK', 5, 'FC0012', '2023-06-30', 1.106000 UNION ALL
    SELECT 'F000046', '银华中短债债券A', 'BOND', 1, 'FC0013', '2023-07-07', 1.024000 UNION ALL
    SELECT 'F000047', '中欧价值智选混合A', 'MIXED', 4, 'FC0014', '2023-07-14', 1.098000 UNION ALL
    SELECT 'F000048', '平安沪深300ETF联接A', 'INDEX', 3, 'FC0015', '2023-07-21', 1.071000 UNION ALL
    SELECT 'F000049', '华夏能源革新股票A', 'STOCK', 5, 'FC0001', '2023-07-28', 1.151000 UNION ALL
    SELECT 'F000050', '易方达稳健配置混合A', 'MIXED', 3, 'FC0002', '2023-08-04', 1.064000
) seed
JOIN fund_company fc ON fc.company_code = seed.company_code
ON DUPLICATE KEY UPDATE
    fund_name = VALUES(fund_name),
    fund_type = VALUES(fund_type),
    risk_level = VALUES(risk_level),
    company_id = VALUES(company_id),
    inception_date = VALUES(inception_date),
    latest_nav = VALUES(latest_nav),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM fund_manager_rel
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-5][0-9]$');

INSERT INTO fund_manager_rel (fund_id, manager_id, start_date, end_date, current_flag)
SELECT f.id,
       m.id,
       DATE('2023-01-01'),
       NULL,
       1
FROM fund f
JOIN fund_manager m ON m.manager_code = CONCAT('FM', LPAD(1 + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 20), 4, '0'))
WHERE f.fund_code REGEXP '^F0000[0-5][0-9]$';

DELETE FROM fund_nav
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-5][0-9]$')
  AND nav_date BETWEEN '2025-12-12' AND '2026-06-09';

INSERT INTO fund_nav (fund_id, nav_date, nav, accumulated_nav, daily_growth_rate)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 179
)
SELECT f.id,
       DATE_SUB('2026-06-09', INTERVAL (179 - seq.n) DAY),
       ROUND(f.latest_nav * (0.900000 + seq.n * 0.000560 + (f.risk_level * 0.001400) + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 7) * 0.000300), 6),
       ROUND(f.latest_nav * (0.900000 + seq.n * 0.000560 + (f.risk_level * 0.001400) + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 7) * 0.000300), 6),
       ROUND(0.0400 + MOD(seq.n + CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 9) * 0.0100 - CASE WHEN MOD(seq.n, 23) = 0 THEN 0.1200 ELSE 0 END, 4)
FROM fund f
JOIN seq
WHERE f.fund_code REGEXP '^F0000[0-5][0-9]$';

DELETE FROM fund_return
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-5][0-9]$')
  AND return_date = '2026-06-09';

INSERT INTO fund_return (
    fund_id, return_date, return_1w, return_1m, return_3m, return_6m, return_1y, return_3y, return_since_inception
)
SELECT f.id,
       '2026-06-09',
       ROUND(0.0015 * f.risk_level, 6),
       ROUND(0.0060 + 0.0040 * f.risk_level, 6),
       ROUND(0.0150 + 0.0100 * f.risk_level, 6),
       ROUND(0.0280 + 0.0140 * f.risk_level, 6),
       ROUND(0.0520 + 0.0220 * f.risk_level, 6),
       ROUND(0.1200 + 0.0360 * f.risk_level, 6),
       ROUND(0.0900 + 0.0400 * f.risk_level, 6)
FROM fund f
WHERE f.fund_code REGEXP '^F0000[0-5][0-9]$';

DELETE FROM fund_risk_metric
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-5][0-9]$')
  AND metric_date = '2026-06-09';

INSERT INTO fund_risk_metric (
    fund_id, metric_date, volatility, max_drawdown, sharpe_ratio, standard_deviation, downside_deviation, beta
)
SELECT f.id,
       '2026-06-09',
       ROUND(0.0300 + 0.0250 * f.risk_level, 6),
       ROUND(0.0120 + 0.0180 * f.risk_level, 6),
       ROUND(1.6500 - 0.1200 * f.risk_level, 6),
       ROUND(0.0180 + 0.0200 * f.risk_level, 6),
       ROUND(0.0100 + 0.0120 * f.risk_level, 6),
       ROUND(0.3000 + 0.1400 * f.risk_level, 6)
FROM fund f
WHERE f.fund_code REGEXP '^F0000[0-5][0-9]$';

DELETE FROM fund_holding
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-2][0-9]$');

INSERT INTO fund_holding (fund_id, report_date, holding_name, holding_code, holding_type, market_value, ratio)
SELECT f.id, '2026-06-09', h.holding_name, h.holding_code, h.holding_type, h.market_value, h.ratio
FROM fund f
JOIN (
    SELECT '贵州茅台' holding_name, '600519' holding_code, 'STOCK' holding_type, 18000000.000000 market_value, 0.080000 ratio UNION ALL
    SELECT '宁德时代', '300750', 'STOCK', 15000000.000000, 0.065000 UNION ALL
    SELECT '招商银行', '600036', 'STOCK', 13000000.000000, 0.055000 UNION ALL
    SELECT '国债活跃券', 'CGB202610', 'BOND', 22000000.000000, 0.120000 UNION ALL
    SELECT '同业存单组合', 'CD202606', 'BOND', 16000000.000000, 0.090000
) h
WHERE f.fund_code REGEXP '^F0000[0-2][0-9]$';

DELETE FROM fund_industry_allocation
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-2][0-9]$');

INSERT INTO fund_industry_allocation (fund_id, report_date, industry_name, ratio)
SELECT f.id, '2026-06-09', a.industry_name, a.ratio
FROM fund f
JOIN (
    SELECT '金融' industry_name, 0.180000 ratio UNION ALL
    SELECT '消费', 0.160000 UNION ALL
    SELECT '信息技术', 0.140000 UNION ALL
    SELECT '医药健康', 0.100000 UNION ALL
    SELECT '固定收益', 0.300000
) a
WHERE f.fund_code REGEXP '^F0000[0-2][0-9]$';

UPDATE portfolio_product SET product_code = 'RA2026000', product_name = '沪深300增强投顾组合', description = '以沪深300指数增强策略为核心，兼顾红利与稳健资产配置。' WHERE product_code = 'CSI300_ENHANCED_PRODUCT';
UPDATE portfolio_product SET product_code = 'RA2026001', product_name = '稳健增利精选组合', description = '以债券和低波红利为核心，适合追求稳健收益的客户。' WHERE product_code = 'DEMO_PORT_001';
UPDATE portfolio_product SET product_code = 'RA2026002', product_name = '均衡配置优选组合', description = '均衡配置指数、红利、固收和消费主题资产。' WHERE product_code = 'DEMO_PORT_002';
UPDATE portfolio_product SET product_code = 'RA2026003', product_name = '成长进取科技组合', description = '侧重科技成长与权益资产，适合较高风险承受能力客户。' WHERE product_code = 'DEMO_PORT_003';
UPDATE portfolio_product SET product_code = 'RA2026004', product_name = '低波动债券增强组合', description = '以短债、信用债和货币资产为主，追求较低波动。' WHERE product_code = 'DEMO_PORT_004';
UPDATE portfolio_product SET product_code = 'RA2026005', product_name = '红利价值长期组合', description = '聚焦红利、价值和核心宽基资产，适合长期配置。' WHERE product_code = 'DEMO_PORT_005';
UPDATE portfolio_product SET product_code = 'RA2026006', product_name = '全球视野进取组合', description = '覆盖海外、商品与高波动权益主题，适合进取型客户。' WHERE product_code = 'DEMO_PORT_006';
UPDATE portfolio_product SET product_code = 'RA2026007', product_name = '养老目标稳健组合', description = '围绕长期养老目标进行稳健多资产配置。' WHERE product_code = 'DEMO_STABLE_INCOME_PRODUCT';
UPDATE portfolio_product SET product_code = 'RA2026008', product_name = '现金管理增强组合', description = '以货币、短债和低波动固收资产构建流动性管理组合。' WHERE product_code = 'DEMO_BALANCED_GROWTH_PRODUCT';
UPDATE portfolio_product SET product_code = 'RA2026009', product_name = '科技创新优选组合', description = '关注科技创新和高端制造主题，适合长期成长配置。' WHERE product_code = 'DEMO_ACTIVE_EQUITY_PRODUCT';

INSERT INTO portfolio_product (
    product_code, product_name, strategy_id, risk_level, invest_period, product_type, description, status
) VALUES
    ('RA2026000', '沪深300增强投顾组合', @strategy_id, 'MEDIUM', 'LONG', 'FOF', '以沪深300指数增强策略为核心，兼顾红利与稳健资产配置。', 'LISTED'),
    ('RA2026001', '稳健增利精选组合', @strategy_id, 'MEDIUM_LOW', 'MID', 'FOF', '以债券和低波红利为核心，适合追求稳健收益的客户。', 'LISTED'),
    ('RA2026002', '均衡配置优选组合', @strategy_id, 'MEDIUM', 'LONG', 'FOF', '均衡配置指数、红利、固收和消费主题资产。', 'LISTED'),
    ('RA2026003', '成长进取科技组合', @strategy_id, 'MEDIUM_HIGH', 'LONG', 'FOF', '侧重科技成长与权益资产，适合较高风险承受能力客户。', 'LISTED'),
    ('RA2026004', '低波动债券增强组合', @strategy_id, 'LOW', 'MID', 'FOF', '以短债、信用债和货币资产为主，追求较低波动。', 'LISTED'),
    ('RA2026005', '红利价值长期组合', @strategy_id, 'MEDIUM', 'LONG', 'FOF', '聚焦红利、价值和核心宽基资产，适合长期配置。', 'LISTED'),
    ('RA2026006', '全球视野进取组合', @strategy_id, 'HIGH', 'LONG', 'FOF', '覆盖海外、商品与高波动权益主题，适合进取型客户。', 'LISTED'),
    ('RA2026007', '养老目标稳健组合', @strategy_id, 'MEDIUM_LOW', 'LONG', 'FOF', '围绕长期养老目标进行稳健多资产配置。', 'LISTED'),
    ('RA2026008', '现金管理增强组合', @strategy_id, 'LOW', 'SHORT', 'FOF', '以货币、短债和低波动固收资产构建流动性管理组合。', 'LISTED'),
    ('RA2026009', '科技创新优选组合', @strategy_id, 'HIGH', 'LONG', 'FOF', '关注科技创新和高端制造主题，适合长期成长配置。', 'LISTED'),
    ('RA2026010', '核心资产均衡组合', @strategy_id, 'MEDIUM', 'LONG', 'FOF', '围绕核心宽基、红利、债券和现金管理进行均衡配置。', 'LISTED')
ON DUPLICATE KEY UPDATE
    product_name = VALUES(product_name),
    strategy_id = VALUES(strategy_id),
    risk_level = VALUES(risk_level),
    invest_period = VALUES(invest_period),
    product_type = VALUES(product_type),
    description = VALUES(description),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM portfolio_holding
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code LIKE 'RA2026%');

INSERT INTO portfolio_holding (product_id, fund_id, target_weight, min_weight, max_weight, sort_no)
SELECT p.id, f.id, h.target_weight, GREATEST(h.target_weight - 0.100000, 0), LEAST(h.target_weight + 0.100000, 1), h.sort_no
FROM portfolio_product p
JOIN (
    SELECT 'RA2026000' product_code, 'F000001' fund_code, 0.300000 target_weight, 1 sort_no UNION ALL
    SELECT 'RA2026000', 'F000003', 0.250000, 2 UNION ALL
    SELECT 'RA2026000', 'F000012', 0.250000, 3 UNION ALL
    SELECT 'RA2026000', 'F000004', 0.200000, 4 UNION ALL
    SELECT 'RA2026001', 'F000004', 0.350000, 1 UNION ALL
    SELECT 'RA2026001', 'F000008', 0.300000, 2 UNION ALL
    SELECT 'RA2026001', 'F000003', 0.200000, 3 UNION ALL
    SELECT 'RA2026001', 'F000011', 0.150000, 4 UNION ALL
    SELECT 'RA2026002', 'F000001', 0.250000, 1 UNION ALL
    SELECT 'RA2026002', 'F000003', 0.250000, 2 UNION ALL
    SELECT 'RA2026002', 'F000010', 0.250000, 3 UNION ALL
    SELECT 'RA2026002', 'F000004', 0.250000, 4 UNION ALL
    SELECT 'RA2026003', 'F000002', 0.250000, 1 UNION ALL
    SELECT 'RA2026003', 'F000007', 0.250000, 2 UNION ALL
    SELECT 'RA2026003', 'F000013', 0.250000, 3 UNION ALL
    SELECT 'RA2026003', 'F000015', 0.250000, 4 UNION ALL
    SELECT 'RA2026004', 'F000008', 0.400000, 1 UNION ALL
    SELECT 'RA2026004', 'F000018', 0.300000, 2 UNION ALL
    SELECT 'RA2026004', 'F000011', 0.300000, 3 UNION ALL
    SELECT 'RA2026005', 'F000003', 0.300000, 1 UNION ALL
    SELECT 'RA2026005', 'F000014', 0.250000, 2 UNION ALL
    SELECT 'RA2026005', 'F000010', 0.250000, 3 UNION ALL
    SELECT 'RA2026005', 'F000019', 0.200000, 4 UNION ALL
    SELECT 'RA2026006', 'F000006', 0.350000, 1 UNION ALL
    SELECT 'RA2026006', 'F000016', 0.250000, 2 UNION ALL
    SELECT 'RA2026006', 'F000020', 0.250000, 3 UNION ALL
    SELECT 'RA2026006', 'F000005', 0.150000, 4 UNION ALL
    SELECT 'RA2026007', 'F000043', 0.350000, 1 UNION ALL
    SELECT 'RA2026007', 'F000031', 0.250000, 2 UNION ALL
    SELECT 'RA2026007', 'F000025', 0.250000, 3 UNION ALL
    SELECT 'RA2026007', 'F000033', 0.150000, 4 UNION ALL
    SELECT 'RA2026008', 'F000011', 0.400000, 1 UNION ALL
    SELECT 'RA2026008', 'F000037', 0.300000, 2 UNION ALL
    SELECT 'RA2026008', 'F000046', 0.300000, 3 UNION ALL
    SELECT 'RA2026009', 'F000036', 0.300000, 1 UNION ALL
    SELECT 'RA2026009', 'F000045', 0.250000, 2 UNION ALL
    SELECT 'RA2026009', 'F000049', 0.250000, 3 UNION ALL
    SELECT 'RA2026009', 'F000029', 0.200000, 4 UNION ALL
    SELECT 'RA2026010', 'F000050', 0.250000, 1 UNION ALL
    SELECT 'RA2026010', 'F000012', 0.250000, 2 UNION ALL
    SELECT 'RA2026010', 'F000026', 0.250000, 3 UNION ALL
    SELECT 'RA2026010', 'F000033', 0.250000, 4
) h ON h.product_code = p.product_code
JOIN fund f ON f.fund_code = h.fund_code;

INSERT INTO portfolio_product_rule (
    product_id, min_buy_amount, min_append_amount, min_redeem_amount, lock_period_days, fee_rule, redeem_rule, status
)
SELECT p.id,
       CASE WHEN p.risk_level = 'LOW' THEN 500.000000 ELSE 1000.000000 END,
       500.000000,
       500.000000,
       CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 30 ELSE 7 END,
       '申购费率按组合风险等级分层展示，费用以页面交易确认结果为准。',
       '赎回预计 T+2 至 T+3 确认，实际到账以交易处理结果为准。',
       'ACTIVE'
FROM portfolio_product p
WHERE p.product_code LIKE 'RA2026%'
ON DUPLICATE KEY UPDATE
    min_buy_amount = VALUES(min_buy_amount),
    min_append_amount = VALUES(min_append_amount),
    min_redeem_amount = VALUES(min_redeem_amount),
    lock_period_days = VALUES(lock_period_days),
    fee_rule = VALUES(fee_rule),
    redeem_rule = VALUES(redeem_rule),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM product_performance
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code LIKE 'RA2026%')
  AND performance_date BETWEEN '2026-02-10' AND '2026-06-09';

INSERT INTO product_performance (product_id, performance_date, nav, daily_return, cumulative_return)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 119
)
SELECT p.id,
       DATE_SUB('2026-06-09', INTERVAL (119 - seq.n) DAY),
       ROUND(1.000000 + seq.n * 0.000850 - CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 0.018000 ELSE 0.006000 END * (MOD(seq.n, 17) = 0), 6),
       ROUND(0.000850 - CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') AND MOD(seq.n, 17) = 0 THEN 0.010000 ELSE 0 END, 6),
       ROUND(seq.n * 0.000850 - CASE WHEN p.risk_level IN ('HIGH','MEDIUM_HIGH') THEN 0.018000 ELSE 0.006000 END * FLOOR(seq.n / 17), 6)
FROM portfolio_product p
JOIN seq
WHERE p.product_code LIKE 'RA2026%';

DELETE FROM portfolio_product_disclosure
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code LIKE 'RA2026%');

INSERT INTO portfolio_product_disclosure (product_id, title, disclosure_type, content, file_url, publish_time, status)
SELECT p.id, CONCAT(p.product_name, '月度运作报告'), 'MONTHLY_REPORT',
       CONCAT(p.product_name, '本月组合保持既定风险预算，成分基金权重处于目标区间，整体运行平稳。'),
       NULL, '2026-06-09 10:00:00', 'PUBLISHED'
FROM portfolio_product p
WHERE p.product_code LIKE 'RA2026%';

INSERT INTO portfolio_product_disclosure (product_id, title, disclosure_type, content, file_url, publish_time, status)
SELECT p.id, CONCAT(p.product_name, '组合调仓说明'), 'ANNOUNCEMENT',
       CONCAT(p.product_name, '根据市场波动和风险预算完成权重复核，当前配置继续符合产品策略。'),
       NULL, '2026-06-09 15:00:00', 'PUBLISHED'
FROM portfolio_product p
WHERE p.product_code LIKE 'RA2026%';

DELETE FROM product_approval
WHERE product_id IN (SELECT id FROM portfolio_product WHERE product_code LIKE 'RA2026%');

INSERT INTO product_approval (product_id, approval_type, status, submitter_id, approver_id, opinion, submitted_at, approved_at)
SELECT p.id, 'LISTING', 'APPROVED', NULL, NULL, '已完成组合上架审核。',
       '2026-06-09 09:00:00', '2026-06-09 09:30:00'
FROM portfolio_product p
WHERE p.product_code IN ('RA2026000','RA2026001','RA2026002','RA2026003','RA2026004','RA2026005','RA2026006','RA2026007');

UPDATE customer
SET customer_no = 'CUST20260001',
    customer_name = '张明远',
    mobile = '13900000021',
    email = 'zhangmingyuan@example.com',
    gender = 'MALE',
    age = 36,
    region = '上海',
    risk_level = 'MEDIUM',
    status = 'ACTIVE'
WHERE customer_no = 'CUST_DEMO_CLIENT' OR customer_name = '演示客户';

INSERT INTO customer (
    customer_no, customer_name, mobile, email, gender, age, region, risk_level, status
) VALUES (
    'CUST20260001',
    '张明远',
    '13900000021',
    'zhangmingyuan@example.com',
    'MALE',
    36,
    '上海',
    'MEDIUM',
    'ACTIVE'
)
ON DUPLICATE KEY UPDATE
    customer_name = VALUES(customer_name),
    mobile = VALUES(mobile),
    email = VALUES(email),
    gender = VALUES(gender),
    age = VALUES(age),
    region = VALUES(region),
    risk_level = VALUES(risk_level),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @client_customer_id = (SELECT id FROM customer WHERE customer_no = 'CUST20260001' LIMIT 1);
SET @client_product_id = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026002' LIMIT 1);
SET @client_product_low_id = (SELECT id FROM portfolio_product WHERE product_code = 'RA2026001' LIMIT 1);

UPDATE wealth_account
SET account_no = 'WA20260001',
    customer_no = 'CUST20260001',
    customer_name = '张明远',
    customer_id = @client_customer_id,
    product_id = @client_product_id,
    status = 'ACTIVE',
    available_cash = 20000.000000,
    frozen_amount = 0.000000,
    total_asset = 152500.000000
WHERE account_no = 'WA_DEMO_CLIENT_001' OR customer_no = 'CUST_DEMO_CLIENT';

INSERT INTO wealth_account (
    customer_id, account_no, customer_no, customer_name, product_id, status,
    available_cash, frozen_amount, total_asset
) VALUES (
    @client_customer_id,
    'WA20260001',
    'CUST20260001',
    '张明远',
    @client_product_id,
    'ACTIVE',
    20000.000000,
    0.000000,
    152500.000000
)
ON DUPLICATE KEY UPDATE
    customer_id = VALUES(customer_id),
    customer_no = VALUES(customer_no),
    customer_name = VALUES(customer_name),
    product_id = VALUES(product_id),
    status = VALUES(status),
    available_cash = VALUES(available_cash),
    frozen_amount = VALUES(frozen_amount),
    total_asset = VALUES(total_asset),
    updated_at = CURRENT_TIMESTAMP;

SET @client_account_id = (SELECT id FROM wealth_account WHERE account_no = 'WA20260001' LIMIT 1);

INSERT INTO customer_risk_assessment (
    customer_id, batch_no, total_score, risk_level, assess_time, expire_time, status
) VALUES (
    @client_customer_id,
    'RISK202606110001',
    68.000000,
    'MEDIUM',
    '2026-06-09 11:00:00',
    '2027-06-09 11:00:00',
    'VALID'
)
ON DUPLICATE KEY UPDATE
    customer_id = VALUES(customer_id),
    total_score = VALUES(total_score),
    risk_level = VALUES(risk_level),
    assess_time = VALUES(assess_time),
    expire_time = VALUES(expire_time),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM suitability_check
WHERE customer_id = @client_customer_id;

INSERT INTO suitability_check (
    customer_id, product_id, customer_risk_level, product_risk_level, check_result,
    mismatch_reason, confirm_required, customer_confirmed, checked_at
) VALUES
    (@client_customer_id, @client_product_id, 'MEDIUM', 'MEDIUM', 'PASS', '客户风险等级与均衡配置优选组合匹配。', 0, 1, '2026-06-09 11:05:00'),
    (@client_customer_id, @client_product_low_id, 'MEDIUM', 'MEDIUM_LOW', 'PASS', '客户风险等级覆盖稳健增利精选组合。', 0, 1, '2026-06-09 11:06:00');

INSERT INTO agreement_template (template_code, template_name, template_content, version, status)
VALUES (
    'AGR_INVESTMENT_SERVICE',
    '投顾组合服务协议',
    '客户确认已阅读投顾组合服务协议、风险提示书和隐私政策，并理解投资有风险。',
    'v1',
    'ACTIVE'
)
ON DUPLICATE KEY UPDATE
    template_name = VALUES(template_name),
    template_content = VALUES(template_content),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @template_id = (
    SELECT id FROM agreement_template
    WHERE template_code = 'AGR_INVESTMENT_SERVICE' AND version = 'v1'
    LIMIT 1
);

UPDATE investment_agreement
SET agreement_no = 'AGR202606110001',
    customer_id = @client_customer_id,
    product_id = @client_product_id,
    template_id = @template_id,
    status = 'SIGNED',
    signed_at = '2026-06-09 11:10:00',
    remark = '客户已签署投顾组合服务协议。'
WHERE agreement_no = 'DEMO_AGR_CLIENT_001';

INSERT INTO investment_agreement (
    agreement_no, customer_id, product_id, template_id, status, signed_at, remark
) VALUES (
    'AGR202606110001',
    @client_customer_id,
    @client_product_id,
    @template_id,
    'SIGNED',
    '2026-06-09 11:10:00',
    '客户已签署投顾组合服务协议。'
)
ON DUPLICATE KEY UPDATE
    customer_id = VALUES(customer_id),
    product_id = VALUES(product_id),
    template_id = VALUES(template_id),
    status = VALUES(status),
    signed_at = VALUES(signed_at),
    remark = VALUES(remark),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM account_position WHERE wealth_account_id = @client_account_id;

INSERT INTO account_position (wealth_account_id, fund_id, share_amount, market_value, cost_amount)
SELECT @client_account_id, f.id, p.share_amount, p.market_value, p.cost_amount
FROM fund f
JOIN (
    SELECT 'F000001' fund_code, 30000.000000 share_amount, 36500.000000 market_value, 35000.000000 cost_amount UNION ALL
    SELECT 'F000003', 26000.000000, 31800.000000, 30000.000000 UNION ALL
    SELECT 'F000004', 36000.000000, 38200.000000, 37000.000000 UNION ALL
    SELECT 'F000010', 22000.000000, 26000.000000, 24500.000000
) p ON p.fund_code = f.fund_code;

DELETE FROM wealth_account_asset
WHERE account_id = @client_account_id
  AND asset_date BETWEEN '2026-04-11' AND '2026-06-09';

INSERT INTO wealth_account_asset (
    account_id, asset_date, total_asset, available_amount, frozen_amount,
    market_value, accumulated_income, daily_income
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 59
)
SELECT @client_account_id,
       DATE_SUB('2026-06-09', INTERVAL (59 - seq.n) DAY),
       141500.000000 + seq.n * 185.000000 + MOD(seq.n, 5) * 95.000000,
       20000.000000,
       0.000000,
       121500.000000 + seq.n * 185.000000 + MOD(seq.n, 5) * 95.000000,
       1900.000000 + seq.n * 118.000000 + MOD(seq.n, 4) * 35.000000,
       86.000000 + MOD(seq.n, 6) * 27.000000
FROM seq;

DELETE FROM income_detail
WHERE account_id = @client_account_id
  AND income_date BETWEEN '2026-04-11' AND '2026-06-09';

INSERT INTO income_detail (
    account_id, product_id, fund_id, income_date, income_type, income_amount, accumulated_income
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 59
)
SELECT @client_account_id,
       @client_product_id,
       NULL,
       DATE_SUB('2026-06-09', INTERVAL (59 - seq.n) DAY),
       'DAILY',
       86.000000 + MOD(seq.n, 6) * 27.000000,
       1900.000000 + seq.n * 118.000000 + MOD(seq.n, 4) * 35.000000
FROM seq;

DELETE FROM fee_detail
WHERE account_id = @client_account_id
  AND fee_date BETWEEN '2026-05-01' AND '2026-06-09';

INSERT INTO fee_detail (
    account_id, product_id, fee_type, fee_amount, fee_date, fee_rate, remark
) VALUES
    (@client_account_id, @client_product_id, 'SERVICE_FEE', 18.600000, '2026-05-15', 0.000300, '投顾服务费扣收'),
    (@client_account_id, @client_product_id, 'TRADE_FEE', 12.800000, '2026-05-20', 0.000200, '组合交易费用扣收'),
    (@client_account_id, @client_product_id, 'SERVICE_FEE', 20.500000, '2026-05-25', 0.000300, '投顾服务费扣收'),
    (@client_account_id, @client_product_id, 'TRADE_FEE', 10.200000, '2026-05-30', 0.000200, '组合交易费用扣收'),
    (@client_account_id, @client_product_id, 'SERVICE_FEE', 21.300000, '2026-06-05', 0.000300, '投顾服务费扣收'),
    (@client_account_id, @client_product_id, 'TRADE_FEE', 11.600000, '2026-06-09', 0.000200, '组合交易费用扣收');

DELETE FROM delivery_order
WHERE delivery_no REGEXP '^DL20260611[0-9]{4}$';

DELETE d
FROM delivery_order d
JOIN trade_order_item i ON d.order_item_id = i.id
JOIN trade_order o ON i.order_id = o.id
WHERE o.order_no REGEXP '^TO20260611[0-9]{4}$';

DELETE FROM trade_order_item
WHERE order_id IN (
    SELECT id FROM trade_order
    WHERE order_no REGEXP '^TO20260611[0-9]{4}$'
);

DELETE FROM trade_order
WHERE order_no REGEXP '^TO20260611[0-9]{4}$';

INSERT INTO trade_order (
    order_no, task_id, product_id, wealth_account_id, order_type, status, reject_reason, submitted_at
) VALUES
    ('TO202606110001', NULL, @client_product_id, @client_account_id, 'BUY', 'CONFIRMED', NULL, '2026-05-20 10:15:00'),
    ('TO202606110002', NULL, @client_product_low_id, @client_account_id, 'BUY', 'CONFIRMED', NULL, '2026-05-22 10:10:00'),
    ('TO202606110003', NULL, @client_product_id, @client_account_id, 'REDEEM', 'CONFIRMED', NULL, '2026-05-26 15:00:00'),
    ('TO202606110004', NULL, @client_product_id, @client_account_id, 'REBALANCE', 'SUCCESS', NULL, '2026-05-28 09:00:00'),
    ('TO202606110005', NULL, @client_product_id, @client_account_id, 'DIVIDEND', 'SUCCESS', NULL, '2026-05-30 14:20:00'),
    ('TO202606110006', NULL, @client_product_id, @client_account_id, 'FEE', 'SUCCESS', NULL, '2026-06-01 15:30:00'),
    ('TO202606110007', NULL, @client_product_id, @client_account_id, 'BUY', 'CONFIRMED', NULL, '2026-06-02 10:30:00'),
    ('TO202606110008', NULL, @client_product_low_id, @client_account_id, 'BUY', 'CONFIRMED', NULL, '2026-06-03 10:40:00'),
    ('TO202606110009', NULL, @client_product_id, @client_account_id, 'REDEEM', 'CONFIRMED', NULL, '2026-06-04 14:20:00'),
    ('TO202606110010', NULL, @client_product_id, @client_account_id, 'REBALANCE', 'SUCCESS', NULL, '2026-06-05 09:30:00'),
    ('TO202606110011', NULL, @client_product_id, @client_account_id, 'DIVIDEND', 'SUCCESS', NULL, '2026-06-07 11:20:00'),
    ('TO202606110012', NULL, @client_product_id, @client_account_id, 'BUY', 'SUBMITTED', NULL, '2026-06-09 10:00:00');

INSERT INTO trade_order_item (
    order_id, fund_id, direction, amount, share_amount, status
)
SELECT o.id, f.id, i.direction, i.amount, i.share_amount, i.status
FROM trade_order o
JOIN (
    SELECT 'TO202606110001' order_no, 'F000001' fund_code, 'BUY' direction, 18000.000000 amount, 15177.000000 share_amount, 'CONFIRMED' status UNION ALL
    SELECT 'TO202606110001', 'F000003', 'BUY', 16000.000000, 14184.000000, 'CONFIRMED' UNION ALL
    SELECT 'TO202606110002', 'F000004', 'BUY', 12000.000000, 11194.000000, 'CONFIRMED' UNION ALL
    SELECT 'TO202606110003', 'F000003', 'SELL', 5000.000000, 4432.000000, 'CONFIRMED' UNION ALL
    SELECT 'TO202606110004', 'F000010', 'BUY', 10000.000000, 8666.000000, 'SUCCESS' UNION ALL
    SELECT 'TO202606110007', 'F000012', 'BUY', 9000.000000, 8115.000000, 'CONFIRMED' UNION ALL
    SELECT 'TO202606110008', 'F000008', 'BUY', 8000.000000, 7685.000000, 'CONFIRMED' UNION ALL
    SELECT 'TO202606110009', 'F000001', 'SELL', 3000.000000, 2529.000000, 'CONFIRMED' UNION ALL
    SELECT 'TO202606110010', 'F000004', 'BUY', 7000.000000, 6529.000000, 'SUCCESS' UNION ALL
    SELECT 'TO202606110012', 'F000010', 'BUY', 5000.000000, 4332.000000, 'CREATED'
) i ON i.order_no = o.order_no
JOIN fund f ON f.fund_code = i.fund_code;

INSERT INTO delivery_order (
    delivery_no, order_id, order_item_id, wealth_account_id, fund_id, direction,
    confirmed_amount, confirmed_share, result, error_code, error_reason, confirmed_at
)
SELECT CONCAT('DL20260611', LPAD(ROW_NUMBER() OVER (ORDER BY i.id), 4, '0')),
       i.order_id,
       i.id,
       @client_account_id,
       i.fund_id,
       i.direction,
       i.amount,
       i.share_amount,
       CASE WHEN i.status = 'CREATED' THEN 'PENDING' ELSE 'SUCCESS' END,
       NULL,
       NULL,
       '2026-06-09 16:00:00'
FROM trade_order_item i
JOIN trade_order o ON o.id = i.order_id
WHERE o.order_no REGEXP '^TO20260611[0-9]{4}$';

DELETE FROM transaction_flow
WHERE account_id = @client_account_id
  AND (flow_no REGEXP '^CF20260611[0-9]{4}$' OR flow_no LIKE 'DEMO\_FLOW\_CLIENT\_%');

INSERT INTO transaction_flow (
    account_id, customer_id, product_id, flow_no, flow_type, amount,
    before_amount, after_amount, status, flow_time, remark
) VALUES
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110001', 'OPEN_ACCOUNT', 150000.000000, 0.000000, 150000.000000, 'SUCCESS', '2026-05-15 09:30:00', '开户入金'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110002', 'BUY_APPLY', -50000.000000, 150000.000000, 100000.000000, 'SUCCESS', '2026-05-20 10:15:00', '买入均衡配置优选组合'),
    (@client_account_id, @client_customer_id, @client_product_low_id, 'CF202606110003', 'BUY_APPLY', -30000.000000, 100000.000000, 70000.000000, 'SUCCESS', '2026-05-22 10:10:00', '买入稳健增利精选组合'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110004', 'BUY_CONFIRM', -50000.000000, 70000.000000, 70000.000000, 'SUCCESS', '2026-05-23 14:20:00', '买入确认完成'),
    (@client_account_id, @client_customer_id, @client_product_low_id, 'CF202606110005', 'BUY_CONFIRM', -30000.000000, 70000.000000, 70000.000000, 'SUCCESS', '2026-05-24 14:20:00', '稳健组合买入确认完成'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110006', 'DIVIDEND', 320.500000, 70000.000000, 70320.500000, 'SUCCESS', '2026-05-30 09:20:00', '红利到账'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110007', 'FEE', -18.600000, 70320.500000, 70301.900000, 'SUCCESS', '2026-06-01 15:30:00', '投顾服务费扣收'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110008', 'REDEEM_APPLY', 5000.000000, 70301.900000, 75301.900000, 'SUCCESS', '2026-06-02 15:00:00', '部分赎回申请'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110009', 'REDEEM_CONFIRM', 5000.000000, 75301.900000, 75301.900000, 'SUCCESS', '2026-06-03 11:00:00', '部分赎回确认'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110010', 'DIVIDEND', 185.200000, 75301.900000, 75487.100000, 'SUCCESS', '2026-06-04 14:20:00', '组合现金分红到账'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110011', 'BUY_APPLY', -9000.000000, 75487.100000, 66487.100000, 'SUCCESS', '2026-06-05 10:30:00', '追加买入核心资产'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110012', 'BUY_CONFIRM', -9000.000000, 66487.100000, 66487.100000, 'SUCCESS', '2026-06-06 14:20:00', '追加买入确认'),
    (@client_account_id, @client_customer_id, @client_product_low_id, 'CF202606110013', 'BUY_APPLY', -8000.000000, 66487.100000, 58487.100000, 'SUCCESS', '2026-06-06 10:40:00', '增配稳健资产'),
    (@client_account_id, @client_customer_id, @client_product_low_id, 'CF202606110014', 'BUY_CONFIRM', -8000.000000, 58487.100000, 58487.100000, 'SUCCESS', '2026-06-07 14:20:00', '稳健资产确认'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110015', 'REDEEM_APPLY', 3000.000000, 58487.100000, 61487.100000, 'SUCCESS', '2026-06-07 15:00:00', '小额赎回申请'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110016', 'REDEEM_CONFIRM', 3000.000000, 61487.100000, 61487.100000, 'SUCCESS', '2026-06-08 11:00:00', '小额赎回确认'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110017', 'FEE', -21.300000, 61487.100000, 61465.800000, 'SUCCESS', '2026-06-08 15:30:00', '投顾服务费扣收'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110018', 'DIVIDEND', 196.400000, 61465.800000, 61662.200000, 'SUCCESS', '2026-06-09 09:20:00', '现金分红到账'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110019', 'BUY_APPLY', -5000.000000, 61662.200000, 56662.200000, 'SUCCESS', '2026-06-09 10:00:00', '定投买入申请'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110020', 'INTEREST', 28.600000, 56662.200000, 56690.800000, 'SUCCESS', '2026-06-09 16:00:00', '现金利息入账');

UPDATE portfolio_product_disclosure
SET title = REPLACE(REPLACE(REPLACE(title, 'DEMO_', ''), 'E2E_', ''), 'TEST_', ''),
    content = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(content, 'DEMO：', ''), 'DEMO:', ''), 'E2E', ''), 'Playwright', ''), 'portfolio product', '组合产品')
WHERE title LIKE '%DEMO%' OR title LIKE '%E2E%' OR title LIKE '%TEST%' OR content LIKE '%DEMO%' OR content LIKE '%E2E%' OR content LIKE '%Playwright%' OR LOWER(content) LIKE '%portfolio product%';

UPDATE product_approval
SET opinion = REPLACE(REPLACE(REPLACE(REPLACE(opinion, 'DEMO：', ''), 'DEMO:', ''), 'E2E', ''), 'Playwright', '')
WHERE opinion LIKE '%DEMO%' OR opinion LIKE '%E2E%' OR opinion LIKE '%Playwright%';
