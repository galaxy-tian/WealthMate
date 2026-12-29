-- TASK4 follow-up demo data polish.
-- Keep V54 immutable for Flyway checksum compatibility; this migration is idempotent.

DO $$
DECLARE
    v_i INTEGER;
    v_day INTEGER;
    v_strategy_id BIGINT;
    v_account_id BIGINT;
    v_total_asset NUMERIC(20, 6);
    v_available_cash NUMERIC(20, 6);
    v_frozen_amount NUMERIC(20, 6);
    v_surnames TEXT[] := ARRAY['李','王','陈','刘','赵','周','吴','孙','黄','林','何','郭','马','罗','梁','宋','郑','谢','韩','唐'];
    v_given_names TEXT[] := ARRAY['思涵','启航','若琳','嘉宁','子昂','雨桐','景辰','语晨','嘉木','予安','若曦','星禾','南星','予宁','景和','知夏','清越','嘉树','晨曦','若楠'];
BEGIN
    FOR v_i IN 1..20 LOOP
        UPDATE wealth_account
        SET customer_name = CONCAT(
                v_surnames[1 + MOD(v_i - 1, array_length(v_surnames, 1))],
                v_given_names[1 + MOD(v_i * 5 - 1, array_length(v_given_names, 1))]
            ),
            updated_at = CURRENT_TIMESTAMP
        WHERE account_no = CONCAT('SHOWWA_CLI', LPAD(v_i::TEXT, 3, '0'));
    END LOOP;

    FOR v_i IN 1..100 LOOP
        IF v_i <= 80 THEN
            SELECT id, total_asset, available_cash, frozen_amount
            INTO v_account_id, v_total_asset, v_available_cash, v_frozen_amount
            FROM wealth_account
            WHERE account_no = CONCAT('SHOWWA', LPAD(v_i::TEXT, 5, '0'));
        ELSE
            SELECT id, total_asset, available_cash, frozen_amount
            INTO v_account_id, v_total_asset, v_available_cash, v_frozen_amount
            FROM wealth_account
            WHERE account_no = CONCAT('SHOWWA_CLI', LPAD((v_i - 80)::TEXT, 3, '0'));
        END IF;

        IF v_account_id IS NOT NULL THEN
            FOR v_day IN 0..29 LOOP
                UPDATE wealth_account_asset
                SET total_asset = ROUND(v_total_asset - v_day * (18 + MOD(v_i, 9)) + MOD(v_day + v_i, 7) * 360 - CASE WHEN MOD(v_day + v_i, 11) = 0 THEN 1800 ELSE 0 END + CASE WHEN MOD(v_day + v_i, 13) = 0 THEN 1200 ELSE 0 END, 6),
                    market_value = ROUND(v_total_asset - v_available_cash - v_frozen_amount - v_day * (16 + MOD(v_i, 7)) + MOD(v_day + v_i, 6) * 220 - CASE WHEN MOD(v_day + v_i, 11) = 0 THEN 900 ELSE 0 END, 6),
                    daily_income = ROUND(28 + MOD(v_day + v_i, 13) * 6.8 - CASE WHEN MOD(v_day + v_i, 17) = 0 THEN 35 ELSE 0 END + CASE WHEN MOD(v_day + v_i, 9) = 0 THEN 18 ELSE 0 END, 6),
                    updated_at = CURRENT_TIMESTAMP
                WHERE account_id = v_account_id
                  AND asset_date = DATE '2026-06-24' - (v_day * INTERVAL '1 day');
            END LOOP;
        END IF;
    END LOOP;

    DELETE FROM strategy_warning_handle_log l USING strategy_warning w
    WHERE l.warning_id = w.id
      AND w.warning_no LIKE 'SHOWSW%';
    DELETE FROM strategy_warning WHERE warning_no LIKE 'SHOWSW%';

    FOR v_i IN 1..60 LOOP
        SELECT id INTO v_strategy_id
        FROM strategy
        WHERE strategy_code = CONCAT('SHOWSTRAT', LPAD((1 + MOD(v_i - 1, 5))::TEXT, 3, '0'));

        INSERT INTO strategy_warning (
            warning_no, strategy_id, monitor_rule_id, warning_type, warning_level,
            warning_title, warning_content, warning_message, metric_value, threshold_value,
            warning_status, status, trigger_time, warning_time, handler_name,
            handled_at, handle_opinion, created_at, updated_at, create_time, update_time
        )
        VALUES (
            CONCAT('SHOWSW', LPAD(v_i::TEXT, 5, '0')),
            v_strategy_id,
            NULL,
            CASE MOD(v_i, 8)
                WHEN 0 THEN 'DRAWDOWN_LIMIT'
                WHEN 1 THEN 'ASSET_DEVIATION'
                WHEN 2 THEN 'FUND_CONCENTRATION'
                WHEN 3 THEN 'INDUSTRY_CONCENTRATION'
                WHEN 4 THEN 'CASH_SHORTAGE'
                WHEN 5 THEN 'VOLATILITY_LIMIT'
                WHEN 6 THEN 'RETURN_DROP'
                ELSE 'REBALANCE_REQUIRED'
            END,
            CASE MOD(v_i, 5)
                WHEN 0 THEN 'CRITICAL'
                WHEN 1 THEN 'HIGH'
                WHEN 2 THEN 'MEDIUM'
                WHEN 3 THEN 'LOW'
                ELSE 'INFO'
            END,
            CONCAT('演示策略风险预警 ', LPAD(v_i::TEXT, 2, '0')),
            '演示数据：策略指标出现阶段性波动，用于展示风险预警趋势、等级分布和处理状态。',
            '演示数据：策略指标出现阶段性波动，用于展示风险预警趋势、等级分布和处理状态。',
            ROUND((0.025000 + MOD(v_i * 7, 23) * 0.006000)::NUMERIC, 6),
            ROUND((0.030000 + MOD(v_i, 7) * 0.004000)::NUMERIC, 6),
            CASE MOD(v_i, 6)
                WHEN 0 THEN 'OPEN'
                WHEN 1 THEN 'ACKNOWLEDGED'
                WHEN 2 THEN 'PROCESSING'
                WHEN 3 THEN 'RESOLVED'
                WHEN 4 THEN 'CLOSED'
                ELSE 'IGNORED'
            END,
            CASE MOD(v_i, 6)
                WHEN 0 THEN 'OPEN'
                WHEN 1 THEN 'ACKNOWLEDGED'
                WHEN 2 THEN 'PROCESSING'
                WHEN 3 THEN 'RESOLVED'
                WHEN 4 THEN 'CLOSED'
                ELSE 'IGNORED'
            END,
            DATE '2026-06-16' + (MOD(v_i, 10) * INTERVAL '1 day') + ((8 + MOD(v_i, 9)) * INTERVAL '1 hour'),
            DATE '2026-06-16' + (MOD(v_i, 10) * INTERVAL '1 day') + ((8 + MOD(v_i, 9)) * INTERVAL '1 hour'),
            CASE WHEN MOD(v_i, 3) = 0 THEN '风险经理' WHEN MOD(v_i, 3) = 1 THEN '投资顾问' ELSE '运营经理' END,
            CASE WHEN MOD(v_i, 6) IN (1, 2, 3, 4, 5) THEN DATE '2026-06-16' + (MOD(v_i, 10) * INTERVAL '1 day') + ((10 + MOD(v_i, 9)) * INTERVAL '1 hour') ELSE NULL END,
            CASE WHEN MOD(v_i, 6) IN (1, 2, 3, 4, 5) THEN '已记录处理意见，继续跟踪策略风险暴露。' ELSE NULL END,
            DATE '2026-06-16' + (MOD(v_i, 10) * INTERVAL '1 day') + ((8 + MOD(v_i, 9)) * INTERVAL '1 hour'),
            CURRENT_TIMESTAMP,
            DATE '2026-06-16' + (MOD(v_i, 10) * INTERVAL '1 day') + ((8 + MOD(v_i, 9)) * INTERVAL '1 hour'),
            CURRENT_TIMESTAMP
        )
        ON CONFLICT (warning_no) DO UPDATE
        SET strategy_id = EXCLUDED.strategy_id,
            monitor_rule_id = EXCLUDED.monitor_rule_id,
            warning_type = EXCLUDED.warning_type,
            warning_level = EXCLUDED.warning_level,
            warning_title = EXCLUDED.warning_title,
            warning_content = EXCLUDED.warning_content,
            warning_message = EXCLUDED.warning_message,
            metric_value = EXCLUDED.metric_value,
            threshold_value = EXCLUDED.threshold_value,
            warning_status = EXCLUDED.warning_status,
            status = EXCLUDED.status,
            trigger_time = EXCLUDED.trigger_time,
            warning_time = EXCLUDED.warning_time,
            handler_name = EXCLUDED.handler_name,
            handled_at = EXCLUDED.handled_at,
            handle_opinion = EXCLUDED.handle_opinion,
            updated_at = CURRENT_TIMESTAMP,
            update_time = CURRENT_TIMESTAMP;
    END LOOP;
END $$;
