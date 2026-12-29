UPDATE transaction_flow
SET flow_no = CONCAT('TF', DATE_FORMAT(COALESCE(flow_time, created_at, NOW()), '%Y%m%d'), LPAD(id, 8, '0'))
WHERE flow_no REGEXP 'DEMO|E2E|TEST|Playwright|mock';
