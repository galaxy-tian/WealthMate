-- Keep the operation_trade_flow showcase trade-order URL stable.
-- The large demo seed recreates SHOWTO rows on every startup, so their
-- auto-generated ids can drift. This block moves the real order behind
-- error record 3853 to fixed id 68876 and rewires related ledger records.

DO $$
DECLARE
    v_target_order_id BIGINT := 68876;
    v_source_order_id BIGINT;
    v_source_order_no TEXT;
    v_source_business_key TEXT;
    v_existing_order_no TEXT;
    v_existing_business_key TEXT;
BEGIN
    SELECT e.order_id
    INTO v_source_order_id
    FROM error_trade_record e
    JOIN trade_order o ON o.id = e.order_id
    WHERE e.id = 3853
      AND e.error_no = 'SHOWERR03853'
      AND (o.order_no LIKE 'SHOWTO%' OR o.business_key LIKE 'SHOWCASE:%')
    LIMIT 1;

    IF v_source_order_id IS NULL THEN
        RAISE NOTICE 'Skip fixed showcase trade order 68876 because error record 3853 has no SHOWCASE order.';
        RETURN;
    END IF;

    IF v_source_order_id = v_target_order_id THEN
        RETURN;
    END IF;

    SELECT order_no, business_key
    INTO v_existing_order_no, v_existing_business_key
    FROM trade_order
    WHERE id = v_target_order_id;

    IF v_existing_order_no IS NOT NULL
       AND COALESCE(v_existing_order_no, '') NOT LIKE 'SHOWTO%'
       AND COALESCE(v_existing_business_key, '') NOT LIKE 'SHOWCASE:%' THEN
        RAISE NOTICE 'Skip fixed showcase trade order 68876 because the id is occupied by non-showcase data.';
        RETURN;
    END IF;

    IF v_existing_order_no IS NOT NULL THEN
        UPDATE trade_order_item
        SET order_id = v_source_order_id,
            updated_at = CURRENT_TIMESTAMP
        WHERE order_id = v_target_order_id;

        UPDATE delivery_order
        SET order_id = v_source_order_id
        WHERE order_id = v_target_order_id;

        UPDATE error_trade_record
        SET order_id = v_source_order_id,
            update_time = CURRENT_TIMESTAMP
        WHERE order_id = v_target_order_id;

        UPDATE error_trade_record
        SET retry_order_id = v_source_order_id,
            update_time = CURRENT_TIMESTAMP
        WHERE retry_order_id = v_target_order_id;

        UPDATE error_handling_task
        SET original_order_id = v_source_order_id,
            updated_at = CURRENT_TIMESTAMP
        WHERE original_order_id = v_target_order_id;

        UPDATE trade_order
        SET original_order_id = v_source_order_id,
            updated_at = CURRENT_TIMESTAMP
        WHERE original_order_id = v_target_order_id;

        UPDATE account_rebalance
        SET trade_order_id = v_source_order_id,
            updated_at = CURRENT_TIMESTAMP
        WHERE trade_order_id = v_target_order_id;

        UPDATE fee_detail
        SET order_id = v_source_order_id,
            updated_at = CURRENT_TIMESTAMP
        WHERE order_id = v_target_order_id;

        UPDATE fee_detail
        SET trade_order_id = v_source_order_id,
            updated_at = CURRENT_TIMESTAMP
        WHERE trade_order_id = v_target_order_id;

        UPDATE transaction_flow
        SET trade_order_id = v_source_order_id,
            updated_at = CURRENT_TIMESTAMP
        WHERE trade_order_id = v_target_order_id;

        UPDATE position_change_log
        SET trade_order_id = v_source_order_id
        WHERE trade_order_id = v_target_order_id;

        UPDATE trade_reconciliation_issue
        SET source_trade_order_id = v_source_order_id,
            updated_at = CURRENT_TIMESTAMP
        WHERE source_trade_order_id = v_target_order_id;

        DELETE FROM trade_order
        WHERE id = v_target_order_id;
    END IF;

    SELECT order_no, business_key
    INTO v_source_order_no, v_source_business_key
    FROM trade_order
    WHERE id = v_source_order_id;

    UPDATE trade_order
    SET order_no = CONCAT(v_source_order_no, '_MOVED_', v_source_order_id::TEXT),
        business_key = CONCAT(COALESCE(v_source_business_key, v_source_order_no), ':MOVED:', v_source_order_id::TEXT),
        updated_at = CURRENT_TIMESTAMP
    WHERE id = v_source_order_id;

    INSERT INTO trade_order (
        id, order_no, task_id, product_id, wealth_account_id, account_rebalance_id,
        original_order_id, original_delivery_id, error_record_id, original_fund_id,
        replacement_fund_id, business_key, order_type, source_type, status,
        reject_reason, submitted_at, created_at, updated_at
    )
    SELECT v_target_order_id,
           v_source_order_no,
           task_id,
           product_id,
           wealth_account_id,
           account_rebalance_id,
           original_order_id,
           original_delivery_id,
           error_record_id,
           original_fund_id,
           replacement_fund_id,
           v_source_business_key,
           order_type,
           source_type,
           status,
           reject_reason,
           submitted_at,
           created_at,
           CURRENT_TIMESTAMP
    FROM trade_order
    WHERE id = v_source_order_id;

    UPDATE trade_order_item
    SET order_id = v_target_order_id,
        updated_at = CURRENT_TIMESTAMP
    WHERE order_id = v_source_order_id;

    UPDATE delivery_order
    SET order_id = v_target_order_id
    WHERE order_id = v_source_order_id;

    UPDATE error_trade_record
    SET order_id = v_target_order_id,
        update_time = CURRENT_TIMESTAMP
    WHERE order_id = v_source_order_id;

    UPDATE error_trade_record
    SET retry_order_id = v_target_order_id,
        update_time = CURRENT_TIMESTAMP
    WHERE retry_order_id = v_source_order_id;

    UPDATE error_handling_task
    SET original_order_id = v_target_order_id,
        updated_at = CURRENT_TIMESTAMP
    WHERE original_order_id = v_source_order_id;

    UPDATE trade_order
    SET original_order_id = v_target_order_id,
        updated_at = CURRENT_TIMESTAMP
    WHERE original_order_id = v_source_order_id;

    UPDATE account_rebalance
    SET trade_order_id = v_target_order_id,
        updated_at = CURRENT_TIMESTAMP
    WHERE trade_order_id = v_source_order_id;

    UPDATE fee_detail
    SET order_id = v_target_order_id,
        updated_at = CURRENT_TIMESTAMP
    WHERE order_id = v_source_order_id;

    UPDATE fee_detail
    SET trade_order_id = v_target_order_id,
        updated_at = CURRENT_TIMESTAMP
    WHERE trade_order_id = v_source_order_id;

    UPDATE transaction_flow
    SET trade_order_id = v_target_order_id,
        updated_at = CURRENT_TIMESTAMP
    WHERE trade_order_id = v_source_order_id;

    UPDATE position_change_log
    SET trade_order_id = v_target_order_id
    WHERE trade_order_id = v_source_order_id;

    UPDATE trade_reconciliation_issue
    SET source_trade_order_id = v_target_order_id,
        updated_at = CURRENT_TIMESTAMP
    WHERE source_trade_order_id = v_source_order_id;

    DELETE FROM trade_order
    WHERE id = v_source_order_id;
END $$;
