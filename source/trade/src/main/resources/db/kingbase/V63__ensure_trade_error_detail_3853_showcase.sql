-- Ensure the final showcase URL /operation/trade-errors/3853 is backed by a real demo error record.

DO $$
DECLARE
    v_target_id BIGINT := 3853;
    v_source_id BIGINT;
BEGIN
    DELETE FROM error_trade_replacement_candidate
    WHERE error_record_id IN (
        SELECT id
        FROM error_trade_record
        WHERE error_no = 'SHOWERR03853'
          AND id <> v_target_id
    );

    DELETE FROM error_trade_handle_log
    WHERE error_record_id IN (
        SELECT id
        FROM error_trade_record
        WHERE error_no = 'SHOWERR03853'
          AND id <> v_target_id
    );

    DELETE FROM error_trade_record
    WHERE error_no = 'SHOWERR03853'
      AND id <> v_target_id;

    IF EXISTS (
        SELECT 1
        FROM error_trade_record
        WHERE id = v_target_id
          AND error_no NOT LIKE 'SHOWERR%'
    ) THEN
        RAISE NOTICE 'Skip fixed demo error 3853 because the id is occupied by non-showcase data.';
        RETURN;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM error_trade_record WHERE id = v_target_id) THEN
        SELECT id
        INTO v_source_id
        FROM error_trade_record
        WHERE error_no LIKE 'SHOWERR%'
        ORDER BY CASE WHEN error_no = 'SHOWERR03693' THEN 0 ELSE 1 END, id
        LIMIT 1;

        IF v_source_id IS NULL THEN
            RAISE NOTICE $msg$跳过固定演示差错 3853：未找到可用的演示差错记录。$msg$;
            RETURN;
        END IF;

        UPDATE error_trade_replacement_candidate
        SET error_record_id = v_target_id
        WHERE error_record_id = v_source_id;

        UPDATE error_trade_handle_log
        SET error_record_id = v_target_id
        WHERE error_record_id = v_source_id;

        UPDATE error_trade_record
        SET id = v_target_id
        WHERE id = v_source_id;
    END IF;

    UPDATE error_trade_record
    SET error_no = 'SHOWERR03853',
        error_type = 'CONFIRMATION_FAILED',
        error_reason = $text$交割确认失败或部分确认，需要运营人员进行差错处理。$text$,
        handle_status = 'OPEN',
        handle_method = NULL,
        retry_order_id = NULL,
        handler_id = NULL,
        handler_name = NULL,
        handle_opinion = NULL,
        update_time = CURRENT_TIMESTAMP,
        resolved_at = NULL,
        closed_at = NULL
    WHERE id = v_target_id;

    DELETE FROM error_trade_replacement_candidate
    WHERE error_record_id = v_target_id;

    INSERT INTO error_trade_replacement_candidate (
        error_record_id, candidate_fund_id, similarity_score, risk_match,
        type_match, liquidity_score, selection_reason, recommended, create_time
    )
    SELECT ranked.error_id,
           ranked.fund_id,
           (96 - ranked.rn * 3)::DECIMAL(10, 2),
           ranked.risk_match,
           ranked.type_match,
           (90 - ranked.rn * 2)::DECIMAL(10, 2),
           CASE
               WHEN ranked.type_match AND ranked.risk_match THEN $text$基金类型相同，风险等级在客户可承受范围内，适合作为替代基金。$text$
               WHEN ranked.type_match THEN $text$基金类型相同，需复核账户风险承受能力后作为替代基金。$text$
               ELSE $text$基金状态可交易且流动性满足要求，可作为人工复核备选方案。$text$
           END,
           ranked.rn <= 3,
           CURRENT_TIMESTAMP + (ranked.rn * INTERVAL '1 minute')
    FROM (
        SELECT e.id AS error_id,
               f.id AS fund_id,
               ROW_NUMBER() OVER (
                   ORDER BY
                       CASE WHEN f.fund_type = original_fund.fund_type THEN 0 ELSE 1 END,
                       ABS(COALESCE(f.risk_level, 0) - COALESCE(original_fund.risk_level, 0)),
                       f.id
               ) AS rn,
               COALESCE(f.risk_level, 0) <= COALESCE(original_fund.risk_level, 0) + 1 AS risk_match,
               f.fund_type = original_fund.fund_type AS type_match
        FROM error_trade_record e
        JOIN fund original_fund ON original_fund.id = e.original_fund_id
        JOIN fund f ON f.id <> e.original_fund_id
                   AND f.status = 1
        WHERE e.id = v_target_id
    ) ranked
    WHERE ranked.rn <= 5;
END $$;
