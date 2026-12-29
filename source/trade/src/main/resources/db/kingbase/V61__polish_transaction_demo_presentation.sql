-- Final presentation patch for TASK4 transaction demo.
-- Idempotently enrich client_demo cash flows and fixed order fee linkage.

DO $$
DECLARE
    v_account_id BIGINT;
    v_customer_id BIGINT;
    v_product_id BIGINT;
    v_client_order_id BIGINT;
    v_order_id BIGINT;
    v_order_account_id BIGINT;
    v_order_customer_id BIGINT;
    v_order_product_id BIGINT;
    v_fee_flow_id BIGINT;
    v_source_error_id BIGINT;
    v_fixed_error_row RECORD;
    r RECORD;
BEGIN
    SELECT id, customer_id, product_id
    INTO v_account_id, v_customer_id, v_product_id
    FROM wealth_account
    WHERE account_no = 'SHOWWA_PURCHASE_8958'
    ORDER BY id
    LIMIT 1;

    IF v_account_id IS NULL THEN
        RAISE NOTICE 'Skip V61 demo presentation seed because SHOWWA_PURCHASE_8958 is missing.';
        RETURN;
    END IF;

    SELECT id
    INTO v_client_order_id
    FROM trade_order
    WHERE id = 26309
      AND wealth_account_id = v_account_id
    LIMIT 1;

    IF v_client_order_id IS NULL THEN
        SELECT id
        INTO v_client_order_id
        FROM trade_order
        WHERE wealth_account_id = v_account_id
          AND order_type = 'BUY'
        ORDER BY COALESCE(submitted_at, created_at) DESC, id DESC
        LIMIT 1;
    END IF;

    FOR r IN
        SELECT *
        FROM (VALUES
            ('TF202606269901'::TEXT, 'TRANSFER_IN'::TEXT, 100000.000000::NUMERIC, 80000.000000::NUMERIC, 180000.000000::NUMERIC, CURRENT_TIMESTAMP - INTERVAL '7 minutes', '客户银行卡转入演示资金 100,000.00 元。'::TEXT, NULL::BIGINT),
            ('TF202606269902'::TEXT, 'BUY_FREEZE'::TEXT, -1000.000000::NUMERIC, 180000.000000::NUMERIC, 179000.000000::NUMERIC, CURRENT_TIMESTAMP - INTERVAL '6 minutes', '组合买入申请冻结 1,000.00 元。'::TEXT, v_client_order_id),
            ('TF202606269903'::TEXT, 'FEE_DEDUCT'::TEXT, -1.000000::NUMERIC, 179000.000000::NUMERIC, 178999.000000::NUMERIC, CURRENT_TIMESTAMP - INTERVAL '5 minutes', '按 0.10% 申购费率扣收申购费 1.00 元。'::TEXT, v_client_order_id),
            ('TF202606269904'::TEXT, 'BUY_CONFIRM'::TEXT, -1000.000000::NUMERIC, 178999.000000::NUMERIC, 177999.000000::NUMERIC, CURRENT_TIMESTAMP - INTERVAL '4 minutes', '组合买入确认完成 1,000.00 元。'::TEXT, v_client_order_id),
            ('TF202606269905'::TEXT, 'REDEEM_ARRIVE'::TEXT, 5000.000000::NUMERIC, 177999.000000::NUMERIC, 182999.000000::NUMERIC, CURRENT_TIMESTAMP - INTERVAL '3 minutes', '历史赎回到账 5,000.00 元。'::TEXT, NULL::BIGINT),
            ('TF202606269906'::TEXT, 'DIVIDEND'::TEXT, 128.500000::NUMERIC, 182999.000000::NUMERIC, 183127.500000::NUMERIC, CURRENT_TIMESTAMP - INTERVAL '2 minutes', '组合现金分红到账 128.50 元。'::TEXT, NULL::BIGINT),
            ('TF202606269907'::TEXT, 'TRANSFER_OUT'::TEXT, -2000.000000::NUMERIC, 183127.500000::NUMERIC, 181127.500000::NUMERIC, CURRENT_TIMESTAMP - INTERVAL '1 minute', '客户资金转出 2,000.00 元。'::TEXT, NULL::BIGINT)
        ) AS t(flow_no, flow_type, amount, before_amount, after_amount, flow_time, remark, trade_order_id)
    LOOP
        INSERT INTO transaction_flow (
            account_id, customer_id, product_id, trade_order_id, delivery_order_id,
            business_key, source_type, source_id, idempotency_key, flow_no, flow_type,
            amount, before_amount, after_amount, status, flow_time, remark
        )
        VALUES (
            v_account_id,
            v_customer_id,
            v_product_id,
            r.trade_order_id,
            NULL,
            CONCAT('TASK4:PC_FINAL:FLOW:', r.flow_no),
            'CLIENT_SHOWCASE',
            COALESCE(r.trade_order_id, v_account_id),
            CONCAT('TASK4:PC_FINAL:FLOW:', r.flow_no),
            r.flow_no,
            r.flow_type,
            r.amount,
            r.before_amount,
            r.after_amount,
            'SUCCESS',
            r.flow_time,
            r.remark
        )
        ON CONFLICT (flow_no) DO UPDATE
        SET account_id = EXCLUDED.account_id,
            customer_id = EXCLUDED.customer_id,
            product_id = EXCLUDED.product_id,
            trade_order_id = EXCLUDED.trade_order_id,
            business_key = EXCLUDED.business_key,
            source_type = EXCLUDED.source_type,
            source_id = EXCLUDED.source_id,
            idempotency_key = EXCLUDED.idempotency_key,
            flow_type = EXCLUDED.flow_type,
            amount = EXCLUDED.amount,
            before_amount = EXCLUDED.before_amount,
            after_amount = EXCLUDED.after_amount,
            status = EXCLUDED.status,
            flow_time = EXCLUDED.flow_time,
            remark = EXCLUDED.remark,
            updated_at = CURRENT_TIMESTAMP;
    END LOOP;

    SELECT id
    INTO v_fee_flow_id
    FROM transaction_flow
    WHERE flow_no = 'TF202606269903'
    LIMIT 1;

    SELECT o.id, o.wealth_account_id, wa.customer_id, o.product_id
    INTO v_order_id, v_order_account_id, v_order_customer_id, v_order_product_id
    FROM trade_order o
    JOIN wealth_account wa ON wa.id = o.wealth_account_id
    WHERE o.id = 26309
    LIMIT 1;

    IF v_order_id IS NOT NULL THEN
        INSERT INTO fee_detail (
            fee_no, customer_id, account_id, product_id, order_id, trade_order_id, settlement_id,
            transaction_flow_id, delivery_order_id, business_key, source_type, source_id,
            idempotency_key, fee_type, fee_amount, fee_date, fee_rate, calculation_base,
            fee_description, charge_date, status, create_time, remark
        )
        VALUES (
            'SHOWFEE_PC_FINAL_ORDER_26309',
            v_order_customer_id,
            v_order_account_id,
            v_order_product_id,
            v_order_id,
            v_order_id,
            NULL,
            CASE WHEN v_order_account_id = v_account_id THEN v_fee_flow_id ELSE NULL END,
            NULL,
            'TASK4:PC_FINAL:FEE:ORDER:26309',
            'CLIENT_PURCHASE',
            v_order_id,
            'TASK4:PC_FINAL:FEE:ORDER:26309',
            'SUBSCRIPTION_FEE',
            1.000000,
            CURRENT_DATE,
            0.001000,
            1000.000000,
            '按产品申购费率 0.10% 计算，买入 1,000.00 元预计申购费 1.00 元。',
            CURRENT_DATE,
            'CHARGED',
            CURRENT_TIMESTAMP,
            'TASK4 演示费用口径补齐'
        )
        ON CONFLICT (idempotency_key) DO UPDATE
        SET customer_id = EXCLUDED.customer_id,
            account_id = EXCLUDED.account_id,
            product_id = EXCLUDED.product_id,
            order_id = EXCLUDED.order_id,
            trade_order_id = EXCLUDED.trade_order_id,
            transaction_flow_id = EXCLUDED.transaction_flow_id,
            business_key = EXCLUDED.business_key,
            source_type = EXCLUDED.source_type,
            source_id = EXCLUDED.source_id,
            fee_type = EXCLUDED.fee_type,
            fee_amount = EXCLUDED.fee_amount,
            fee_date = EXCLUDED.fee_date,
            fee_rate = EXCLUDED.fee_rate,
            calculation_base = EXCLUDED.calculation_base,
            fee_description = EXCLUDED.fee_description,
            charge_date = EXCLUDED.charge_date,
            status = EXCLUDED.status,
            create_time = EXCLUDED.create_time,
            remark = EXCLUDED.remark,
            updated_at = CURRENT_TIMESTAMP;
    END IF;

    UPDATE wealth_account
    SET available_cash = GREATEST(COALESCE(available_cash, 0), 181127.500000),
        total_asset = GREATEST(COALESCE(total_asset, 0), 181127.500000),
        updated_at = CURRENT_TIMESTAMP
    WHERE id = v_account_id;

    DELETE FROM error_trade_replacement_candidate
    WHERE error_record_id IN (SELECT id FROM error_trade_record WHERE error_no = 'SHOWERR03853' AND id <> 3853);

    DELETE FROM error_trade_handle_log
    WHERE error_record_id IN (SELECT id FROM error_trade_record WHERE error_no = 'SHOWERR03853' AND id <> 3853);

    DELETE FROM error_trade_record
    WHERE error_no = 'SHOWERR03853'
      AND id <> 3853;

    SELECT d.id AS delivery_id,
           d.order_id,
           d.order_item_id,
           o.product_id,
           o.wealth_account_id,
           d.fund_id,
           COALESCE(i.amount, d.confirmed_amount, 1000.000000) AS amount,
           COALESCE(i.share_amount, d.confirmed_share, 1000.000000) AS share_amount,
           (
               SELECT f.id
               FROM fund f
               WHERE f.id <> d.fund_id
               ORDER BY f.id
               LIMIT 1
           ) AS replacement_fund_id
    INTO v_fixed_error_row
    FROM delivery_order d
    JOIN trade_order o ON o.id = d.order_id
    LEFT JOIN trade_order_item i ON i.id = d.order_item_id
    WHERE d.delivery_no LIKE 'SHOWSET%'
      AND d.result IN ('FAILED', 'PARTIAL_SUCCESS')
      AND NOT EXISTS (SELECT 1 FROM error_trade_record e WHERE e.settlement_id = d.id)
    ORDER BY d.id
    LIMIT 1;

    IF NOT FOUND THEN
        RAISE NOTICE 'Skip fixed demo error 3853 because no unbound failed showcase settlement is available.';
    ELSIF EXISTS (SELECT 1 FROM error_trade_record WHERE id = 3853 AND error_no NOT LIKE 'SHOWERR%') THEN
        RAISE NOTICE 'Skip fixed demo error 3853 because the id is occupied by non-showcase data.';
    ELSIF EXISTS (SELECT 1 FROM error_trade_record WHERE id = 3853) THEN
        UPDATE error_trade_record
        SET error_no = 'SHOWERR03853',
            settlement_id = v_fixed_error_row.delivery_id,
            order_id = v_fixed_error_row.order_id,
            order_detail_id = v_fixed_error_row.order_item_id,
            product_id = v_fixed_error_row.product_id,
            account_id = v_fixed_error_row.wealth_account_id,
            original_fund_id = v_fixed_error_row.fund_id,
            error_type = 'CONFIRMATION_FAILED',
            error_reason = '演示差错：交割确认失败或部分确认，需要运营处理。',
            failed_amount = ROUND(v_fixed_error_row.amount * 0.350000, 6),
            failed_share = ROUND(v_fixed_error_row.share_amount * 0.350000, 6),
            handle_status = 'OPEN',
            handle_method = NULL,
            replacement_fund_id = v_fixed_error_row.replacement_fund_id,
            retry_order_id = NULL,
            handler_id = NULL,
            handler_name = NULL,
            handle_opinion = NULL,
            create_time = CURRENT_TIMESTAMP - INTERVAL '30 minutes',
            update_time = CURRENT_TIMESTAMP,
            resolved_at = NULL,
            closed_at = NULL
        WHERE id = 3853;
    ELSE
        INSERT INTO error_trade_record (
            id, error_no, settlement_id, order_id, order_detail_id, product_id, account_id,
            original_fund_id, error_type, error_reason, failed_amount, failed_share,
            handle_status, handle_method, replacement_fund_id, retry_order_id,
            handler_id, handler_name, handle_opinion, create_time, update_time,
            resolved_at, closed_at
        )
        VALUES (
            3853,
            'SHOWERR03853',
            v_fixed_error_row.delivery_id,
            v_fixed_error_row.order_id,
            v_fixed_error_row.order_item_id,
            v_fixed_error_row.product_id,
            v_fixed_error_row.wealth_account_id,
            v_fixed_error_row.fund_id,
            'CONFIRMATION_FAILED',
            '演示差错：交割确认失败或部分确认，需要运营处理。',
            ROUND(v_fixed_error_row.amount * 0.350000, 6),
            ROUND(v_fixed_error_row.share_amount * 0.350000, 6),
            'OPEN',
            NULL,
            v_fixed_error_row.replacement_fund_id,
            NULL,
            NULL,
            NULL,
            NULL,
            CURRENT_TIMESTAMP - INTERVAL '30 minutes',
            CURRENT_TIMESTAMP,
            NULL,
            NULL
        );
    END IF;
END $$;
