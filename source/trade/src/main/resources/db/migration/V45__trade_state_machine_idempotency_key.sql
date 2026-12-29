SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE trade_order ADD COLUMN business_key VARCHAR(128) DEFAULT NULL AFTER replacement_fund_id',
        'SELECT 1')
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'trade_order'
      AND COLUMN_NAME = 'business_key'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'CREATE UNIQUE INDEX uk_trade_order_business_key ON trade_order (business_key)',
        'SELECT 1')
    FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'trade_order'
      AND INDEX_NAME = 'uk_trade_order_business_key'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
