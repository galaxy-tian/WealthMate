USE advisor_unified_v3;
-- Index-only scans of an individual factor history, also used by date lookups.
SET @add_history = IF(EXISTS(SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE()
    AND table_name='ua_factor_value' AND index_name='wm_factor_read'), 'SELECT 1',
    'CREATE INDEX wm_factor_read ON ua_factor_value(factor_id,target_type,value_date,target_id,factor_value)');
PREPARE history_index FROM @add_history;
EXECUTE history_index;
DEALLOCATE PREPARE history_index;
