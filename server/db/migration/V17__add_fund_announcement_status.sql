ALTER TABLE fund_announcement
    ADD COLUMN status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' AFTER source_url,
    ADD KEY idx_fund_announcement_status (status);
