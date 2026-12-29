ALTER TABLE factor_import_log
    ADD COLUMN factor_code VARCHAR(64) DEFAULT NULL AFTER batch_no,
    ADD KEY idx_factor_import_log_factor_code (factor_code);
