INSERT INTO behavior_user (
    user_no,
    user_name,
    gender,
    age,
    region,
    risk_level,
    status
) VALUES
    ('U_DEMO_001', '演示用户一', 'MALE', 30, '上海', 'MEDIUM', 'ACTIVE'),
    ('U_DEMO_002', '演示用户二', 'FEMALE', 27, '深圳', 'LOW', 'ACTIVE'),
    ('U_DEMO_003', '演示用户三', 'MALE', 35, '北京', 'HIGH', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    user_name = VALUES(user_name),
    gender = VALUES(gender),
    age = VALUES(age),
    region = VALUES(region),
    risk_level = VALUES(risk_level),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO user_segment (
    segment_code,
    segment_name,
    description,
    rule_json,
    status
) VALUES
    ('ACTIVE_USER', '活跃用户', '活跃度评分大于等于10的用户', '{"metric":"activeScore","operator":">=","threshold":10}', 'ACTIVE'),
    ('POTENTIAL_CUSTOMER', '潜在客户', '投资意向评分大于等于10的用户', '{"metric":"investIntentScore","operator":">=","threshold":10}', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    segment_name = VALUES(segment_name),
    description = VALUES(description),
    rule_json = VALUES(rule_json),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO behavior_event (
    event_id,
    user_no,
    anonymous_id,
    session_id,
    channel,
    event_type,
    page_code,
    page_name,
    element_code,
    element_name,
    keyword,
    biz_type,
    biz_id,
    event_time,
    ip,
    user_agent,
    properties_json
) VALUES
    ('EVT_DEMO_001', 'U_DEMO_001', NULL, 'SESSION_DEMO_WEB_001', 'WEB', 'PAGE_VIEW', 'HOME', '首页', NULL, NULL, NULL, NULL, NULL, '2026-05-14 09:00:00', '127.0.0.1', 'DemoBrowser/1.0', '{"source":"banner"}'),
    ('EVT_DEMO_002', 'U_DEMO_001', NULL, 'SESSION_DEMO_WEB_001', 'WEB', 'CLICK', 'HOME', '首页', 'BTN_RESEARCH', '研究入口', NULL, NULL, NULL, '2026-05-14 09:01:00', '127.0.0.1', 'DemoBrowser/1.0', '{"x":120,"y":300}'),
    ('EVT_DEMO_003', 'U_DEMO_001', NULL, 'SESSION_DEMO_WEB_001', 'WEB', 'SEARCH', 'FUND_SEARCH', '基金搜索', NULL, NULL, '沪深300', 'FUND', NULL, '2026-05-14 09:02:00', '127.0.0.1', 'DemoBrowser/1.0', '{"from":"header"}'),
    ('EVT_DEMO_004', 'U_DEMO_001', NULL, 'SESSION_DEMO_WEB_001', 'WEB', 'PRODUCT_VIEW', 'PRODUCT_DETAIL', '产品详情', NULL, NULL, NULL, 'FUND_INDEX', '1', '2026-05-14 09:03:00', '127.0.0.1', 'DemoBrowser/1.0', '{"productId":"1"}'),
    ('EVT_DEMO_005', 'U_DEMO_001', NULL, 'SESSION_DEMO_WEB_001', 'WEB', 'TRADE_INTENT', 'TRADE_GUIDE', '交易引导', 'BTN_BUY', '立即购买', NULL, 'FUND_INDEX', '1', '2026-05-14 09:04:00', '127.0.0.1', 'DemoBrowser/1.0', '{"intent":"buy"}'),
    ('EVT_DEMO_006', 'U_DEMO_002', NULL, 'SESSION_DEMO_MP_001', 'MINI_PROGRAM', 'PAGE_VIEW', 'HOME_MP', '小程序首页', NULL, NULL, NULL, NULL, NULL, '2026-05-14 10:00:00', '127.0.0.2', 'MiniProgram/2.0', '{"entry":"share"}'),
    ('EVT_DEMO_007', 'U_DEMO_002', NULL, 'SESSION_DEMO_MP_001', 'MINI_PROGRAM', 'SEARCH', 'FUND_SEARCH_MP', '小程序基金搜索', NULL, NULL, '固收+', 'FOF', NULL, '2026-05-14 10:01:00', '127.0.0.2', 'MiniProgram/2.0', '{"scene":"discover"}'),
    ('EVT_DEMO_008', 'U_DEMO_002', NULL, 'SESSION_DEMO_MP_001', 'MINI_PROGRAM', 'CLICK', 'FUND_SEARCH_MP', '小程序基金搜索', 'CARD_FUND', '基金卡片', NULL, 'FOF', '2', '2026-05-14 10:02:00', '127.0.0.2', 'MiniProgram/2.0', '{"rank":1}'),
    ('EVT_DEMO_009', 'U_DEMO_002', NULL, 'SESSION_DEMO_MP_001', 'MINI_PROGRAM', 'PRODUCT_VIEW', 'PRODUCT_DETAIL_MP', '小程序产品详情', NULL, NULL, NULL, 'FOF', '2', '2026-05-14 10:03:00', '127.0.0.2', 'MiniProgram/2.0', '{"productId":"2"}'),
    ('EVT_DEMO_010', 'U_DEMO_003', NULL, 'SESSION_DEMO_HM_001', 'HARMONY', 'PAGE_VIEW', 'HOME_HM', '鸿蒙首页', NULL, NULL, NULL, NULL, NULL, '2026-05-14 11:00:00', '127.0.0.3', 'Harmony/1.0', '{"entry":"desktop"}'),
    ('EVT_DEMO_011', 'U_DEMO_003', NULL, 'SESSION_DEMO_HM_001', 'HARMONY', 'CLICK', 'HOME_HM', '鸿蒙首页', 'NAV_STRATEGY', '策略导航', NULL, NULL, NULL, '2026-05-14 11:01:00', '127.0.0.3', 'Harmony/1.0', '{"tab":"strategy"}'),
    ('EVT_DEMO_012', 'U_DEMO_003', NULL, 'SESSION_DEMO_HM_001', 'HARMONY', 'SEARCH', 'SEARCH_HM', '鸿蒙搜索', NULL, NULL, '指数增强', 'FUND_INDEX', NULL, '2026-05-14 11:02:00', '127.0.0.3', 'Harmony/1.0', '{"voice":false}'),
    ('EVT_DEMO_013', 'U_DEMO_003', NULL, 'SESSION_DEMO_HM_001', 'HARMONY', 'PRODUCT_VIEW', 'PRODUCT_DETAIL_HM', '鸿蒙产品详情', NULL, NULL, NULL, 'FUND_INDEX', '1', '2026-05-14 11:03:00', '127.0.0.3', 'Harmony/1.0', '{"productId":"1"}'),
    ('EVT_DEMO_014', 'U_DEMO_003', NULL, 'SESSION_DEMO_HM_001', 'HARMONY', 'TRADE_INTENT', 'TRADE_INTENT_HM', '鸿蒙交易意向', 'BTN_CONSULT', '咨询顾问', NULL, 'FUND_INDEX', '1', '2026-05-14 11:04:00', '127.0.0.3', 'Harmony/1.0', '{"intent":"consult"}'),
    ('EVT_DEMO_015', NULL, 'ANON_DEMO_001', 'SESSION_ANON_WEB_001', 'WEB', 'PAGE_VIEW', 'LANDING', '投顾落地页', NULL, NULL, NULL, NULL, NULL, '2026-05-14 12:00:00', '127.0.0.4', 'DemoBrowser/1.0', '{"campaign":"SEM"}')
ON DUPLICATE KEY UPDATE
    user_no = VALUES(user_no),
    anonymous_id = VALUES(anonymous_id),
    session_id = VALUES(session_id),
    channel = VALUES(channel),
    event_type = VALUES(event_type),
    page_code = VALUES(page_code),
    page_name = VALUES(page_name),
    element_code = VALUES(element_code),
    element_name = VALUES(element_name),
    keyword = VALUES(keyword),
    biz_type = VALUES(biz_type),
    biz_id = VALUES(biz_id),
    event_time = VALUES(event_time),
    ip = VALUES(ip),
    user_agent = VALUES(user_agent),
    properties_json = VALUES(properties_json);
