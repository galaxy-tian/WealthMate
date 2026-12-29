SET NAMES utf8mb4;

ALTER TABLE customer_kyc_question
    ADD COLUMN questionnaire_code VARCHAR(64) DEFAULT NULL AFTER id,
    ADD COLUMN questionnaire_title VARCHAR(128) DEFAULT NULL AFTER questionnaire_code,
    ADD COLUMN questionnaire_version INT NOT NULL DEFAULT 1 AFTER questionnaire_title,
    ADD COLUMN effective_from DATETIME DEFAULT NULL AFTER questionnaire_version,
    ADD COLUMN effective_to DATETIME DEFAULT NULL AFTER effective_from,
    ADD COLUMN test_data TINYINT(1) NOT NULL DEFAULT 0 AFTER effective_to,
    ADD KEY idx_customer_kyc_question_current (
        questionnaire_code,
        questionnaire_version,
        status,
        test_data,
        effective_from,
        effective_to,
        sort_no
    );

UPDATE customer_kyc_question
SET questionnaire_code = 'E2E_TEST_QUESTIONNAIRE',
    questionnaire_title = 'E2E 测试问卷',
    questionnaire_version = 1,
    effective_from = COALESCE(created_at, CURRENT_TIMESTAMP),
    status = 'TEST',
    test_data = 1,
    updated_at = CURRENT_TIMESTAMP
WHERE UPPER(question_code) LIKE '%E2E%'
   OR UPPER(question_code) LIKE '%TEST%'
   OR UPPER(question_code) LIKE '%MOCK%'
   OR UPPER(question_text) LIKE '%E2E%'
   OR UPPER(question_text) LIKE '%TEST%'
   OR UPPER(question_text) LIKE '%MOCK%';

UPDATE customer_kyc_option o
JOIN customer_kyc_question q ON q.id = o.question_id
SET o.status = 'TEST',
    o.updated_at = CURRENT_TIMESTAMP
WHERE q.test_data = 1;

UPDATE customer_risk_assessment a
JOIN (
    SELECT DISTINCT ans.batch_no
    FROM customer_kyc_answer ans
    JOIN customer_kyc_question q ON q.id = ans.question_id
    WHERE q.test_data = 1
) dirty ON dirty.batch_no = a.batch_no
SET a.status = 'INVALID',
    a.updated_at = CURRENT_TIMESTAMP
WHERE a.status = 'VALID';

UPDATE customer_kyc_question
SET status = 'INACTIVE',
    updated_at = CURRENT_TIMESTAMP
WHERE question_code = 'ACCEPT_RISK_Q_001';

INSERT INTO customer_kyc_question (
    questionnaire_code,
    questionnaire_title,
    questionnaire_version,
    effective_from,
    effective_to,
    test_data,
    question_code,
    question_text,
    question_type,
    sort_no,
    status
) VALUES
    ('RISK_ASSESSMENT_FORMAL_2026', '客户风险承受能力问卷', 1, '2026-01-01 00:00:00', NULL, 0,
     'RISK_ASSESSMENT_Q_001', '您的投资经验更接近以下哪一项？', 'SINGLE', 1, 'ACTIVE'),
    ('RISK_ASSESSMENT_FORMAL_2026', '客户风险承受能力问卷', 1, '2026-01-01 00:00:00', NULL, 0,
     'RISK_ASSESSMENT_Q_002', '您能够接受的投资期限通常是多久？', 'SINGLE', 2, 'ACTIVE'),
    ('RISK_ASSESSMENT_FORMAL_2026', '客户风险承受能力问卷', 1, '2026-01-01 00:00:00', NULL, 0,
     'RISK_ASSESSMENT_Q_003', '面对账户短期波动时，您的通常做法是？', 'SINGLE', 3, 'ACTIVE'),
    ('RISK_ASSESSMENT_FORMAL_2026', '客户风险承受能力问卷', 1, '2026-01-01 00:00:00', NULL, 0,
     'RISK_ASSESSMENT_Q_004', '您本次计划用于投顾组合的资金规模占可投资资产的比例是？', 'SINGLE', 4, 'ACTIVE'),
    ('RISK_ASSESSMENT_FORMAL_2026', '客户风险承受能力问卷', 1, '2026-01-01 00:00:00', NULL, 0,
     'RISK_ASSESSMENT_Q_005', '您对投资收益和风险的偏好更接近以下哪一项？', 'SINGLE', 5, 'ACTIVE')
ON DUPLICATE KEY UPDATE
    questionnaire_code = VALUES(questionnaire_code),
    questionnaire_title = VALUES(questionnaire_title),
    questionnaire_version = VALUES(questionnaire_version),
    effective_from = VALUES(effective_from),
    effective_to = VALUES(effective_to),
    test_data = VALUES(test_data),
    question_text = VALUES(question_text),
    question_type = VALUES(question_type),
    sort_no = VALUES(sort_no),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

SET @risk_q1 = (SELECT id FROM customer_kyc_question WHERE question_code = 'RISK_ASSESSMENT_Q_001' LIMIT 1);
SET @risk_q2 = (SELECT id FROM customer_kyc_question WHERE question_code = 'RISK_ASSESSMENT_Q_002' LIMIT 1);
SET @risk_q3 = (SELECT id FROM customer_kyc_question WHERE question_code = 'RISK_ASSESSMENT_Q_003' LIMIT 1);
SET @risk_q4 = (SELECT id FROM customer_kyc_question WHERE question_code = 'RISK_ASSESSMENT_Q_004' LIMIT 1);
SET @risk_q5 = (SELECT id FROM customer_kyc_question WHERE question_code = 'RISK_ASSESSMENT_Q_005' LIMIT 1);

INSERT INTO customer_kyc_option (
    question_id,
    option_code,
    option_text,
    score,
    sort_no,
    status
) VALUES
    (@risk_q1, 'RISK_ASSESSMENT_Q_001_A', '几乎没有投资经验，主要持有存款或低风险产品。', 5.00, 1, 'ACTIVE'),
    (@risk_q1, 'RISK_ASSESSMENT_Q_001_B', '有基金、债券或理财产品经验，了解净值波动。', 12.00, 2, 'ACTIVE'),
    (@risk_q1, 'RISK_ASSESSMENT_Q_001_C', '有较丰富的权益类或组合投资经验，能理解较大波动。', 20.00, 3, 'ACTIVE'),
    (@risk_q2, 'RISK_ASSESSMENT_Q_002_A', '少于 6 个月，需要较高流动性。', 5.00, 1, 'ACTIVE'),
    (@risk_q2, 'RISK_ASSESSMENT_Q_002_B', '6 个月至 3 年，可接受阶段性持有。', 12.00, 2, 'ACTIVE'),
    (@risk_q2, 'RISK_ASSESSMENT_Q_002_C', '3 年以上，更关注长期资产配置。', 20.00, 3, 'ACTIVE'),
    (@risk_q3, 'RISK_ASSESSMENT_Q_003_A', '明显下跌时会尽快赎回，优先避免亏损。', 5.00, 1, 'ACTIVE'),
    (@risk_q3, 'RISK_ASSESSMENT_Q_003_B', '会观察一段时间，根据组合建议再决定。', 12.00, 2, 'ACTIVE'),
    (@risk_q3, 'RISK_ASSESSMENT_Q_003_C', '理解波动是投资过程的一部分，可按计划继续持有。', 20.00, 3, 'ACTIVE'),
    (@risk_q4, 'RISK_ASSESSMENT_Q_004_A', '占比较高，短期内可能影响日常资金安排。', 5.00, 1, 'ACTIVE'),
    (@risk_q4, 'RISK_ASSESSMENT_Q_004_B', '占比适中，已预留必要备用资金。', 12.00, 2, 'ACTIVE'),
    (@risk_q4, 'RISK_ASSESSMENT_Q_004_C', '占比较低，主要用于长期配置或增值目标。', 20.00, 3, 'ACTIVE'),
    (@risk_q5, 'RISK_ASSESSMENT_Q_005_A', '更看重本金安全，愿意接受较低预期收益。', 5.00, 1, 'ACTIVE'),
    (@risk_q5, 'RISK_ASSESSMENT_Q_005_B', '希望收益和风险相对均衡。', 12.00, 2, 'ACTIVE'),
    (@risk_q5, 'RISK_ASSESSMENT_Q_005_C', '愿意承担较高波动，争取更高长期收益。', 20.00, 3, 'ACTIVE')
ON DUPLICATE KEY UPDATE
    option_text = VALUES(option_text),
    score = VALUES(score),
    sort_no = VALUES(sort_no),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;
