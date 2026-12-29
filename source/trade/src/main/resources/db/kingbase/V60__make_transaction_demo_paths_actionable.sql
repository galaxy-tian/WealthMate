-- Make A/B/C transaction demo paths directly actionable.
-- Idempotent patch for Kingbase demo startup and manual reset.

DO $$
DECLARE
    v_customer_id BIGINT;
    v_reason TEXT := '账户持仓与目标组合存在偏离，系统已根据目标权重生成调仓建议。';
BEGIN
    SELECT id INTO v_customer_id
    FROM customer
    WHERE customer_no = 'SHOWC00080';

    IF v_customer_id IS NOT NULL THEN
        UPDATE customer
        SET risk_level = 'MEDIUM_HIGH',
            status = 'ACTIVE',
            updated_at = CURRENT_TIMESTAMP
        WHERE id = v_customer_id;

        INSERT INTO customer_risk_assessment (
            customer_id, batch_no, total_score, risk_level, assess_time, expire_time, status, created_at, updated_at
        )
        VALUES (
            v_customer_id,
            'SHOWRISK_PURCHASE_8958',
            82.000000,
            'MEDIUM_HIGH',
            CURRENT_TIMESTAMP - INTERVAL '1 day',
            CURRENT_TIMESTAMP + INTERVAL '365 days',
            'VALID',
            CURRENT_TIMESTAMP,
            CURRENT_TIMESTAMP
        )
        ON CONFLICT (batch_no) DO UPDATE
        SET customer_id = EXCLUDED.customer_id,
            total_score = EXCLUDED.total_score,
            risk_level = EXCLUDED.risk_level,
            assess_time = EXCLUDED.assess_time,
            expire_time = EXCLUDED.expire_time,
            status = EXCLUDED.status,
            updated_at = CURRENT_TIMESTAMP;

        DELETE FROM customer_kyc_answer
        WHERE customer_id = v_customer_id
          AND batch_no = 'SHOWRISK_PURCHASE_8958';

        INSERT INTO customer_kyc_answer (
            customer_id, question_id, option_id, answer_text, batch_no, answered_at, created_at, updated_at
        )
        SELECT
            v_customer_id,
            q.id,
            o.id,
            o.option_text,
            'SHOWRISK_PURCHASE_8958',
            CURRENT_TIMESTAMP - INTERVAL '1 day',
            CURRENT_TIMESTAMP,
            CURRENT_TIMESTAMP
        FROM customer_kyc_question q
        JOIN customer_kyc_option o ON o.question_id = q.id
        WHERE q.status = 'ACTIVE'
          AND COALESCE(q.test_data, false) = false
          AND q.questionnaire_code = 'RISK_ASSESSMENT_FORMAL_2026'
          AND q.effective_from IS NOT NULL
          AND q.effective_from <= CURRENT_TIMESTAMP
          AND (q.effective_to IS NULL OR q.effective_to > CURRENT_TIMESTAMP)
          AND o.status = 'ACTIVE'
          AND o.option_code = CONCAT(q.question_code, '_C')
        ORDER BY q.sort_no;
    END IF;

    UPDATE account_rebalance
    SET rebalance_reason = v_reason,
        creator_name = '投顾人员',
        updated_at = CURRENT_TIMESTAMP
    WHERE rebalance_no = 'AR202606269901';

    UPDATE account_rebalance_detail d
    SET adjustment_reason = CASE
            WHEN d.adjustment_direction = 'BUY' THEN '当前权重低于目标权重，建议买入补足配置。'
            WHEN d.adjustment_direction = 'SELL' THEN '当前权重高于目标权重，建议卖出降低偏离。'
            ELSE '当前权重与目标权重接近，保持观察。'
        END
    WHERE d.account_rebalance_id IN (
        SELECT id FROM account_rebalance WHERE rebalance_no = 'AR202606269901'
    );

    UPDATE rebalance_task
    SET task_name = CASE task_no
            WHEN 'RB202606269901' THEN '林晓雨成长进取科技组合待审批调仓'
            WHEN 'RB202606269902' THEN '林晓雨成长进取科技组合待审批调仓备用一'
            WHEN 'RB202606269903' THEN '林晓雨成长进取科技组合待审批调仓备用二'
            WHEN 'RB202606269904' THEN '林晓雨成长进取科技组合已通过调仓'
            WHEN 'RB202606269905' THEN '林晓雨成长进取科技组合已驳回调仓'
            ELSE task_name
        END,
        trigger_reason = v_reason,
        operator_name = '投顾人员',
        reject_reason = CASE WHEN status = 'REJECTED' THEN '风险暴露说明不足，需补充目标权重调整依据后重新提交。' ELSE reject_reason END,
        updated_at = CURRENT_TIMESTAMP,
        update_time = CURRENT_TIMESTAMP
    WHERE task_no IN ('RB202606269901', 'RB202606269902', 'RB202606269903', 'RB202606269904', 'RB202606269905');

    UPDATE rebalance_task_detail d
    SET reason = CASE
            WHEN COALESCE(d.adjustment_direction, d.trade_direction) = 'BUY' THEN '当前权重低于目标权重，建议买入补足配置。'
            WHEN COALESCE(d.adjustment_direction, d.trade_direction) = 'SELL' THEN '当前权重高于目标权重，建议卖出降低偏离。'
            ELSE '当前权重与目标权重接近，保持观察。'
        END,
        updated_at = CURRENT_TIMESTAMP
    WHERE d.task_id IN (
        SELECT id FROM rebalance_task
        WHERE task_no IN ('RB202606269901', 'RB202606269902', 'RB202606269903', 'RB202606269904', 'RB202606269905')
    );

    UPDATE rebalance_approval_log
    SET approval_role = '风控人员',
        approver_name = '风控人员',
        approval_opinion = CASE
            WHEN approval_result = 'REJECTED' THEN '风险暴露说明不足，需补充目标权重调整依据后重新提交。'
            ELSE '审批通过，账户偏离清晰且调仓建议完整，同意进入后续交易生成流程。'
        END
    WHERE task_id IN (
        SELECT id FROM rebalance_task
        WHERE task_no IN ('RB202606269904', 'RB202606269905')
    );
END $$;

DO $$
BEGIN
    UPDATE error_trade_record
    SET handle_status = 'OPEN',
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
