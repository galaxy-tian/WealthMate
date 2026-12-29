SET NAMES utf8mb4;

INSERT INTO fund_company (company_code, company_name, company_short_name, establish_date, manage_scale, description, status)
VALUES
    ('FC0001', '华夏基金管理有限公司', '华夏基金', '1998-04-09', 12680.00, '覆盖指数、权益、固收和多资产配置产品。', 1),
    ('FC0002', '易方达基金管理有限公司', '易方达基金', '2001-04-17', 15420.00, '长期深耕主动权益、指数和稳健配置业务。', 1),
    ('FC0003', '南方基金管理股份有限公司', '南方基金', '1998-03-06', 11860.00, '产品线覆盖宽基指数、固收和养老目标基金。', 1),
    ('FC0004', '博时基金管理有限公司', '博时基金', '1998-07-13', 10920.00, '以固收、指数和多资产配置见长。', 1),
    ('FC0005', '招商基金管理有限公司', '招商基金', '2002-12-27', 8200.00, '在消费、红利和多资产配置领域积累深厚。', 1),
    ('FC0006', '广发基金管理有限公司', '广发基金', '2003-08-05', 9700.00, '布局权益、债券、海外和量化增强产品。', 1),
    ('FC0007', '富国基金管理有限公司', '富国基金', '1999-04-13', 9300.00, '主动权益与指数增强产品线完善。', 1),
    ('FC0008', '鹏华基金管理有限公司', '鹏华基金', '1998-12-22', 7800.00, '固收、指数和行业主题产品覆盖充分。', 1),
    ('FC0009', '汇添富基金管理股份有限公司', '汇添富基金', '2005-02-03', 9100.00, '权益研究和行业精选产品经验丰富。', 1),
    ('FC0010', '工银瑞信基金管理有限公司', '工银瑞信基金', '2005-06-21', 8800.00, '银行系基金公司，稳健配置和固收产品突出。', 1),
    ('FC0011', '嘉实基金管理有限公司', '嘉实基金', '1999-03-25', 9900.00, '覆盖指数、主动权益和全球配置业务。', 1),
    ('FC0012', '景顺长城基金管理有限公司', '景顺长城基金', '2003-06-12', 7600.00, '成长风格和量化投资能力较强。', 1),
    ('FC0013', '银华基金管理股份有限公司', '银华基金', '2001-05-28', 6900.00, '红利、固收和指数产品布局均衡。', 1),
    ('FC0014', '中欧基金管理有限公司', '中欧基金', '2006-07-19', 7200.00, '主动权益和长期配置产品特色鲜明。', 1),
    ('FC0015', '平安基金管理有限公司', '平安基金', '2011-01-07', 5800.00, '短债、货币和多资产配置产品覆盖完善。', 1)
ON DUPLICATE KEY UPDATE
    company_name = VALUES(company_name),
    company_short_name = VALUES(company_short_name),
    establish_date = VALUES(establish_date),
    manage_scale = VALUES(manage_scale),
    description = VALUES(description),
    status = 1,
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_manager (manager_code, manager_name, education, profile, qualification_date, introduction, status)
VALUES
    ('FM0001', '张明远', '金融工程硕士', '长期负责指数增强与量化策略研究。', '2014-03-01', '专注宽基指数增强、红利策略和组合风险控制。', 1),
    ('FM0002', '李思涵', '经济学硕士', '专注多资产配置与稳健收益组合管理。', '2015-06-12', '擅长资产配置框架和稳健收益产品管理。', 1),
    ('FM0003', '王嘉宁', '金融学硕士', '擅长权益行业轮动与成长风格配置。', '2016-01-18', '重点覆盖科技、消费和高端制造方向。', 1),
    ('FM0004', '赵雨辰', '统计学硕士', '负责固收、短债与现金管理策略。', '2013-09-20', '长期管理低波动和现金管理类产品。', 1),
    ('FM0005', '陈知远', '金融数学硕士', '负责海外资产与商品配置研究。', '2017-05-10', '关注全球市场、商品和跨境配置机会。', 1),
    ('FM0006', '周若琳', '管理学硕士', '聚焦红利价值和低估值资产研究。', '2014-11-08', '以稳定现金流和估值安全边际为核心。', 1),
    ('FM0007', '林浩然', '金融学硕士', '负责成长股组合与产业趋势研究。', '2016-07-15', '擅长科技创新、医药健康和消费升级方向。', 1),
    ('FM0008', '何雨桐', '经济学硕士', '负责信用债与利率债组合管理。', '2012-08-24', '重视信用风险识别和组合久期管理。', 1),
    ('FM0009', '郭子明', '金融工程硕士', '专注指数产品和行业主题指数研究。', '2018-02-26', '擅长宽基、行业和策略指数产品管理。', 1),
    ('FM0010', '孙嘉禾', '应用数学硕士', '负责量化选股和风险模型建设。', '2019-04-11', '以多因子模型和组合优化为主要研究方向。', 1),
    ('FM0011', '许安琪', '金融学硕士', '负责消费和医药主题基金研究。', '2016-10-19', '关注企业盈利质量和长期竞争优势。', 1),
    ('FM0012', '沈清源', '经济学硕士', '负责混合型基金与资产配置研究。', '2015-12-03', '在股债配置和回撤控制方面经验丰富。', 1),
    ('FM0013', '程一鸣', '金融工程硕士', '负责ETF和指数增强策略。', '2018-06-30', '重视跟踪误差、交易成本和指数特征研究。', 1),
    ('FM0014', '唐语薇', '会计学硕士', '负责价值风格和红利策略产品。', '2014-02-14', '长期跟踪分红稳定和现金流充裕企业。', 1),
    ('FM0015', '姜承泽', '金融学硕士', '负责债券增强和固收加策略。', '2013-05-28', '擅长利率周期判断和信用资产筛选。', 1),
    ('FM0016', '陆星辰', '统计学硕士', '负责低波动策略和绝对收益研究。', '2017-09-06', '注重波动控制、分散配置和风险预算。', 1),
    ('FM0017', '傅嘉言', '经济学硕士', '负责新能源和高端制造主题研究。', '2018-11-22', '关注产业景气变化和成长质量。', 1),
    ('FM0018', '叶清扬', '金融数学硕士', '负责全球资产配置和QDII产品。', '2016-04-09', '覆盖美股、港股和商品配置研究。', 1),
    ('FM0019', '韩若溪', '金融学硕士', '负责均衡成长和行业比较研究。', '2015-08-17', '兼顾基本面质量、估值和景气度。', 1),
    ('FM0020', '邱景行', '管理学硕士', '负责养老目标和FOF组合研究。', '2014-12-12', '擅长基金筛选、资产配置和组合跟踪。', 1),
    ('FM0021', '苏念初', '金融工程硕士', '负责量化红利和低波动策略。', '2019-03-21', '强调因子稳定性和组合可解释性。', 1),
    ('FM0022', '梁书航', '经济学硕士', '负责短债、货币和现金管理产品。', '2012-07-02', '重视流动性管理和收益稳定性。', 1),
    ('FM0023', '汪以宁', '金融学硕士', '负责科技成长和主题基金研究。', '2018-01-26', '关注创新周期、研发强度和产业兑现。', 1),
    ('FM0024', '罗知夏', '应用统计硕士', '负责风险预算和组合优化。', '2017-10-13', '擅长组合回撤监控和风险归因。', 1),
    ('FM0025', '谢云舟', '金融学硕士', '负责多资产与稳健增值策略。', '2015-01-09', '长期跟踪股债商品相关性和配置窗口。', 1)
ON DUPLICATE KEY UPDATE
    manager_name = VALUES(manager_name),
    education = VALUES(education),
    profile = VALUES(profile),
    qualification_date = VALUES(qualification_date),
    introduction = VALUES(introduction),
    status = 1,
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_tag (tag_code, tag_name, tag_type)
VALUES
    ('TAG001', '低波动', '风险标签'),
    ('TAG002', '高夏普', '收益标签'),
    ('TAG003', '红利价值', '风格标签'),
    ('TAG004', '科技成长', '行业标签'),
    ('TAG005', '固收增强', '收益标签'),
    ('TAG006', '均衡配置', '风格标签'),
    ('TAG007', '消费主题', '行业标签'),
    ('TAG008', '医疗健康', '行业标签'),
    ('TAG009', '宽基指数', '风格标签'),
    ('TAG010', '短债稳健', '风险标签'),
    ('TAG011', '长期优选', '收益标签'),
    ('TAG012', '回撤控制', '风险标签'),
    ('TAG013', '海外配置', '风格标签'),
    ('TAG014', '商品配置', '风格标签'),
    ('TAG015', '养老目标', '风格标签'),
    ('TAG016', '现金管理', '风险标签'),
    ('TAG017', '信用精选', '收益标签'),
    ('TAG018', '利率债', '行业标签'),
    ('TAG019', '高端制造', '行业标签'),
    ('TAG020', '新能源', '行业标签'),
    ('TAG021', '量化增强', '风格标签'),
    ('TAG022', '价值蓝筹', '风格标签'),
    ('TAG023', '港股配置', '行业标签'),
    ('TAG024', '中证红利', '收益标签'),
    ('TAG025', '稳健收益', '收益标签'),
    ('TAG026', '成长精选', '风格标签'),
    ('TAG027', '分散配置', '风险标签'),
    ('TAG028', '波动管理', '风险标签'),
    ('TAG029', '行业轮动', '风格标签'),
    ('TAG030', '基金经理优选', '基金经理标签')
ON DUPLICATE KEY UPDATE
    tag_name = VALUES(tag_name),
    tag_type = VALUES(tag_type),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund (fund_code, fund_name, fund_type, risk_level, company_id, inception_date, currency_type, latest_nav, status)
WITH RECURSIVE seq(n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 80
)
SELECT CONCAT('F', LPAD(seq.n, 6, '0')),
       CONCAT(
           CASE MOD(seq.n, 10)
               WHEN 0 THEN '稳健收益'
               WHEN 1 THEN '沪深300指数增强'
               WHEN 2 THEN '均衡成长'
               WHEN 3 THEN '短债增利'
               WHEN 4 THEN '科技创新'
               WHEN 5 THEN '红利价值'
               WHEN 6 THEN '全球配置'
               WHEN 7 THEN '养老目标稳健'
               WHEN 8 THEN '现金管理增强'
               ELSE '高端制造精选'
           END,
           '基金',
           LPAD(seq.n, 2, '0')
       ),
       CASE MOD(seq.n, 8)
           WHEN 0 THEN 'INDEX'
           WHEN 1 THEN 'MIXED'
           WHEN 2 THEN 'BOND'
           WHEN 3 THEN 'STOCK'
           WHEN 4 THEN 'MONEY'
           WHEN 5 THEN 'QDII'
           WHEN 6 THEN 'FOF'
           ELSE 'COMMODITY'
       END,
       CASE MOD(seq.n, 8)
           WHEN 2 THEN 2
           WHEN 4 THEN 1
           WHEN 6 THEN 3
           WHEN 0 THEN 3
           WHEN 1 THEN 3
           WHEN 5 THEN 5
           WHEN 7 THEN 4
           ELSE 5
       END,
       fc.id,
       DATE_ADD('2021-01-04', INTERVAL seq.n * 7 DAY),
       'CNY',
       ROUND(1.000000 + seq.n * 0.002100 + MOD(seq.n, 9) * 0.006000, 6),
       1
FROM seq
JOIN fund_company fc ON fc.company_code = CONCAT('FC', LPAD(1 + MOD(seq.n - 1, 15), 4, '0'))
ON DUPLICATE KEY UPDATE
    fund_name = VALUES(fund_name),
    fund_type = VALUES(fund_type),
    risk_level = VALUES(risk_level),
    company_id = VALUES(company_id),
    inception_date = VALUES(inception_date),
    currency_type = VALUES(currency_type),
    latest_nav = VALUES(latest_nav),
    status = 1,
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_manager_rel (fund_id, manager_id, start_date, end_date, current_flag)
SELECT f.id,
       m.id,
       '2023-01-01 00:00:00',
       NULL,
       1
FROM fund f
JOIN fund_manager m ON m.manager_code = CONCAT('FM', LPAD(1 + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED) - 1, 25), 4, '0'))
WHERE f.fund_code REGEXP '^F0000[0-8][0-9]$'
ON DUPLICATE KEY UPDATE
    end_date = NULL,
    current_flag = 1,
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_tag_rel (fund_id, tag_id)
SELECT f.id, ft.id
FROM fund f
JOIN (
    SELECT 0 AS offset_no
    UNION ALL
    SELECT 7
) tag_slots
JOIN fund_tag ft ON ft.tag_code = CONCAT('TAG', LPAD(1 + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED) + tag_slots.offset_no - 1, 30), 3, '0'))
WHERE f.fund_code REGEXP '^F0000[0-8][0-9]$'
ON DUPLICATE KEY UPDATE
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM fund_nav
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-8][0-9]$')
  AND nav_date BETWEEN '2025-12-15' AND '2026-06-12';

INSERT INTO fund_nav (fund_id, nav_date, nav, accumulated_nav, daily_growth_rate)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 179
)
SELECT f.id,
       DATE_SUB('2026-06-12', INTERVAL (179 - seq.n) DAY),
       ROUND(f.latest_nav * (0.900000 + seq.n * 0.000560 + f.risk_level * 0.001200 + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 11) * 0.000180), 6),
       ROUND(f.latest_nav * (0.906000 + seq.n * 0.000610 + f.risk_level * 0.001250 + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 7) * 0.000220), 6),
       ROUND(0.0350 + MOD(seq.n + CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 9) * 0.0100 - CASE WHEN MOD(seq.n, 29) = 0 THEN 0.0900 ELSE 0 END, 4)
FROM fund f
JOIN seq
WHERE f.fund_code REGEXP '^F0000[0-8][0-9]$'
ON DUPLICATE KEY UPDATE
    nav = VALUES(nav),
    accumulated_nav = VALUES(accumulated_nav),
    daily_growth_rate = VALUES(daily_growth_rate),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_return (
    fund_id, return_date, return_1w, return_1m, return_3m, return_6m, return_1y, return_3y, return_since_inception
)
SELECT f.id,
       '2026-06-12',
       ROUND(0.0020 + 0.0012 * f.risk_level + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 3) * 0.0008, 6),
       ROUND(0.0075 + 0.0040 * f.risk_level + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 5) * 0.0010, 6),
       ROUND(0.0180 + 0.0090 * f.risk_level + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 4) * 0.0020, 6),
       ROUND(0.0350 + 0.0120 * f.risk_level + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 6) * 0.0030, 6),
       ROUND(0.0600 + 0.0200 * f.risk_level + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 7) * 0.0040, 6),
       ROUND(0.1300 + 0.0320 * f.risk_level + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 8) * 0.0060, 6),
       ROUND(0.1000 + 0.0350 * f.risk_level + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 9) * 0.0050, 6)
FROM fund f
WHERE f.fund_code REGEXP '^F0000[0-8][0-9]$'
ON DUPLICATE KEY UPDATE
    return_1w = VALUES(return_1w),
    return_1m = VALUES(return_1m),
    return_3m = VALUES(return_3m),
    return_6m = VALUES(return_6m),
    return_1y = VALUES(return_1y),
    return_3y = VALUES(return_3y),
    return_since_inception = VALUES(return_since_inception),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO fund_risk_metric (
    fund_id, metric_date, volatility, max_drawdown, sharpe_ratio, standard_deviation, downside_deviation, beta
)
SELECT f.id,
       '2026-06-12',
       ROUND(0.0260 + 0.0210 * f.risk_level, 6),
       ROUND(0.0120 + 0.0150 * f.risk_level, 6),
       ROUND(1.7600 - 0.1050 * f.risk_level + MOD(CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED), 5) * 0.0180, 6),
       ROUND(0.0180 + 0.0170 * f.risk_level, 6),
       ROUND(0.0100 + 0.0100 * f.risk_level, 6),
       ROUND(0.2800 + 0.1300 * f.risk_level, 6)
FROM fund f
WHERE f.fund_code REGEXP '^F0000[0-8][0-9]$'
ON DUPLICATE KEY UPDATE
    volatility = VALUES(volatility),
    max_drawdown = VALUES(max_drawdown),
    sharpe_ratio = VALUES(sharpe_ratio),
    standard_deviation = VALUES(standard_deviation),
    downside_deviation = VALUES(downside_deviation),
    beta = VALUES(beta),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM fund_holding
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-8][0-9]$')
  AND report_date = '2026-06-12';

INSERT INTO fund_holding (fund_id, report_date, holding_name, holding_code, holding_type, market_value, ratio)
SELECT f.id,
       '2026-06-12',
       h.holding_name,
       h.holding_code,
       h.holding_type,
       ROUND(h.market_value + CAST(SUBSTRING(f.fund_code, 2) AS UNSIGNED) * 12000, 6),
       h.ratio
FROM fund f
JOIN (
    SELECT '贵州茅台' holding_name, '600519' holding_code, 'STOCK' holding_type, 18000000.000000 market_value, 0.080000 ratio UNION ALL
    SELECT '宁德时代', '300750', 'STOCK', 15500000.000000, 0.067000 UNION ALL
    SELECT '招商银行', '600036', 'STOCK', 13600000.000000, 0.056000 UNION ALL
    SELECT '中国平安', '601318', 'STOCK', 11800000.000000, 0.049000 UNION ALL
    SELECT '国债活跃券', 'CGB2026', 'BOND', 22000000.000000, 0.120000 UNION ALL
    SELECT '政策性金融债', 'PFB2026', 'BOND', 16500000.000000, 0.092000
) h
WHERE f.fund_code REGEXP '^F0000[0-8][0-9]$';

DELETE FROM fund_industry_allocation
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-8][0-9]$')
  AND report_date = '2026-06-12';

INSERT INTO fund_industry_allocation (fund_id, report_date, industry_name, ratio)
SELECT f.id, '2026-06-12', a.industry_name, a.ratio
FROM fund f
JOIN (
    SELECT '金融' industry_name, 0.180000 ratio UNION ALL
    SELECT '消费', 0.160000 UNION ALL
    SELECT '信息技术', 0.140000 UNION ALL
    SELECT '医药健康', 0.100000 UNION ALL
    SELECT '固定收益', 0.300000 UNION ALL
    SELECT '现金及其他', 0.120000
) a
WHERE f.fund_code REGEXP '^F0000[0-8][0-9]$'
ON DUPLICATE KEY UPDATE
    ratio = VALUES(ratio),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM fund_announcement
WHERE fund_id IN (SELECT id FROM fund WHERE fund_code REGEXP '^F0000[0-3][0-9]$')
  AND publish_date = '2026-06-12';

INSERT INTO fund_announcement (fund_id, title, announcement_type, publish_date, content, source_url)
SELECT f.id,
       CONCAT(f.fund_name, '季度运作公告'),
       'QUARTERLY_REPORT',
       '2026-06-12',
       CONCAT(f.fund_name, '本季度投资运作保持稳定，组合持仓和风险指标符合既定投资目标。'),
       NULL
FROM fund f
WHERE f.fund_code REGEXP '^F0000[0-3][0-9]$';

INSERT INTO research_basket (basket_name, description, created_by)
SELECT '稳健低波基金研究组合', '跟踪短债、红利与低波动基金的投研备选组合。', NULL
WHERE NOT EXISTS (SELECT 1 FROM research_basket WHERE basket_name = '稳健低波基金研究组合');

INSERT INTO research_basket (basket_name, description, created_by)
SELECT '成长科技基金研究组合', '聚焦科技创新、高端制造和成长风格基金。', NULL
WHERE NOT EXISTS (SELECT 1 FROM research_basket WHERE basket_name = '成长科技基金研究组合');

INSERT INTO research_basket (basket_name, description, created_by)
SELECT '全球多资产研究组合', '观察海外配置、商品和多资产基金的分散效果。', NULL
WHERE NOT EXISTS (SELECT 1 FROM research_basket WHERE basket_name = '全球多资产研究组合');

DELETE rbf
FROM research_basket_fund rbf
JOIN research_basket rb ON rb.id = rbf.basket_id
WHERE rb.basket_name IN ('稳健低波基金研究组合', '成长科技基金研究组合', '全球多资产研究组合');

INSERT INTO research_basket_fund (basket_id, fund_id, sort_no)
SELECT rb.id, f.id, seed.sort_no
FROM (
    SELECT '稳健低波基金研究组合' basket_name, 'F000003' fund_code, 1 sort_no UNION ALL
    SELECT '稳健低波基金研究组合', 'F000004', 2 UNION ALL
    SELECT '稳健低波基金研究组合', 'F000008', 3 UNION ALL
    SELECT '稳健低波基金研究组合', 'F000018', 4 UNION ALL
    SELECT '稳健低波基金研究组合', 'F000031', 5 UNION ALL
    SELECT '成长科技基金研究组合', 'F000004', 1 UNION ALL
    SELECT '成长科技基金研究组合', 'F000017', 2 UNION ALL
    SELECT '成长科技基金研究组合', 'F000023', 3 UNION ALL
    SELECT '成长科技基金研究组合', 'F000049', 4 UNION ALL
    SELECT '成长科技基金研究组合', 'F000059', 5 UNION ALL
    SELECT '全球多资产研究组合', 'F000006', 1 UNION ALL
    SELECT '全球多资产研究组合', 'F000016', 2 UNION ALL
    SELECT '全球多资产研究组合', 'F000034', 3 UNION ALL
    SELECT '全球多资产研究组合', 'F000060', 4 UNION ALL
    SELECT '全球多资产研究组合', 'F000078', 5
) seed
JOIN research_basket rb ON rb.basket_name = seed.basket_name
JOIN fund f ON f.fund_code = seed.fund_code
ON DUPLICATE KEY UPDATE
    sort_no = VALUES(sort_no);
