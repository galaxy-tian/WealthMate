UPDATE wealth_account wa
JOIN error_trade_record e ON e.account_id = wa.id
SET wa.status = 'ACTIVE'
WHERE e.error_no LIKE 'ET20260613%'
  AND e.handle_status IN ('OPEN', 'REPLACEMENT_SELECTED', 'RETRY_ORDER_CREATED')
  AND wa.status <> 'ACTIVE';
