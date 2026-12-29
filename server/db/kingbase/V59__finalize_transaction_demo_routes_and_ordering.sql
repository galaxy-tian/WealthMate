-- Final transaction demo cleanup for multi-path showcase.
-- This script is intentionally idempotent because Kingbase demo scripts are replayed on startup.

DO $$
DECLARE
    v_customer_id BIGINT;
    v_user_id BIGINT;
    v_product_id BIGINT;
    v_strategy_id BIGINT;
    v_account_id BIGINT;
    v_account_rebalance_id BIGINT;
    v_old_id BIGINT;
    v_new_id BIGINT;
    v_pair RECORD;
    v_task RECORD;
    v_task_numbers TEXT[] := ARRAY[
        'RB202606269901',
        'RB202606269902',
        'RB202606269903',
        'RB202606269904',
        'RB202606269905'
    ];
    v_old_task_numbers TEXT[] := ARRAY[
        'SHOWRT_CLIENT_DEMO_001',
        'SHOWRT_CLIENT_DEMO_002',
        'SHOWRT_CLIENT_DEMO_003',
        'SHOWRT_CLIENT_DEMO_APPROVED',
        'SHOWRT_CLIENT_DEMO_REJECTED'
    ];
BEGIN
    SELECT id INTO v_customer_id
    FROM customer
    WHERE customer_no = 'SHOWC00080';

    v_user_id := NULL;

    SELECT id, strategy_id INTO v_product_id, v_strategy_id
    FROM portfolio_product
    WHERE product_code = 'RA2026003';

    SELECT id INTO v_account_id
    FROM wealth_account
    WHERE account_no = 'SHOWWA_PURCHASE_8958'
       OR (customer_no = 'SHOWC00080' AND product_id = v_product_id AND is_test_data = 0)
    ORDER BY CASE WHEN account_no = 'SHOWWA_PURCHASE_8958' THEN 0 ELSE 1 END, id
    LIMIT 1;

    IF v_customer_id IS NULL OR v_product_id IS NULL OR v_account_id IS NULL THEN
        RAISE NOTICE 'Skip V59 transaction demo cleanup because required client_demo data is missing.';
        RETURN;
    END IF;

    UPDATE wealth_account
    SET available_cash = 180000.000000,
        frozen_amount = 0.000000,
        total_asset = 220000.000000,
        status = 'ACTIVE',
        is_test_data = 0,
        updated_at = CURRENT_TIMESTAMP
    WHERE id = v_account_id;

    DELETE FROM trade_order_item i
    USING trade_order o
    WHERE i.order_id = o.id
      AND (
          o.task_id IN (SELECT id FROM rebalance_task WHERE task_no = ANY(v_task_numbers) OR task_no = ANY(v_old_task_numbers))
          OR o.account_rebalance_id IN (SELECT id FROM account_rebalance WHERE rebalance_no IN ('AR202606269901', 'SHOWAR_CLIENT_DEMO_001'))
      )
      AND COALESCE(o.source_type, o.order_type, '') IN ('ACCOUNT_REBALANCE', 'REBALANCE');

    DELETE FROM trade_order o
    WHERE (
          o.task_id IN (SELECT id FROM rebalance_task WHERE task_no = ANY(v_task_numbers) OR task_no = ANY(v_old_task_numbers))
          OR o.account_rebalance_id IN (SELECT id FROM account_rebalance WHERE rebalance_no IN ('AR202606269901', 'SHOWAR_CLIENT_DEMO_001'))
      )
      AND COALESCE(o.source_type, o.order_type, '') IN ('ACCOUNT_REBALANCE', 'REBALANCE');

    SELECT id INTO v_old_id FROM account_rebalance WHERE rebalance_no = 'SHOWAR_CLIENT_DEMO_001';
    SELECT id INTO v_new_id FROM account_rebalance WHERE rebalance_no = 'AR202606269901';

    IF v_old_id IS NOT NULL AND v_new_id IS NULL THEN
        UPDATE account_rebalance
        SET rebalance_no = 'AR202606269901'
        WHERE id = v_old_id;
        v_account_rebalance_id := v_old_id;
    ELSIF v_new_id IS NOT NULL THEN
        v_account_rebalance_id := v_new_id;
        IF v_old_id IS NOT NULL AND v_old_id <> v_new_id THEN
            DELETE FROM account_rebalance_snapshot WHERE account_rebalance_id = v_old_id;
            DELETE FROM account_rebalance_detail WHERE account_rebalance_id = v_old_id;
            DELETE FROM account_rebalance WHERE id = v_old_id;
        END IF;
    ELSE
        INSERT INTO account_rebalance (
            rebalance_no, account_id, customer_id, product_id, strategy_id, rebalance_reason,
            total_asset, available_amount, before_risk_level, after_risk_level, max_deviation,
            estimated_buy_amount, estimated_sell_amount, estimated_fee, creator_name,
            status, created_at, updated_at
        )
        VALUES (
            'AR202606269901', v_account_id, v_customer_id, v_product_id, v_strategy_id,
            'Account holding deviation generated rebalance suggestion',
            220000.000000, 180000.000000, 'MEDIUM_HIGH', 'MEDIUM_HIGH', 0.082000,
            16800.000000, 12600.000000, 58.800000, 'Advisor',
            'ANALYZED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP
        )
        RETURNING id INTO v_account_rebalance_id;
    END IF;

    UPDATE account_rebalance
    SET account_id = v_account_id,
        customer_id = v_customer_id,
        product_id = v_product_id,
        strategy_id = v_strategy_id,
        rebalance_reason = 'Account holding deviation generated rebalance suggestion',
        total_asset = 220000.000000,
        available_amount = 180000.000000,
        before_risk_level = 'MEDIUM_HIGH',
        after_risk_level = 'MEDIUM_HIGH',
        max_deviation = 0.082000,
        estimated_buy_amount = 16800.000000,
        estimated_sell_amount = 12600.000000,
        estimated_fee = 58.800000,
        creator_name = 'Advisor',
        confirmer_name = NULL,
        confirm_opinion = NULL,
        status = 'ANALYZED',
        trade_order_id = NULL,
        updated_at = CURRENT_TIMESTAMP,
        confirmed_at = NULL,
        completed_at = NULL
    WHERE id = v_account_rebalance_id;

    FOR v_pair IN
        SELECT *
        FROM (VALUES
            ('SHOWRT_CLIENT_DEMO_001'::TEXT, 'RB202606269901'::TEXT),
            ('SHOWRT_CLIENT_DEMO_002'::TEXT, 'RB202606269902'::TEXT),
            ('SHOWRT_CLIENT_DEMO_003'::TEXT, 'RB202606269903'::TEXT),
            ('SHOWRT_CLIENT_DEMO_APPROVED'::TEXT, 'RB202606269904'::TEXT),
            ('SHOWRT_CLIENT_DEMO_REJECTED'::TEXT, 'RB202606269905'::TEXT)
        ) AS pairs(old_no, new_no)
    LOOP
        SELECT id INTO v_old_id FROM rebalance_task WHERE task_no = v_pair.old_no;
        SELECT id INTO v_new_id FROM rebalance_task WHERE task_no = v_pair.new_no;

        IF v_old_id IS NOT NULL AND v_new_id IS NULL THEN
            UPDATE rebalance_task
            SET task_no = v_pair.new_no
            WHERE id = v_old_id;
        ELSIF v_old_id IS NOT NULL AND v_new_id IS NOT NULL AND v_old_id <> v_new_id THEN
            DELETE FROM rebalance_approval_log WHERE task_id = v_old_id;
            DELETE FROM rebalance_comparison_snapshot WHERE task_id = v_old_id;
            DELETE FROM rebalance_task_detail WHERE task_id = v_old_id;
            DELETE FROM rebalance_task_account WHERE task_id = v_old_id;
            DELETE FROM rebalance_task WHERE id = v_old_id;
        END IF;
    END LOOP;

    DELETE FROM rebalance_approval_log
    WHERE task_id IN (SELECT id FROM rebalance_task WHERE task_no = ANY(v_task_numbers));

    FOR v_task IN
        SELECT *
        FROM (VALUES
            ('RB202606269901'::TEXT, 'Lin Xiaoyu RA2026003 pending rebalance'::TEXT, 'PENDING_APPROVAL'::TEXT, 'PENDING_APPROVAL'::TEXT, NULL::TEXT, NULL::TEXT, NULL::TEXT),
            ('RB202606269902'::TEXT, 'Lin Xiaoyu RA2026003 pending rebalance backup 1'::TEXT, 'PENDING_APPROVAL'::TEXT, 'PENDING_APPROVAL'::TEXT, NULL::TEXT, NULL::TEXT, NULL::TEXT),
            ('RB202606269903'::TEXT, 'Lin Xiaoyu RA2026003 pending rebalance backup 2'::TEXT, 'PENDING_APPROVAL'::TEXT, 'PENDING_APPROVAL'::TEXT, NULL::TEXT, NULL::TEXT, NULL::TEXT),
            ('RB202606269904'::TEXT, 'Lin Xiaoyu RA2026003 approved rebalance'::TEXT, 'APPROVED'::TEXT, 'APPROVED'::TEXT, NULL::TEXT, 'RA202606269901'::TEXT, 'Approved after reviewing account deviation and rebalance suggestion.'::TEXT),
            ('RB202606269905'::TEXT, 'Lin Xiaoyu RA2026003 rejected rebalance'::TEXT, 'REJECTED'::TEXT, 'REJECTED'::TEXT, 'Risk exposure explanation is insufficient.'::TEXT, 'RA202606269902'::TEXT, 'Risk exposure explanation is insufficient; please resubmit with target-weight evidence.'::TEXT)
        ) AS seed(task_no, task_name, task_status, status, reject_reason, approval_no, approval_opinion)
    LOOP
        INSERT INTO rebalance_task (
            task_no, task_name, product_id, strategy_id, source_type, task_status,
            trigger_reason, status, total_asset, estimated_buy_amount, estimated_sell_amount,
            estimated_fee, operator_name, reject_reason, created_at, updated_at, create_time, update_time
        )
        VALUES (
            v_task.task_no, v_task.task_name, v_product_id, v_strategy_id, 'ACCOUNT_DEVIATION',
            v_task.task_status, 'Account holding deviation generated rebalance suggestion', v_task.status,
            220000.000000, 16800.000000, 12600.000000, 58.800000,
            'Advisor', v_task.reject_reason, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP,
            CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP
        )
        ON CONFLICT (task_no) DO UPDATE
        SET task_name = EXCLUDED.task_name,
            product_id = EXCLUDED.product_id,
            strategy_id = EXCLUDED.strategy_id,
            source_type = EXCLUDED.source_type,
            task_status = EXCLUDED.task_status,
            trigger_reason = EXCLUDED.trigger_reason,
            status = EXCLUDED.status,
            total_asset = EXCLUDED.total_asset,
            estimated_buy_amount = EXCLUDED.estimated_buy_amount,
            estimated_sell_amount = EXCLUDED.estimated_sell_amount,
            estimated_fee = EXCLUDED.estimated_fee,
            operator_name = EXCLUDED.operator_name,
            reject_reason = EXCLUDED.reject_reason,
            confirm_time = CASE WHEN EXCLUDED.status = 'PENDING_APPROVAL' THEN NULL ELSE CURRENT_TIMESTAMP END,
            complete_time = NULL,
            approved_by = CASE WHEN EXCLUDED.status = 'PENDING_APPROVAL' THEN NULL ELSE v_user_id END,
            approved_at = CASE WHEN EXCLUDED.status = 'PENDING_APPROVAL' THEN NULL ELSE CURRENT_TIMESTAMP END,
            updated_at = CURRENT_TIMESTAMP,
            update_time = CURRENT_TIMESTAMP
        RETURNING id INTO v_new_id;

        INSERT INTO rebalance_task_account (task_id, wealth_account_id, status, created_at)
        VALUES (
            v_new_id,
            v_account_id,
            CASE
                WHEN v_task.status = 'APPROVED' THEN 'CONFIRMED'
                WHEN v_task.status = 'REJECTED' THEN 'TERMINATED'
                ELSE 'MATCHED'
            END,
            CURRENT_TIMESTAMP
        )
        ON CONFLICT (task_id, wealth_account_id) DO UPDATE
        SET status = EXCLUDED.status;

        IF v_task.approval_no IS NOT NULL THEN
            INSERT INTO rebalance_approval_log (
                task_id, approval_no, approval_role, before_status, after_status,
                approval_result, approval_opinion, approver_id, approver_name,
                approval_time, create_time
            )
            VALUES (
                v_new_id, v_task.approval_no, 'Risk Officer', 'PENDING_APPROVAL', v_task.status,
                v_task.status, v_task.approval_opinion, v_user_id, 'Risk Officer',
                CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
            )
            ON CONFLICT (approval_no) DO UPDATE
            SET task_id = EXCLUDED.task_id,
                approval_role = EXCLUDED.approval_role,
                before_status = EXCLUDED.before_status,
                after_status = EXCLUDED.after_status,
                approval_result = EXCLUDED.approval_result,
                approval_opinion = EXCLUDED.approval_opinion,
                approver_id = EXCLUDED.approver_id,
                approver_name = EXCLUDED.approver_name,
                approval_time = EXCLUDED.approval_time,
                create_time = EXCLUDED.create_time;
        END IF;
    END LOOP;
END $$;

DO $$
BEGIN
    UPDATE error_trade_record
    SET handle_status = 'PENDING',
        handle_method = NULL,
        retry_order_id = NULL,
        handler_id = NULL,
        handler_name = NULL,
        handle_opinion = NULL,
        update_time = CURRENT_TIMESTAMP,
        resolved_at = NULL,
        closed_at = NULL
    WHERE error_no LIKE 'SHOWERR%';

    UPDATE error_handling_task
    SET status = 'PENDING',
        updated_at = CURRENT_TIMESTAMP
    WHERE error_task_no LIKE 'SHOWEHT%';

    UPDATE trade_reconciliation_issue
    SET status = 'OPEN',
        last_reviewed_at = NULL,
        resolution_note = NULL,
        updated_at = CURRENT_TIMESTAMP
    WHERE issue_code LIKE 'SHOWRC%';
END $$;
