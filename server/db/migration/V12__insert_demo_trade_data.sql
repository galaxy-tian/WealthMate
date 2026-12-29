INSERT INTO wealth_account (
    account_no,
    customer_no,
    customer_name,
    product_id,
    status,
    available_cash,
    total_asset
) VALUES (
    'WA_DEMO_001',
    'CUST_DEMO_001',
    '演示客户',
    1,
    'ACTIVE',
    100000.000000,
    100000.000000
)
ON DUPLICATE KEY UPDATE
    customer_no = 'CUST_DEMO_001',
    customer_name = '演示客户',
    product_id = 1,
    status = 'ACTIVE',
    available_cash = 100000.000000,
    total_asset = 100000.000000,
    updated_at = CURRENT_TIMESTAMP;

SET @demo_wealth_account_id = (
    SELECT id
    FROM wealth_account
    WHERE account_no = 'WA_DEMO_001'
    LIMIT 1
);

INSERT INTO account_position (
    wealth_account_id,
    fund_id,
    share_amount,
    market_value,
    cost_amount
) VALUES (
    @demo_wealth_account_id,
    1,
    10000.000000,
    10000.000000,
    9500.000000
)
ON DUPLICATE KEY UPDATE
    share_amount = 10000.000000,
    market_value = 10000.000000,
    cost_amount = 9500.000000,
    updated_at = CURRENT_TIMESTAMP;
