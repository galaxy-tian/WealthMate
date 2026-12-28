UPDATE customer
SET customer_no = CONCAT('CU', DATE_FORMAT(created_at, '%Y%m%d'), LPAD(id, 4, '0')),
    customer_name = CONCAT('验收客户', LPAD(id, 3, '0'))
WHERE customer_no REGEXP 'DEMO|E2E|TEST|Playwright|mock'
   OR customer_name REGEXP 'DEMO|E2E|TEST|Playwright|mock';

UPDATE wealth_account wa
LEFT JOIN customer c ON c.id = wa.customer_id
SET wa.account_no = CASE
        WHEN wa.account_no REGEXP 'DEMO|E2E|TEST|Playwright|mock'
            THEN CONCAT('WA', DATE_FORMAT(wa.created_at, '%Y%m%d'), LPAD(wa.id, 4, '0'))
        ELSE wa.account_no
    END,
    wa.customer_no = COALESCE(c.customer_no, CONCAT('CU', DATE_FORMAT(wa.created_at, '%Y%m%d'), LPAD(wa.customer_id, 4, '0'))),
    wa.customer_name = COALESCE(c.customer_name, wa.customer_name)
WHERE wa.account_no REGEXP 'DEMO|E2E|TEST|Playwright|mock'
   OR wa.customer_no REGEXP 'DEMO|E2E|TEST|Playwright|mock'
   OR wa.customer_name REGEXP 'DEMO|E2E|TEST|Playwright|mock';

UPDATE delivery_order
SET error_reason = '模拟交割失败，已进入差错处理'
WHERE error_reason REGEXP 'DEMO|E2E|TEST|Playwright|mock';

UPDATE transaction_flow
SET remark = '账户交易资金流水'
WHERE remark REGEXP 'DEMO|E2E|TEST|Playwright|mock';
