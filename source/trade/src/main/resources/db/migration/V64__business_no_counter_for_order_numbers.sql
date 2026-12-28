CREATE TABLE IF NOT EXISTS business_no_counter (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    counter_key VARCHAR(64) NOT NULL,
    prefix VARCHAR(16) NOT NULL,
    biz_date DATE NOT NULL,
    current_value BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_business_no_counter_key (counter_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO business_no_counter (
    counter_key, prefix, biz_date, current_value, created_at, updated_at
)
VALUES (
    'TO20260701', 'TO', '2026-07-01', 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
)
ON DUPLICATE KEY UPDATE
    current_value = GREATEST(current_value, VALUES(current_value)),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO business_no_counter (
    counter_key, prefix, biz_date, current_value, created_at, updated_at
)
SELECT
    CONCAT('TO', DATE_FORMAT(CURRENT_DATE, '%Y%m%d')),
    'TO',
    CURRENT_DATE,
    COALESCE(MAX(CAST(SUBSTRING(order_no, 11) AS UNSIGNED)), 0),
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM trade_order
WHERE order_no REGEXP CONCAT('^TO', DATE_FORMAT(CURRENT_DATE, '%Y%m%d'), '[0-9]+$')
ON DUPLICATE KEY UPDATE
    current_value = GREATEST(current_value, VALUES(current_value)),
    updated_at = CURRENT_TIMESTAMP;
