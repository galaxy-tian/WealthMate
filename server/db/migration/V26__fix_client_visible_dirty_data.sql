SET NAMES utf8mb4;

UPDATE sys_user
SET display_name = '张明远',
    phone = '13800006826',
    email = 'zhangmingyuan@example.com',
    status = 1
WHERE username = 'client_demo';

UPDATE customer
SET status = 'INACTIVE',
    updated_at = CURRENT_TIMESTAMP
WHERE customer_no LIKE 'E2E\_%'
   OR customer_no LIKE 'TEST\_%'
   OR customer_name LIKE 'E2E\_%'
   OR customer_name LIKE 'TEST\_%'
   OR LOWER(customer_name) LIKE '%playwright%'
   OR LOWER(customer_name) LIKE '%portfolio product%'
   OR LOWER(email) LIKE '%example.test%';

INSERT INTO customer (
    customer_no, customer_name, mobile, email, gender, age, region, risk_level, status
) VALUES (
    'CUST20260001',
    '张明远',
    '13800006826',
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
SET @fund_001 = (SELECT id FROM fund WHERE fund_code = 'F000001' LIMIT 1);
SET @fund_003 = (SELECT id FROM fund WHERE fund_code = 'F000003' LIMIT 1);
SET @fund_004 = (SELECT id FROM fund WHERE fund_code = 'F000004' LIMIT 1);
SET @fund_010 = (SELECT id FROM fund WHERE fund_code = 'F000010' LIMIT 1);

UPDATE portfolio_product
SET product_name = '均衡配置优选组合',
    description = '均衡配置指数、红利、固收和消费主题资产。',
    status = 'LISTED',
    updated_at = CURRENT_TIMESTAMP
WHERE product_code = 'RA2026002';

UPDATE portfolio_product
SET product_name = '稳健增利精选组合',
    description = '以债券和低波红利为核心，适合追求稳健收益的客户。',
    status = 'LISTED',
    updated_at = CURRENT_TIMESTAMP
WHERE product_code = 'RA2026001';

UPDATE wealth_account
SET status = 'INACTIVE',
    updated_at = CURRENT_TIMESTAMP
WHERE (customer_no LIKE 'E2E\_%'
    OR customer_no LIKE 'TEST\_%'
    OR customer_name LIKE 'E2E\_%'
    OR customer_name LIKE 'TEST\_%'
    OR LOWER(customer_name) LIKE '%playwright%'
    OR LOWER(customer_name) LIKE '%portfolio product%')
  AND account_no <> 'WA20260001';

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
    56690.800000,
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

DELETE FROM customer_risk_assessment
WHERE customer_id = @client_customer_id;

INSERT INTO customer_risk_assessment (
    customer_id, batch_no, total_score, risk_level, assess_time, expire_time, status
) VALUES (
    @client_customer_id,
    'RISK202606110001',
    68.000000,
    'MEDIUM',
    '2026-06-11 19:20:00',
    '2027-06-11 19:20:00',
    'VALID'
);

DELETE FROM suitability_check
WHERE customer_id = @client_customer_id;

INSERT INTO suitability_check (
    customer_id, product_id, customer_risk_level, product_risk_level, check_result,
    mismatch_reason, confirm_required, customer_confirmed, checked_at
) VALUES
    (@client_customer_id, @client_product_id, 'MEDIUM', 'MEDIUM', 'PASS', '客户风险等级与均衡配置优选组合匹配。', 0, 1, '2026-06-11 19:21:00'),
    (@client_customer_id, @client_product_low_id, 'MEDIUM', 'MEDIUM_LOW', 'PASS', '客户风险等级覆盖稳健增利精选组合。', 0, 1, '2026-06-11 19:22:00');

INSERT INTO agreement_template (template_code, template_name, template_content, version, status)
VALUES
    ('AGR-TPL-2026-001', '智能投顾服务协议', '客户确认已阅读智能投顾服务协议，理解组合投资服务范围、费用规则和信息披露方式。本系统为课程项目演示环境，签署记录用于展示业务流程。', 'v1', 'ACTIVE'),
    ('AGR-TPL-2026-002', '风险揭示书', '客户确认已充分了解基金组合投资可能面临的市场波动、流动性变化和净值回撤风险，并愿意根据自身风险承受能力作出投资决策。', 'v1', 'ACTIVE'),
    ('AGR-TPL-2026-003', '电子签名授权书', '客户同意在本系统内使用电子签名完成协议确认、适当性确认和交易相关授权，电子签名记录与纸质签署具有同等展示效力。', 'v1', 'ACTIVE'),
    ('AGR-TPL-2026-004', '个人信息授权书', '客户授权系统在账户开立、风险测评、交易记录展示和客户服务过程中使用必要的身份与账户信息，并承诺按隐私保护要求处理。', 'v1', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    template_name = VALUES(template_name),
    template_content = VALUES(template_content),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

DELETE FROM investment_agreement
WHERE customer_id = @client_customer_id
   OR agreement_no LIKE 'AGR20260611000%';

INSERT INTO investment_agreement (
    agreement_no, customer_id, product_id, template_id, status, signed_at, remark
)
SELECT rows_data.agreement_no,
       @client_customer_id,
       @client_product_id,
       t.id,
       'SIGNED',
       rows_data.signed_at,
       rows_data.remark
FROM (
    SELECT 'AGR202606110001' agreement_no, 'AGR-TPL-2026-001' template_code, '2026-06-11 19:33:00' signed_at, '客户已签署智能投顾服务协议。' remark UNION ALL
    SELECT 'AGR202606110002', 'AGR-TPL-2026-002', '2026-06-11 19:34:00', '客户已签署风险揭示书。' UNION ALL
    SELECT 'AGR202606110003', 'AGR-TPL-2026-003', '2026-06-11 19:35:00', '客户已签署电子签名授权书。' UNION ALL
    SELECT 'AGR202606110004', 'AGR-TPL-2026-004', '2026-06-11 19:36:00', '客户已签署个人信息授权书。'
) rows_data
JOIN agreement_template t ON t.template_code = rows_data.template_code AND t.version = 'v1';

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

DELETE FROM wealth_account_asset WHERE account_id = @client_account_id;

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
       DATE_SUB('2026-06-11', INTERVAL (59 - seq.n) DAY),
       141500.000000 + seq.n * 185.000000 + MOD(seq.n, 5) * 95.000000,
       56690.800000,
       0.000000,
       121500.000000 + seq.n * 185.000000 + MOD(seq.n, 5) * 95.000000,
       1900.000000 + seq.n * 118.000000 + MOD(seq.n, 4) * 35.000000,
       36.820000 + MOD(seq.n, 6) * 12.450000
FROM seq;

DELETE FROM income_detail WHERE account_id = @client_account_id;

INSERT INTO income_detail (
    account_id, product_id, fund_id, income_date, income_type, income_amount, accumulated_income
)
WITH RECURSIVE seq(n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 59
)
SELECT @client_account_id,
       CASE
           WHEN MOD(seq.n, 4) = 0 THEN @client_product_low_id
           ELSE @client_product_id
       END,
       CASE
           WHEN MOD(seq.n, 4) = 0 THEN @fund_004
           WHEN MOD(seq.n, 4) = 1 THEN @fund_001
           WHEN MOD(seq.n, 4) = 2 THEN @fund_003
           ELSE @fund_010
       END,
       DATE_SUB('2026-06-11', INTERVAL (59 - seq.n) DAY),
       CASE
           WHEN MOD(seq.n, 20) = 0 THEN 'DIVIDEND'
           WHEN MOD(seq.n, 15) = 0 THEN 'INTEREST'
           ELSE 'DAILY'
       END,
       36.820000 + MOD(seq.n, 6) * 12.450000,
       1900.000000 + seq.n * 118.000000 + MOD(seq.n, 4) * 35.000000
FROM seq;

DELETE FROM fee_detail WHERE account_id = @client_account_id;

INSERT INTO fee_detail (
    account_id, product_id, fee_type, fee_amount, fee_date, fee_rate, remark
) VALUES
    (@client_account_id, @client_product_id, 'SERVICE_FEE', 18.600000, '2026-05-15', 0.000300, '投顾服务费扣收'),
    (@client_account_id, @client_product_id, 'TRADE_FEE', 12.800000, '2026-05-20', 0.000200, '组合交易费用扣收'),
    (@client_account_id, @client_product_id, 'SERVICE_FEE', 20.500000, '2026-05-25', 0.000300, '投顾服务费扣收'),
    (@client_account_id, @client_product_id, 'TRADE_FEE', 10.200000, '2026-05-30', 0.000200, '组合交易费用扣收'),
    (@client_account_id, @client_product_id, 'SERVICE_FEE', 21.300000, '2026-06-05', 0.000300, '投顾服务费扣收'),
    (@client_account_id, @client_product_id, 'TRADE_FEE', 11.600000, '2026-06-09', 0.000200, '组合交易费用扣收');

DELETE d
FROM delivery_order d
JOIN trade_order_item i ON d.order_item_id = i.id
JOIN trade_order o ON i.order_id = o.id
WHERE o.wealth_account_id = @client_account_id
   OR o.order_no REGEXP '^TO20260611[0-9]{4}$';

DELETE i
FROM trade_order_item i
JOIN trade_order o ON i.order_id = o.id
WHERE o.wealth_account_id = @client_account_id
   OR o.order_no REGEXP '^TO20260611[0-9]{4}$';

DELETE FROM trade_order
WHERE wealth_account_id = @client_account_id
   OR order_no REGEXP '^TO20260611[0-9]{4}$';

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
    ('TO202606110012', NULL, @client_product_id, @client_account_id, 'BUY', 'SUBMITTED', NULL, '2026-06-11 10:00:00');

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
       '2026-06-11 16:00:00'
FROM trade_order_item i
JOIN trade_order o ON o.id = i.order_id
WHERE o.wealth_account_id = @client_account_id;

DELETE FROM transaction_flow
WHERE account_id = @client_account_id;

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
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110019', 'BUY_APPLY', -5000.000000, 61662.200000, 56662.200000, 'SUCCESS', '2026-06-11 10:00:00', '定投买入申请'),
    (@client_account_id, @client_customer_id, @client_product_id, 'CF202606110020', 'INTEREST', 28.600000, 56662.200000, 56690.800000, 'SUCCESS', '2026-06-11 16:00:00', '现金利息入账');
