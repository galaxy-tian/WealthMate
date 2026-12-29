UPDATE wealth_account
SET account_no = CONCAT('WA', DATE_FORMAT(created_at, '%Y%m%d'), LPAD(id, 4, '0'))
WHERE account_no LIKE '%DEMO%';

UPDATE wealth_account
SET customer_no = CONCAT('CU', DATE_FORMAT(created_at, '%Y%m%d'), LPAD(customer_id, 4, '0'))
WHERE customer_no LIKE '%DEMO%';
