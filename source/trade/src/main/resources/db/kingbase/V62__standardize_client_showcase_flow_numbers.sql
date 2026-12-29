-- Standardize client showcase transaction flow numbers for the final demo.
-- Visible client flow numbers must look like real business numbers: TFyyyyMMddNNNN.

DO $$
DECLARE
    m RECORD;
    v_source_id BIGINT;
    v_target_id BIGINT;
BEGIN
    FOR m IN
        SELECT *
        FROM (VALUES
            ('SHOWFLOW_PC_FINAL_TRANSFER_IN'::TEXT, 'TF202606269901'::TEXT),
            ('SHOWFLOW_PC_FINAL_BUY_FREEZE'::TEXT, 'TF202606269902'::TEXT),
            ('SHOWFLOW_PC_FINAL_FEE_DEDUCT'::TEXT, 'TF202606269903'::TEXT),
            ('SHOWFLOW_PC_FINAL_BUY_CONFIRM'::TEXT, 'TF202606269904'::TEXT),
            ('SHOWFLOW_PC_FINAL_REDEEM_ARRIVE'::TEXT, 'TF202606269905'::TEXT),
            ('SHOWFLOW_PC_FINAL_DIVIDEND'::TEXT, 'TF202606269906'::TEXT),
            ('SHOWFLOW_PC_FINAL_TRANSFER_OUT'::TEXT, 'TF202606269907'::TEXT),
            ('SHOWFLOW00028001'::TEXT, 'TF202602150001'::TEXT),
            ('SHOWFLOW00028002'::TEXT, 'TF202602150002'::TEXT),
            ('SHOWCF_CLIENT_001'::TEXT, 'TF202606260011'::TEXT),
            ('SHOWCF_CLIENT_002'::TEXT, 'TF202606260012'::TEXT),
            ('SHOWCF_CLIENT_003'::TEXT, 'TF202606260013'::TEXT),
            ('SHOWCF_CLIENT_004'::TEXT, 'TF202606260014'::TEXT)
        ) AS t(old_flow_no, new_flow_no)
    LOOP
        SELECT id INTO v_source_id
        FROM transaction_flow
        WHERE flow_no = m.old_flow_no
        ORDER BY id
        LIMIT 1;

        IF v_source_id IS NULL THEN
            CONTINUE;
        END IF;

        SELECT id INTO v_target_id
        FROM transaction_flow
        WHERE flow_no = m.new_flow_no
        ORDER BY id
        LIMIT 1;

        IF v_target_id IS NULL THEN
            UPDATE transaction_flow
            SET flow_no = m.new_flow_no,
                business_key = REPLACE(COALESCE(business_key, ''), m.old_flow_no, m.new_flow_no),
                idempotency_key = REPLACE(COALESCE(idempotency_key, ''), m.old_flow_no, m.new_flow_no),
                updated_at = CURRENT_TIMESTAMP
            WHERE id = v_source_id;
        ELSIF v_target_id <> v_source_id THEN
            UPDATE fee_detail
            SET transaction_flow_id = v_target_id,
                updated_at = CURRENT_TIMESTAMP
            WHERE transaction_flow_id = v_source_id;

            DELETE FROM transaction_flow
            WHERE id = v_source_id;
        END IF;
    END LOOP;
END $$;
