-- Trade-only. SSE holiday schedules for 2025 and 2026. Keep local adjustments on re-install.
USE advisor_unified_v3;
CREATE TABLE IF NOT EXISTS trade_market_day (
 market_day DATE PRIMARY KEY, is_open BOOLEAN NOT NULL, note VARCHAR(80) NOT NULL,
 CHECK(is_open IN (0,1))
) ENGINE=InnoDB;
INSERT IGNORE INTO trade_market_day (market_day,is_open,note)
WITH RECURSIVE dates AS (
 SELECT DATE('2025-01-01') d UNION ALL SELECT DATE_ADD(d,INTERVAL 1 DAY) FROM dates WHERE d<'2026-12-31'
), holidays AS (
 SELECT d, CASE
 WHEN d IN ('2025-01-01') OR d BETWEEN '2026-01-01' AND '2026-01-03' THEN '元旦'
 WHEN d BETWEEN '2025-01-28' AND '2025-02-04' OR d BETWEEN '2026-02-15' AND '2026-02-23' THEN '春节'
 WHEN d BETWEEN '2025-04-04' AND '2025-04-06' OR d BETWEEN '2026-04-04' AND '2026-04-06' THEN '清明节'
 WHEN d BETWEEN '2025-05-01' AND '2025-05-05' OR d BETWEEN '2026-05-01' AND '2026-05-05' THEN '劳动节'
 WHEN d BETWEEN '2025-05-31' AND '2025-06-02' OR d BETWEEN '2026-06-19' AND '2026-06-21' THEN '端午节'
 WHEN d BETWEEN '2025-10-01' AND '2025-10-08' THEN '国庆节、中秋节'
 WHEN d BETWEEN '2026-09-25' AND '2026-09-27' THEN '中秋节'
 WHEN d BETWEEN '2026-10-01' AND '2026-10-07' THEN '国庆节'
 WHEN WEEKDAY(d)>=5 THEN '周末' ELSE '开市' END label_day FROM dates
) SELECT d,label_day='开市',label_day FROM holidays;
CREATE TABLE IF NOT EXISTS trade_product_window (
 product_id BIGINT NOT NULL, direction VARCHAR(4) NOT NULL, cutoff TIME NOT NULL,
 PRIMARY KEY(product_id,direction), CHECK(direction IN ('BUY','SELL')), CHECK(cutoff>'00:00:00' AND cutoff<='23:59:59')
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_channel_instruction (
 order_id BIGINT PRIMARY KEY, cutoff TIME NOT NULL, confirm_days INT NOT NULL, confirm_date DATE NULL,
 reason VARCHAR(120) NOT NULL, created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 KEY ix_channel_due(confirm_date), CHECK(confirm_days BETWEEN 0 AND 60)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_channel_receipt (
 order_id BIGINT PRIMARY KEY, receipt_no VARCHAR(64) NOT NULL UNIQUE, payload MEDIUMTEXT NOT NULL,
 state VARCHAR(20) NOT NULL DEFAULT 'RECEIVED', operator_id BIGINT NOT NULL,
 received_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), posted_at DATETIME(3) NULL,
 attempts INT NOT NULL DEFAULT 0, next_attempt DATETIME(3) NULL DEFAULT CURRENT_TIMESTAMP(3),
 message VARCHAR(320) NULL, KEY ix_channel_ready(state,next_attempt),
 CHECK(state IN ('RECEIVED','WAIT_NAV','WAIT_DATE','REVIEW','POSTED'))
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_channel_event (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, receipt_no VARCHAR(64) NOT NULL,
 event_type VARCHAR(24) NOT NULL, detail VARCHAR(320) NOT NULL, actor_id BIGINT NULL,
 event_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), KEY ix_channel_events(order_id,id)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_channel_original (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, receipt_no VARCHAR(64) NOT NULL UNIQUE,
 payload MEDIUMTEXT NOT NULL, operator_id BIGINT NOT NULL, received_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 KEY ix_original_order(order_id,id)
) ENGINE=InnoDB;
-- Recorded atomically with the posted legs. Never use the estimated confirmation date as fact.
CREATE TABLE IF NOT EXISTS trade_channel_confirmation (
 order_id BIGINT PRIMARY KEY, actual_confirm_date DATE NOT NULL, source_type VARCHAR(12) NOT NULL,
 recorded_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, CHECK(source_type IN ('RECEIPT','MANUAL'))
) ENGINE=InnoDB;
