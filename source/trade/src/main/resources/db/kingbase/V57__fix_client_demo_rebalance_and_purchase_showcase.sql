-- client_demo purchase and rebalance approval showcase patch for Kingbase.
-- Idempotent by SHOW* business keys. It updates only the showcase customer/account/tasks.

DO $$
DECLARE
    v_customer_id BIGINT;
    v_user_id BIGINT;
    v_role_id BIGINT;
    v_product_id BIGINT;
    v_strategy_id BIGINT;
    v_template_id BIGINT;
    v_purchase_account_id BIGINT;
    v_position_account_id BIGINT;
    v_order_id BIGINT;
    v_history_order_id BIGINT;
    v_pending_order_id BIGINT;
    v_task_id BIGINT;
    v_account_rebalance_id BIGINT;
    v_row RECORD;
    v_weight NUMERIC(10, 6);
    v_amount NUMERIC(20, 6);
    v_i INTEGER;
BEGIN
    INSERT INTO sys_role (role_code, role_name, status, remark)
    VALUES ('CLIENT', '客户端普通用户', 1, '客户端演示角色')
    ON CONFLICT (role_code) DO UPDATE
    SET role_name = EXCLUDED.role_name,
        status = EXCLUDED.status,
        remark = EXCLUDED.remark,
        updated_at = CURRENT_TIMESTAMP;

    INSERT INTO customer (
        customer_no, customer_name, mobile, email, gender, age, region, risk_level, status
    )
    VALUES (
        'SHOWC00080', '林晓雨', '13760000080', 'linxiaoyu@example.com',
        'FEMALE', 32, '上海', 'MEDIUM_HIGH', 'ACTIVE'
    )
    ON CONFLICT (customer_no) DO UPDATE
    SET customer_name = EXCLUDED.customer_name,
        mobile = EXCLUDED.mobile,
        email = EXCLUDED.email,
        gender = EXCLUDED.gender,
        age = EXCLUDED.age,
        region = EXCLUDED.region,
        risk_level = EXCLUDED.risk_level,
        status = EXCLUDED.status,
        updated_at = CURRENT_TIMESTAMP
    RETURNING id INTO v_customer_id;
    SELECT id INTO v_customer_id FROM customer WHERE customer_no = 'SHOWC00080';

    UPDATE customer
    SET mobile = CONCAT('139', LPAD(id::TEXT, 8, '0')),
        email = CONCAT('showcase-', id::TEXT, '@example.com'),
        updated_at = CURRENT_TIMESTAMP
    WHERE id <> v_customer_id
      AND status = 'ACTIVE'
      AND (mobile = '13760000080'
           OR email IN ('linxiaoyu@example.com', 'showcase080@example.com'));

    INSERT INTO sys_user (
        username, password_hash, display_name, phone, email, status, created_at, updated_at
    )
    VALUES (
        'client_demo',
        '5b9af6660c393d148419bed2a8bc5fb8e182dd33b300c95b53e02625b86b9dd5',
        '林晓雨',
        '13760000080',
        'linxiaoyu@example.com',
        1,
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    )
    ON CONFLICT (username) DO UPDATE
    SET password_hash = EXCLUDED.password_hash,
        display_name = EXCLUDED.display_name,
        phone = EXCLUDED.phone,
        email = EXCLUDED.email,
        status = EXCLUDED.status,
        updated_at = CURRENT_TIMESTAMP
    RETURNING id INTO v_user_id;
    SELECT id INTO v_user_id FROM sys_user WHERE username = 'client_demo';
    SELECT id INTO v_role_id FROM sys_role WHERE role_code = 'CLIENT';

    IF v_user_id IS NOT NULL AND v_role_id IS NOT NULL THEN
        INSERT INTO sys_user_role (user_id, role_id, created_at, updated_at)
        VALUES (v_user_id, v_role_id, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        ON CONFLICT (user_id, role_id) DO UPDATE
        SET updated_at = CURRENT_TIMESTAMP;
    END IF;

    SELECT id, strategy_id INTO v_product_id, v_strategy_id
    FROM portfolio_product
    WHERE product_code = 'RA2026003';

    IF v_strategy_id IS NULL THEN
        INSERT INTO strategy (
            strategy_code, strategy_name, strategy_type, risk_level, description, status, created_at, updated_at
        )
        VALUES (
            'SHOWSTRAT_RA2026003',
            '成长进取科技组合策略',
            'FOF',
            'MEDIUM_HIGH',
            '围绕科技成长和权益资产的演示策略。',
            'ACTIVE',
            CURRENT_TIMESTAMP,
            CURRENT_TIMESTAMP
        )
        ON CONFLICT (strategy_code) DO UPDATE
        SET strategy_name = EXCLUDED.strategy_name,
            strategy_type = EXCLUDED.strategy_type,
            risk_level = EXCLUDED.risk_level,
            description = EXCLUDED.description,
            status = EXCLUDED.status,
            updated_at = CURRENT_TIMESTAMP
        RETURNING id INTO v_strategy_id;
        SELECT id INTO v_strategy_id FROM strategy WHERE strategy_code = 'SHOWSTRAT_RA2026003';
    END IF;

    IF v_product_id IS NULL THEN
        INSERT INTO portfolio_product (
            product_code, product_name, strategy_id, risk_level, target_return,
            investment_horizon, min_holding_days, suitable_customer, product_tags,
            product_summary, invest_period, product_type, description, status, version,
            current_scale, scale_limit, creator_name, listed_time, created_at, updated_at
        )
        VALUES (
            'RA2026003',
            '成长进取科技组合',
            v_strategy_id,
            'MEDIUM_HIGH',
            0.092000,
            '三年以上',
            30,
            '成长型及以上客户',
            '科技成长,权益增强,长期配置',
            '侧重科技成长与权益资产，适合较高风险承受能力客户。',
            'LONG',
            'FOF_PRODUCT',
            '侧重科技成长与权益资产，适合较高风险承受能力客户。',
            'LISTED',
            1,
            280000000.000000,
            800000000.000000,
            '产品运营',
            CURRENT_TIMESTAMP - INTERVAL '90 days',
            CURRENT_TIMESTAMP,
            CURRENT_TIMESTAMP
        )
        ON CONFLICT (product_code) DO UPDATE
        SET product_name = EXCLUDED.product_name,
            strategy_id = COALESCE(portfolio_product.strategy_id, EXCLUDED.strategy_id),
            risk_level = EXCLUDED.risk_level,
            target_return = EXCLUDED.target_return,
            investment_horizon = EXCLUDED.investment_horizon,
            min_holding_days = EXCLUDED.min_holding_days,
            suitable_customer = EXCLUDED.suitable_customer,
            product_tags = EXCLUDED.product_tags,
            product_summary = EXCLUDED.product_summary,
            invest_period = EXCLUDED.invest_period,
            product_type = EXCLUDED.product_type,
            description = EXCLUDED.description,
            status = EXCLUDED.status,
            current_scale = EXCLUDED.current_scale,
            scale_limit = EXCLUDED.scale_limit,
            listed_time = COALESCE(portfolio_product.listed_time, EXCLUDED.listed_time),
            updated_at = CURRENT_TIMESTAMP
        RETURNING id, strategy_id INTO v_product_id, v_strategy_id;
    ELSE
        UPDATE portfolio_product
        SET product_name = '成长进取科技组合',
            strategy_id = COALESCE(strategy_id, v_strategy_id),
            risk_level = 'MEDIUM_HIGH',
            target_return = COALESCE(target_return, 0.092000),
            investment_horizon = COALESCE(investment_horizon, '三年以上'),
            min_holding_days = COALESCE(min_holding_days, 30),
            suitable_customer = COALESCE(suitable_customer, '成长型及以上客户'),
            product_tags = COALESCE(product_tags, '科技成长,权益增强,长期配置'),
            product_summary = COALESCE(product_summary, '侧重科技成长与权益资产，适合较高风险承受能力客户。'),
            invest_period = COALESCE(invest_period, 'LONG'),
            product_type = COALESCE(product_type, 'FOF_PRODUCT'),
            description = '侧重科技成长与权益资产，适合较高风险承受能力客户。',
            status = 'LISTED',
            listed_time = COALESCE(listed_time, CURRENT_TIMESTAMP - INTERVAL '90 days'),
            updated_at = CURRENT_TIMESTAMP
        WHERE id = v_product_id;
        SELECT id, strategy_id INTO v_product_id, v_strategy_id
        FROM portfolio_product
        WHERE product_code = 'RA2026003';
    END IF;

    INSERT INTO portfolio_product_rule (
        product_id, min_buy_amount, min_append_amount, min_redeem_amount, min_redeem_share,
        min_additional_amount, buy_fee_rate, redeem_fee_rate, advisory_fee_rate,
        management_fee_rate, performance_fee_rule, settlement_days, buy_confirm_days,
        redeem_confirm_days, allow_partial_redeem, allow_full_redeem, lock_period_days,
        fee_rule, redeem_rule, status, created_at, updated_at
    )
    VALUES (
        v_product_id, 1000.000000, 100.000000, 100.000000, 10.000000,
        100.000000, 0.001000, 0.000500, 0.003000,
        0.006000, '无业绩报酬', 2, 1,
        2, 1, 1, 0,
        '买入费率 0.10%，演示环境按规则冻结资金。',
        '赎回确认 T+2，支持部分赎回。',
        'ACTIVE',
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    )
    ON CONFLICT (product_id) DO UPDATE
    SET min_buy_amount = EXCLUDED.min_buy_amount,
        min_append_amount = EXCLUDED.min_append_amount,
        min_redeem_amount = EXCLUDED.min_redeem_amount,
        min_redeem_share = EXCLUDED.min_redeem_share,
        min_additional_amount = EXCLUDED.min_additional_amount,
        buy_fee_rate = EXCLUDED.buy_fee_rate,
        redeem_fee_rate = EXCLUDED.redeem_fee_rate,
        advisory_fee_rate = EXCLUDED.advisory_fee_rate,
        management_fee_rate = EXCLUDED.management_fee_rate,
        performance_fee_rule = EXCLUDED.performance_fee_rule,
        settlement_days = EXCLUDED.settlement_days,
        buy_confirm_days = EXCLUDED.buy_confirm_days,
        redeem_confirm_days = EXCLUDED.redeem_confirm_days,
        allow_partial_redeem = EXCLUDED.allow_partial_redeem,
        allow_full_redeem = EXCLUDED.allow_full_redeem,
        lock_period_days = EXCLUDED.lock_period_days,
        fee_rule = EXCLUDED.fee_rule,
        redeem_rule = EXCLUDED.redeem_rule,
        status = EXCLUDED.status,
        updated_at = CURRENT_TIMESTAMP;

    FOR v_row IN
        WITH existing_holding AS (
            SELECT ph.fund_id, ph.sort_no
            FROM portfolio_holding ph
            WHERE ph.product_id = v_product_id
        ),
        fallback_fund AS (
            SELECT f.id AS fund_id, 100 + ROW_NUMBER() OVER (ORDER BY f.id) AS sort_no
            FROM fund f
            WHERE f.fund_code NOT LIKE 'DEMO%'
              AND f.fund_code NOT LIKE 'TEST%'
              AND f.fund_code NOT LIKE 'E2E%'
            ORDER BY f.id
            LIMIT 4
        ),
        seed_fund AS (
            SELECT fund_id, sort_no FROM existing_holding
            UNION
            SELECT fund_id, sort_no FROM fallback_fund
        )
        SELECT fund_id, ROW_NUMBER() OVER (ORDER BY sort_no, fund_id) AS rn
        FROM seed_fund
        ORDER BY rn
        LIMIT 4
    LOOP
        v_weight := CASE v_row.rn
            WHEN 1 THEN 0.350000
            WHEN 2 THEN 0.250000
            WHEN 3 THEN 0.250000
            ELSE 0.150000
        END;

        INSERT INTO portfolio_holding (
            product_id, fund_id, target_weight, min_weight, max_weight, sort_no, created_at, updated_at
        )
        VALUES (
            v_product_id, v_row.fund_id, v_weight, GREATEST(v_weight - 0.080000, 0), LEAST(v_weight + 0.080000, 1), v_row.rn,
            CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
        )
        ON CONFLICT (product_id, fund_id) DO UPDATE
        SET target_weight = EXCLUDED.target_weight,
            min_weight = EXCLUDED.min_weight,
            max_weight = EXCLUDED.max_weight,
            sort_no = EXCLUDED.sort_no,
            updated_at = CURRENT_TIMESTAMP;

        IF v_strategy_id IS NOT NULL THEN
            INSERT INTO strategy_holding (
                strategy_id, fund_id, target_weight, sort_no, created_at, updated_at
            )
            VALUES (
                v_strategy_id, v_row.fund_id, v_weight, v_row.rn, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
            )
            ON CONFLICT (strategy_id, fund_id) DO UPDATE
            SET target_weight = EXCLUDED.target_weight,
                sort_no = EXCLUDED.sort_no,
                updated_at = CURRENT_TIMESTAMP;
        END IF;
    END LOOP;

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

    INSERT INTO wealth_account (
        customer_id, account_no, customer_no, customer_name, product_id, status, is_test_data,
        available_cash, frozen_amount, total_asset, created_at, updated_at
    )
    VALUES (
        v_customer_id, 'SHOWWA_PURCHASE_8958', 'SHOWC00080', '林晓雨', v_product_id,
        'ACTIVE', 0, 128560.120000, 0.000000, 168560.120000,
        CURRENT_TIMESTAMP - INTERVAL '60 days', CURRENT_TIMESTAMP
    )
    ON CONFLICT (account_no) DO UPDATE
    SET customer_id = EXCLUDED.customer_id,
        customer_no = EXCLUDED.customer_no,
        customer_name = EXCLUDED.customer_name,
        product_id = EXCLUDED.product_id,
        status = EXCLUDED.status,
        is_test_data = EXCLUDED.is_test_data,
        available_cash = EXCLUDED.available_cash,
        frozen_amount = EXCLUDED.frozen_amount,
        total_asset = EXCLUDED.total_asset,
        updated_at = CURRENT_TIMESTAMP
    RETURNING id INTO v_purchase_account_id;
    SELECT id INTO v_purchase_account_id FROM wealth_account WHERE account_no = 'SHOWWA_PURCHASE_8958';

    SELECT id INTO v_position_account_id
    FROM wealth_account
    WHERE customer_id = v_customer_id
      AND account_no <> 'SHOWWA_PURCHASE_8958'
      AND is_test_data = 0
      AND status = 'ACTIVE'
    ORDER BY id
    LIMIT 1;
    v_position_account_id := COALESCE(v_position_account_id, v_purchase_account_id);

    FOR v_row IN
        SELECT ph.fund_id, ph.target_weight, ph.sort_no
        FROM portfolio_holding ph
        WHERE ph.product_id = v_product_id
        ORDER BY ph.sort_no, ph.fund_id
        LIMIT 4
    LOOP
        v_amount := ROUND(40000.000000 * COALESCE(v_row.target_weight, 0.250000), 6);
        INSERT INTO account_position (
            wealth_account_id, fund_id, share_amount, market_value, cost_amount, created_at, updated_at
        )
        VALUES (
            v_purchase_account_id,
            v_row.fund_id,
            ROUND(v_amount / 1.280000, 6),
            v_amount,
            ROUND(v_amount * 0.960000, 6),
            CURRENT_TIMESTAMP - INTERVAL '45 days',
            CURRENT_TIMESTAMP
        )
        ON CONFLICT (wealth_account_id, fund_id) DO UPDATE
        SET share_amount = EXCLUDED.share_amount,
            market_value = EXCLUDED.market_value,
            cost_amount = EXCLUDED.cost_amount,
            updated_at = CURRENT_TIMESTAMP;
    END LOOP;

    FOR v_i IN 0..6 LOOP
        INSERT INTO wealth_account_asset (
            account_id, asset_date, total_asset, available_amount, frozen_amount, market_value,
            accumulated_income, daily_income, created_at, updated_at
        )
        VALUES (
            v_purchase_account_id,
            (CURRENT_DATE - ((6 - v_i) * INTERVAL '1 day'))::DATE,
            166800.120000 + v_i * 320.000000,
            128560.120000,
            0.000000,
            38240.000000 + v_i * 320.000000,
            4280.000000 + v_i * 95.000000,
            68.000000 + v_i * 4.000000,
            CURRENT_TIMESTAMP,
            CURRENT_TIMESTAMP
        )
        ON CONFLICT (account_id, asset_date) DO UPDATE
        SET total_asset = EXCLUDED.total_asset,
            available_amount = EXCLUDED.available_amount,
            frozen_amount = EXCLUDED.frozen_amount,
            market_value = EXCLUDED.market_value,
            accumulated_income = EXCLUDED.accumulated_income,
            daily_income = EXCLUDED.daily_income,
            updated_at = CURRENT_TIMESTAMP;
    END LOOP;

    INSERT INTO agreement_template (
        template_code, template_name, template_content, version, status, created_at, updated_at
    )
    VALUES (
        'SHOWCASE_INVESTMENT_SERVICE',
        '智能投顾组合服务协议',
        '本协议用于智能投顾组合购买演示，客户需阅读产品风险、费用规则、交易确认与信息披露条款后完成电子签名。',
        'v1',
        'ACTIVE',
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    )
    ON CONFLICT (template_code, version) DO UPDATE
    SET template_name = EXCLUDED.template_name,
        template_content = EXCLUDED.template_content,
        status = EXCLUDED.status,
        updated_at = CURRENT_TIMESTAMP
    RETURNING id INTO v_template_id;
    SELECT id INTO v_template_id
    FROM agreement_template
    WHERE template_code = 'SHOWCASE_INVESTMENT_SERVICE'
      AND version = 'v1';

    UPDATE suitability_check
    SET check_result = 'RESET',
        mismatch_reason = '演示前置流程重置：需重新执行适当性检查。',
        confirm_required = 1,
        customer_confirmed = 0,
        updated_at = CURRENT_TIMESTAMP
    WHERE customer_id = v_customer_id
      AND product_id = v_product_id
      AND check_result = 'PASS';

    UPDATE investment_agreement
    SET status = 'REVOKED',
        revoked_at = COALESCE(revoked_at, CURRENT_TIMESTAMP),
        remark = COALESCE(remark, '演示前置流程重置：需重新签署协议。'),
        updated_at = CURRENT_TIMESTAMP
    WHERE customer_id = v_customer_id
      AND product_id = v_product_id
      AND status = 'SIGNED';

    UPDATE client_identity_verification
    SET verification_scene = CONCAT('OLD', id::TEXT),
        status = 'ARCHIVED',
        remark = COALESCE(remark, '演示前置流程重置：需重新完成身份验证。'),
        updated_at = CURRENT_TIMESTAMP
    WHERE customer_id = v_customer_id
      AND product_id = v_product_id
      AND verification_scene = 'PURCHASE';

    INSERT INTO trade_order (
        order_no, task_id, product_id, wealth_account_id, order_type, source_type,
        business_key, status, reject_reason, submitted_at, created_at, updated_at
    )
    VALUES (
        'SHOWTO_CLIENT_DEMO_HISTORY', NULL, v_product_id, v_purchase_account_id,
        'BUY', 'CLIENT_ORDER', 'SHOWCASE:CLIENT_DEMO:ORDER:HISTORY',
        'CONFIRMED', NULL, CURRENT_TIMESTAMP - INTERVAL '18 days',
        CURRENT_TIMESTAMP - INTERVAL '18 days', CURRENT_TIMESTAMP
    )
    ON CONFLICT (order_no) DO UPDATE
    SET product_id = EXCLUDED.product_id,
        wealth_account_id = EXCLUDED.wealth_account_id,
        order_type = EXCLUDED.order_type,
        source_type = EXCLUDED.source_type,
        business_key = EXCLUDED.business_key,
        status = EXCLUDED.status,
        reject_reason = EXCLUDED.reject_reason,
        submitted_at = EXCLUDED.submitted_at,
        updated_at = CURRENT_TIMESTAMP
    RETURNING id INTO v_order_id;
    SELECT id INTO v_order_id FROM trade_order WHERE order_no = 'SHOWTO_CLIENT_DEMO_HISTORY';
    v_history_order_id := v_order_id;

    FOR v_row IN
        SELECT ph.fund_id, ph.target_weight, ph.sort_no
        FROM portfolio_holding ph
        WHERE ph.product_id = v_product_id
        ORDER BY ph.sort_no, ph.fund_id
        LIMIT 4
    LOOP
        INSERT INTO trade_order_item (
            order_id, fund_id, direction, amount, share_amount, status, created_at, updated_at
        )
        SELECT
            v_order_id,
            v_row.fund_id,
            'BUY',
            ROUND(36000.000000 * COALESCE(v_row.target_weight, 0.250000), 6),
            ROUND(36000.000000 * COALESCE(v_row.target_weight, 0.250000) / 1.250000, 6),
            'CONFIRMED',
            CURRENT_TIMESTAMP - INTERVAL '18 days',
            CURRENT_TIMESTAMP
        WHERE NOT EXISTS (
            SELECT 1 FROM trade_order_item
            WHERE order_id = v_order_id
              AND fund_id = v_row.fund_id
              AND direction = 'BUY'
        );
    END LOOP;

    INSERT INTO trade_order (
        order_no, task_id, product_id, wealth_account_id, order_type, source_type,
        business_key, status, reject_reason, submitted_at, created_at, updated_at
    )
    VALUES (
        'SHOWTO_CLIENT_DEMO_PENDING', NULL, v_product_id, v_purchase_account_id,
        'BUY', 'CLIENT_ORDER', 'SHOWCASE:CLIENT_DEMO:ORDER:PENDING',
        'SUBMITTED', NULL, CURRENT_TIMESTAMP - INTERVAL '2 hours',
        CURRENT_TIMESTAMP - INTERVAL '2 hours', CURRENT_TIMESTAMP
    )
    ON CONFLICT (order_no) DO UPDATE
    SET product_id = EXCLUDED.product_id,
        wealth_account_id = EXCLUDED.wealth_account_id,
        order_type = EXCLUDED.order_type,
        source_type = EXCLUDED.source_type,
        business_key = EXCLUDED.business_key,
        status = EXCLUDED.status,
        reject_reason = EXCLUDED.reject_reason,
        submitted_at = EXCLUDED.submitted_at,
        updated_at = CURRENT_TIMESTAMP
    RETURNING id INTO v_order_id;
    SELECT id INTO v_order_id FROM trade_order WHERE order_no = 'SHOWTO_CLIENT_DEMO_PENDING';
    v_pending_order_id := v_order_id;

    INSERT INTO trade_order_item (
        order_id, fund_id, direction, amount, share_amount, status, created_at, updated_at
    )
    SELECT
        v_order_id,
        ph.fund_id,
        'BUY',
        ROUND(12000.000000 * COALESCE(ph.target_weight, 0.250000), 6),
        NULL,
        'SUBMITTED',
        CURRENT_TIMESTAMP - INTERVAL '2 hours',
        CURRENT_TIMESTAMP
    FROM portfolio_holding ph
    WHERE ph.product_id = v_product_id
      AND NOT EXISTS (
          SELECT 1 FROM trade_order_item item
          WHERE item.order_id = v_order_id
      )
    ORDER BY ph.sort_no, ph.fund_id
    LIMIT 4;

    INSERT INTO transaction_flow (
        account_id, customer_id, product_id, business_key, source_type, source_id,
        idempotency_key, flow_no, flow_type, amount, before_amount, after_amount,
        status, flow_time, remark, created_at, updated_at
    )
    VALUES
        (v_purchase_account_id, v_customer_id, v_product_id, 'SHOWCASE:CLIENT_DEMO:FLOW:OPEN', 'CLIENT_CASH', v_purchase_account_id,
         'SHOWCASE:CLIENT_DEMO:FLOW:OPEN', 'TF202606260011', 'OPEN_ACCOUNT', 150000.000000, 0.000000, 150000.000000,
         'SUCCESS', CURRENT_TIMESTAMP - INTERVAL '60 days', '开户入金', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
        (v_purchase_account_id, v_customer_id, v_product_id, 'SHOWCASE:CLIENT_DEMO:FLOW:HISTORY_BUY', 'CLIENT_ORDER', v_history_order_id,
         'SHOWCASE:CLIENT_DEMO:FLOW:HISTORY_BUY', 'TF202606260012', 'BUY_APPLY', -36000.000000, 150000.000000, 114000.000000,
         'SUCCESS', CURRENT_TIMESTAMP - INTERVAL '18 days', '买入成长进取科技组合', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
        (v_purchase_account_id, v_customer_id, v_product_id, 'SHOWCASE:CLIENT_DEMO:FLOW:DIVIDEND', 'CLIENT_CASH', v_purchase_account_id,
         'SHOWCASE:CLIENT_DEMO:FLOW:DIVIDEND', 'TF202606260013', 'DIVIDEND', 560.120000, 114000.000000, 114560.120000,
         'SUCCESS', CURRENT_TIMESTAMP - INTERVAL '7 days', '组合现金分红到账', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
        (v_purchase_account_id, v_customer_id, v_product_id, 'SHOWCASE:CLIENT_DEMO:FLOW:PENDING_BUY', 'CLIENT_ORDER', v_pending_order_id,
         'SHOWCASE:CLIENT_DEMO:FLOW:PENDING_BUY', 'TF202606260014', 'BUY_APPLY', -12000.000000, 140560.120000, 128560.120000,
         'SUCCESS', CURRENT_TIMESTAMP - INTERVAL '2 hours', '追加买入申请冻结资金', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
    ON CONFLICT (flow_no) DO UPDATE
    SET account_id = EXCLUDED.account_id,
        customer_id = EXCLUDED.customer_id,
        product_id = EXCLUDED.product_id,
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

    INSERT INTO account_rebalance (
        rebalance_no, account_id, customer_id, product_id, strategy_id, rebalance_reason,
        total_asset, available_amount, before_risk_level, after_risk_level, max_deviation,
        estimated_buy_amount, estimated_sell_amount, estimated_fee, creator_name,
        confirmer_name, confirm_opinion, status, created_at, updated_at, confirmed_at, completed_at
    )
    VALUES (
        'SHOWAR_CLIENT_DEMO_001', v_purchase_account_id, v_customer_id, v_product_id, v_strategy_id,
        '客户账户持仓偏离目标组合，生成调仓建议',
        168560.120000, 128560.120000, 'MEDIUM_HIGH', 'MEDIUM_HIGH', 0.082000,
        16800.000000, 12600.000000, 58.800000, '投顾经理',
        NULL, NULL, 'CREATED', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP, NULL, NULL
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
    SELECT id INTO v_account_rebalance_id FROM account_rebalance WHERE rebalance_no = 'SHOWAR_CLIENT_DEMO_001';

    FOR v_row IN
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
            v_row.fund_id,
            v_row.target_weight,
            GREATEST(v_row.target_weight - 0.035000 + v_row.sort_no * 0.006000, 0),
            v_row.target_weight - GREATEST(v_row.target_weight - 0.035000 + v_row.sort_no * 0.006000, 0),
            ROUND(40000.000000 * GREATEST(v_row.target_weight - 0.035000 + v_row.sort_no * 0.006000, 0), 6),
            ROUND(40000.000000 * v_row.target_weight, 6),
            CASE WHEN MOD(v_row.sort_no, 2) = 0 THEN 'SELL' ELSE 'BUY' END,
            ROUND(12000.000000 * ABS(v_row.target_weight - GREATEST(v_row.target_weight - 0.035000 + v_row.sort_no * 0.006000, 0)), 6),
            NULL,
            '账户持仓与目标权重存在偏离',
            CURRENT_TIMESTAMP
        WHERE NOT EXISTS (
            SELECT 1 FROM account_rebalance_detail d
            WHERE d.account_rebalance_id = v_account_rebalance_id
              AND d.fund_id = v_row.fund_id
        );
    END LOOP;

    FOR v_i IN 1..3 LOOP
        INSERT INTO rebalance_task (
            task_no, task_name, product_id, strategy_id, source_type, task_status,
            trigger_reason, status, total_asset, estimated_buy_amount, estimated_sell_amount,
            estimated_fee, operator_name, confirm_time, complete_time, approved_by, approved_at,
            reject_reason, created_at, updated_at, create_time, update_time
        )
        VALUES (
            CONCAT('SHOWRT_CLIENT_DEMO_00', v_i::TEXT),
            CASE v_i
                WHEN 1 THEN '林晓雨成长进取科技组合待审批调仓'
                WHEN 2 THEN '林晓雨成长进取科技组合已通过调仓'
                ELSE '林晓雨成长进取科技组合已驳回调仓'
            END,
            v_product_id,
            v_strategy_id,
            'ACCOUNT_DEVIATION',
            CASE v_i WHEN 1 THEN 'PENDING_APPROVAL' WHEN 2 THEN 'APPROVED' ELSE 'REJECTED' END,
            '客户账户持仓偏离目标组合，生成调仓建议',
            CASE v_i WHEN 1 THEN 'PENDING_APPROVAL' WHEN 2 THEN 'APPROVED' ELSE 'REJECTED' END,
            168560.120000,
            CASE v_i WHEN 1 THEN 16800.000000 WHEN 2 THEN 14500.000000 ELSE 9800.000000 END,
            CASE v_i WHEN 1 THEN 12600.000000 WHEN 2 THEN 11200.000000 ELSE 8600.000000 END,
            CASE v_i WHEN 1 THEN 58.800000 WHEN 2 THEN 51.400000 ELSE 36.800000 END,
            '投顾经理',
            CASE WHEN v_i = 1 THEN NULL ELSE CURRENT_TIMESTAMP - ((4 - v_i) * INTERVAL '1 day') END,
            NULL,
            CASE WHEN v_i = 1 THEN NULL ELSE v_user_id END,
            CASE WHEN v_i = 1 THEN NULL ELSE CURRENT_TIMESTAMP - ((4 - v_i) * INTERVAL '1 day') END,
            CASE WHEN v_i = 3 THEN '风险暴露说明不足，需补充调仓依据。' ELSE NULL END,
            CURRENT_TIMESTAMP - ((4 - v_i) * INTERVAL '1 day'),
            CURRENT_TIMESTAMP,
            CURRENT_TIMESTAMP - ((4 - v_i) * INTERVAL '1 day'),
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
        WHERE task_no = CONCAT('SHOWRT_CLIENT_DEMO_00', v_i::TEXT);

        INSERT INTO rebalance_task_account (task_id, wealth_account_id, status, created_at)
        VALUES (
            v_task_id,
            v_purchase_account_id,
            CASE v_i WHEN 1 THEN 'MATCHED' WHEN 2 THEN 'CONFIRMED' ELSE 'TERMINATED' END,
            CURRENT_TIMESTAMP
        )
        ON CONFLICT (task_id, wealth_account_id) DO UPDATE
        SET status = EXCLUDED.status;

        FOR v_row IN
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
                v_row.fund_id,
                GREATEST(v_row.target_weight - 0.040000 + v_row.sort_no * 0.005000, 0),
                v_row.target_weight,
                v_row.target_weight - GREATEST(v_row.target_weight - 0.040000 + v_row.sort_no * 0.005000, 0),
                CASE WHEN MOD(v_row.sort_no, 2) = 0 THEN 'SELL' ELSE 'BUY' END,
                ROUND(168560.120000 * ABS(v_row.target_weight - GREATEST(v_row.target_weight - 0.040000 + v_row.sort_no * 0.005000, 0)), 6),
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

        IF v_i IN (2, 3) THEN
            INSERT INTO rebalance_approval_log (
                task_id, approval_no, approval_role, before_status, after_status,
                approval_result, approval_opinion, approver_id, approver_name,
                approval_time, create_time
            )
            VALUES (
                v_task_id,
                CONCAT('SHOWRAL_CLIENT_DEMO_00', v_i::TEXT),
                '风控人员',
                'PENDING_APPROVAL',
                CASE v_i WHEN 2 THEN 'APPROVED' ELSE 'REJECTED' END,
                CASE v_i WHEN 2 THEN 'APPROVED' ELSE 'REJECTED' END,
                CASE v_i WHEN 2 THEN '审批通过，满足当前组合调仓要求。' ELSE '风险暴露说明不足，需补充调仓依据。' END,
                v_user_id,
                '风控人员',
                CURRENT_TIMESTAMP - ((4 - v_i) * INTERVAL '1 day'),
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
                approval_time = EXCLUDED.approval_time;
        END IF;
    END LOOP;
END $$;
