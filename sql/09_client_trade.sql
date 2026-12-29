-- Transaction group only. Upgrade after 08_lan.sql, before starting the new API.
-- Existing rows deliberately keep NULL: fund quantities are not portfolio units.
USE advisor_unified_v3;
SET @client_trade_sql=IF(EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
 AND table_name='trade_order' AND column_name='client_amount'), 'DO 0',
 'ALTER TABLE trade_order ADD COLUMN client_amount DECIMAL(20,6) NULL,
 ADD COLUMN client_shares DECIMAL(20,6) NULL, ADD COLUMN client_fee_rate DECIMAL(12,8) NULL,
 ADD COLUMN client_fee DECIMAL(20,6) NULL, ADD COLUMN reference_nav DECIMAL(20,6) NULL,
 ADD COLUMN confirmed_product_shares DECIMAL(20,6) NULL');
PREPARE client_trade FROM @client_trade_sql;
EXECUTE client_trade;
DEALLOCATE PREPARE client_trade;
INSERT IGNORE INTO ua_release(release_id) SELECT 'TRADE-CLIENT-v1' WHERE
 (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='trade_order'
 AND column_name IN ('client_amount','client_shares','client_fee_rate','client_fee','reference_nav','confirmed_product_shares'))=6;
