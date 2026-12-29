-- Complete and reset the client_demo rebalance approval showcase data.
-- Idempotent by SHOWRT_CLIENT_DEMO* business keys. It only touches showcase tasks/logs.

DO $$
DECLARE
    v_customer_id BIGINT;
    v_user_id BIGINT;
    v_product_id BIGINT;
    v_strategy_id BIGINT;
    v_account_id BIGINT;
    v_task_id BIGINT;
    v_account_rebalance_id BIGINT;
    v_task RECORD;
    v_holding RECORD;
BEGIN
    SELECT id INTO v_customer_id
    FROM customer
    WHERE customer_no = 'SHOWC00080';

    SELECT id INTO v_user_id
    FROM sys_user
    WHERE username = 'client_demo';

    SELECT id, strategy_id INTO v_product_id, v_strategy_id
    FROM portfolio_product
    WHERE product_code = 'RA2026003';

    SELECT id INTO v_account_id
    FROM wealth_account
    WHERE account_no = 'SHOWWA_PURCHASE_8958';

    IF v_customer_id IS NULL OR v_product_id IS NULL OR v_account_id IS NULL THEN
        RAISE NOTICE 'Skip V58 rebalance showcase seed because required client_demo data is missing.';
        RETURN;
    END IF;

    INSERT INTO account_rebalance (
        rebalance_no, account_id, customer_id, product_id, strategy_id, rebalance_reason,
        total_asset, available_amount, before_risk_level, after_risk_level, max_deviation,
        estimated_buy_amount, estimated_sell_amount, estimated_fee, creator_name,
        confirmer_name, confirm_opinion, status, created_at, updated_at, confirmed_at, completed_at
    )
    VALUES (
        'SHOWAR_CLIENT_DEMO_001', v_account_id, v_customer_id, v_product_id, v_strategy_id,
        '客户账户持仓偏离目标组合，生成调仓建议',
        168560.120000, 128560.120000, 'MEDIUM_HIGH', 'MEDIUM_HIGH', 0.082000,
        16800.000000, 12600.000000, 58.800000, '投顾经理',
        NULL, NULL, 'ANALYZED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP, NULL, NULL
    )
    ON CONFLICT (rebalance_no) DO UPDATE
    SET account_id = EXCLUDED.account_id,
        customer_id = EXCLUDED.customer_id,
        product_id = EXCLUDED.product_id,
        strategy_id = EXCLUDED.strategy_id,
        rebalance_reason = EXCLUDED.rebalance_reason,
        total_asset = EXCLUDED.total_asset,
        available_amount = EXCLUDED.available_amount,
        before_risk_level = EXCLUDED.before_risk_level,
        after_risk_level = EXCLUDED.after_risk_level,
        max_deviation = EXCLUDED.max_deviation,
        estimated_buy_amount = EXCLUDED.estimated_buy_amount,
        estimated_sell_amount = EXCLUDED.estimated_sell_amount,
        estimated_fee = EXCLUDED.estimated_fee,
        creator_name = EXCLUDED.creator_name,
        status = EXCLUDED.status,
        updated_at = CURRENT_TIMESTAMP
    RETURNING id INTO v_account_rebalance_id;

    SELECT id INTO v_account_rebalance_id
    FROM account_rebalance
    WHERE rebalance_no = 'SHOWAR_CLIENT_DEMO_001';

    FOR v_holding IN
        SELECT ph.fund_id, ph.target_weight, ph.sort_no
        FROM portfolio_holding ph
        WHERE ph.product_id = v_product_id
        ORDER BY ph.sort_no, ph.fund_id
        LIMIT 4
    LOOP
        INSERT INTO account_rebalance_detail (
            account_rebalance_id, fund_id, standard_weight, current_weight, weight_deviation,
            current_market_value, target_market_value, adjustment_direction, adjustment_amount,
            estimated_share, adjustment_reason, create_time
        )
        SELECT
            v_account_rebalance_id,
            v_holding.fund_id,
            v_holding.target_weight,
            GREATEST(v_holding.target_weight - 0.035000 + v_holding.sort_no * 0.006000, 0),
            v_holding.target_weight - GREATEST(v_holding.target_weight - 0.035000 + v_holding.sort_no * 0.006000, 0),
            ROUND(168560.120000 * GREATEST(v_holding.target_weight - 0.035000 + v_holding.sort_no * 0.006000, 0), 6),
            ROUND(168560.120000 * v_holding.target_weight, 6),
            CASE WHEN MOD(v_holding.sort_no, 2) = 0 THEN 'SELL' ELSE 'BUY' END,
            ROUND(168560.120000 * ABS(v_holding.target_weight - GREATEST(v_holding.target_weight - 0.035000 + v_holding.sort_no * 0.006000, 0)), 6),
            NULL,
            '账户持仓与目标权重存在偏离，建议按目标组合权重调仓',
            CURRENT_TIMESTAMP
        WHERE NOT EXISTS (
            SELECT 1
            FROM account_rebalance_detail d
            WHERE d.account_rebalance_id = v_account_rebalance_id
              AND d.fund_id = v_holding.fund_id
        );
    END LOOP;

    FOR v_task IN
        SELECT *
        FROM (VALUES
            ('SHOWRT_CLIENT_DEMO_001'::TEXT, '林晓雨成长进取科技组合待审批调仓'::TEXT, 'PENDING_APPROVAL'::TEXT, 'PENDING_APPROVAL'::TEXT, NULL::TEXT, 0::INT, NULL::TEXT, NULL::TEXT),
            ('SHOWRT_CLIENT_DEMO_002'::TEXT, '林晓雨成长进取科技组合待审批调仓备用一'::TEXT, 'PENDING_APPROVAL'::TEXT, 'PENDING_APPROVAL'::TEXT, NULL::TEXT, 1::INT, NULL::TEXT, NULL::TEXT),
            ('SHOWRT_CLIENT_DEMO_003'::TEXT, '林晓雨成长进取科技组合待审批调仓备用二'::TEXT, 'PENDING_APPROVAL'::TEXT, 'PENDING_APPROVAL'::TEXT, NULL::TEXT, 2::INT, NULL::TEXT, NULL::TEXT),
            ('SHOWRT_CLIENT_DEMO_APPROVED'::TEXT, '林晓雨成长进取科技组合已通过调仓'::TEXT, 'APPROVED'::TEXT, 'APPROVED'::TEXT, NULL::TEXT, 3::INT, 'SHOWRAL_CLIENT_DEMO_APPROVED'::TEXT, '审批通过，账户偏离清晰且调仓建议完整，同意进入后续交易生成流程。'::TEXT),
            ('SHOWRT_CLIENT_DEMO_REJECTED'::TEXT, '林晓雨成长进取科技组合已驳回调仓'::TEXT, 'REJECTED'::TEXT, 'REJECTED'::TEXT, '风险暴露说明不足，需补充调仓依据。'::TEXT, 4::INT, 'SHOWRAL_CLIENT_DEMO_REJECTED'::TEXT, '风险暴露说明不足，需补充目标权重调整依据后重新提交。'::TEXT)
        ) AS seed(task_no, task_name, task_status, status, reject_reason, day_offset, approval_no, approval_opinion)
    LOOP
        INSERT INTO rebalance_task (
            task_no, task_name, product_id, strategy_id, source_type, task_status,
            trigger_reason, status, total_asset, estimated_buy_amount, estimated_sell_amount,
            estimated_fee, operator_name, confirm_time, complete_time, approved_by, approved_at,
            reject_reason, created_at, updated_at, create_time, update_time
        )
        VALUES (
            v_task.task_no,
            v_task.task_name,
            v_product_id,
            v_strategy_id,
            'ACCOUNT_DEVIATION',
            v_task.task_status,
            '客户账户持仓偏离目标组合，生成调仓建议',
            v_task.status,
            168560.120000,
            16800.000000,
            12600.000000,
            58.800000,
            '投顾经理',
            CASE WHEN v_task.status = 'PENDING_APPROVAL' THEN NULL ELSE CURRENT_TIMESTAMP - (v_task.day_offset * INTERVAL '1 day') END,
            NULL,
            CASE WHEN v_task.status = 'PENDING_APPROVAL' THEN NULL ELSE v_user_id END,
            CASE WHEN v_task.status = 'PENDING_APPROVAL' THEN NULL ELSE CURRENT_TIMESTAMP - (v_task.day_offset * INTERVAL '1 day') END,
            v_task.reject_reason,
            CURRENT_TIMESTAMP - ((v_task.day_offset + 1) * INTERVAL '1 day'),
            CURRENT_TIMESTAMP,
            CURRENT_TIMESTAMP - ((v_task.day_offset + 1) * INTERVAL '1 day'),
            CURRENT_TIMESTAMP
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
            confirm_time = EXCLUDED.confirm_time,
            complete_time = EXCLUDED.complete_time,
            approved_by = EXCLUDED.approved_by,
            approved_at = EXCLUDED.approved_at,
            reject_reason = EXCLUDED.reject_reason,
            updated_at = CURRENT_TIMESTAMP,
            update_time = CURRENT_TIMESTAMP
        RETURNING id INTO v_task_id;

        SELECT id INTO v_task_id
        FROM rebalance_task
        WHERE task_no = v_task.task_no;

        INSERT INTO rebalance_task_account (task_id, wealth_account_id, status, created_at)
        VALUES (
            v_task_id,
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

        FOR v_holding IN
            SELECT ph.fund_id, ph.target_weight, ph.sort_no
            FROM portfolio_holding ph
            WHERE ph.product_id = v_product_id
            ORDER BY ph.sort_no, ph.fund_id
            LIMIT 4
        LOOP
            INSERT INTO rebalance_task_detail (
                task_id, fund_id, old_weight, new_weight, diff_weight,
                trade_direction, estimate_amount, created_at, updated_at
            )
            VALUES (
                v_task_id,
                v_holding.fund_id,
                GREATEST(v_holding.target_weight - 0.040000 + v_holding.sort_no * 0.005000, 0),
                v_holding.target_weight,
                v_holding.target_weight - GREATEST(v_holding.target_weight - 0.040000 + v_holding.sort_no * 0.005000, 0),
                CASE WHEN MOD(v_holding.sort_no, 2) = 0 THEN 'SELL' ELSE 'BUY' END,
                ROUND(168560.120000 * ABS(v_holding.target_weight - GREATEST(v_holding.target_weight - 0.040000 + v_holding.sort_no * 0.005000, 0)), 6),
                CURRENT_TIMESTAMP,
                CURRENT_TIMESTAMP
            )
            ON CONFLICT (task_id, fund_id) DO UPDATE
            SET old_weight = EXCLUDED.old_weight,
                new_weight = EXCLUDED.new_weight,
                diff_weight = EXCLUDED.diff_weight,
                trade_direction = EXCLUDED.trade_direction,
                estimate_amount = EXCLUDED.estimate_amount,
                updated_at = CURRENT_TIMESTAMP;
        END LOOP;

        IF v_task.status = 'PENDING_APPROVAL' THEN
            DELETE FROM rebalance_approval_log
            WHERE task_id = v_task_id;
        ELSE
            INSERT INTO rebalance_approval_log (
                task_id, approval_no, approval_role, before_status, after_status,
                approval_result, approval_opinion, approver_id, approver_name,
                approval_time, create_time
            )
            VALUES (
                v_task_id,
                v_task.approval_no,
                '风控人员',
                'PENDING_APPROVAL',
                v_task.status,
                v_task.status,
                v_task.approval_opinion,
                v_user_id,
                '风控人员',
                CURRENT_TIMESTAMP - (v_task.day_offset * INTERVAL '1 day'),
                CURRENT_TIMESTAMP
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
