-- Add only the network origin and a durable, per-pairing mailbox. No reset or seed import.
USE advisor_unified_v3;
SET @lan_origin_sql=IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
 AND table_name='ua_handoff' AND column_name='origin' AND column_type='enum(''LOCAL'',''FILE'')'),
 'ALTER TABLE ua_handoff MODIFY origin ENUM(''LOCAL'',''FILE'',''LAN'') NOT NULL','DO 0');
PREPARE lan_origin FROM @lan_origin_sql;
EXECUTE lan_origin;
DEALLOCATE PREPARE lan_origin;
CREATE TABLE IF NOT EXISTS ua_lan_transfer (
  seq BIGINT AUTO_INCREMENT PRIMARY KEY,
  channel CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  kind ENUM('OUTBOX','RESEARCH','SIGNAL') NOT NULL,
  digest CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  packet MEDIUMTEXT NOT NULL,
  owner_id BIGINT NULL,
  queued_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  delivered_at DATETIME(6) NULL,
  UNIQUE KEY one_copy(channel,kind,digest),
  KEY pending(channel,kind,delivered_at,seq),
  FOREIGN KEY(owner_id) REFERENCES ua_user(id),
  CHECK(JSON_VALID(packet)),
  CHECK((kind='RESEARCH' AND owner_id IS NULL) OR (kind<>'RESEARCH' AND owner_id IS NOT NULL))
) ENGINE=InnoDB;
-- On the trade PC: track only plans explicitly received on this channel.
CREATE TABLE IF NOT EXISTS ua_lan_receipt (
  channel CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  digest CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  revision BIGINT NOT NULL DEFAULT 0,
  acknowledged BIGINT NOT NULL DEFAULT 0,
  projection VARCHAR(512) NULL,
  PRIMARY KEY(channel,digest), FOREIGN KEY(digest) REFERENCES ua_handoff(digest),
  CHECK (revision >= acknowledged AND acknowledged >= 0)
) ENGINE=InnoDB;
-- On the factor PC: read-only business summary. Never an instruction to place an order or approve a product.
CREATE TABLE IF NOT EXISTS ua_lan_feedback (
  channel CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  digest CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  revision BIGINT NOT NULL,
  stage VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  profit DECIMAL(20,8), drawdown DECIMAL(20,8),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY(channel,digest), FOREIGN KEY(digest) REFERENCES ua_handoff(digest),
  CHECK (revision > 0)
) ENGINE=InnoDB;
-- Last confirmed counts are kept on the fund PC for disconnected review.
CREATE TABLE IF NOT EXISTS ua_lan_progress (
  channel CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  digest CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  summary VARCHAR(512) NOT NULL,
  PRIMARY KEY(channel,digest), FOREIGN KEY(digest) REFERENCES ua_handoff(digest), CHECK(JSON_VALID(summary))
) ENGINE=InnoDB;
INSERT INTO ua_release(release_id) VALUES('UA-LAN-v1') ON DUPLICATE KEY UPDATE release_id=release_id;
