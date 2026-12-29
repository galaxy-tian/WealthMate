USE advisor_unified_v3;
-- Contents of an archived report never change when the market advances.
CREATE TABLE IF NOT EXISTS ua_research_brief (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  researcher BIGINT NOT NULL,
  title VARCHAR(80) NOT NULL,
  edition INT NOT NULL,
  document JSON NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  review_by BIGINT, verdict VARCHAR(20), opinion VARCHAR(160), reviewed_at DATETIME(3),
  UNIQUE(researcher,title,edition),
  FOREIGN KEY(researcher) REFERENCES ua_user(id),
  FOREIGN KEY(review_by) REFERENCES ua_user(id)
);
CREATE TABLE IF NOT EXISTS ua_research_draft (
  user_id BIGINT PRIMARY KEY, document JSON NOT NULL, revision BIGINT NOT NULL DEFAULT 1,
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  FOREIGN KEY(user_id) REFERENCES ua_user(id)
);
CREATE TABLE IF NOT EXISTS ua_research_batch (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  batch_no VARCHAR(48) UNIQUE NOT NULL, kind VARCHAR(32) NOT NULL, user_id BIGINT NOT NULL,
  from_day DATE NOT NULL, to_day DATE NOT NULL, row_count INT NOT NULL,
  source_name VARCHAR(120) NOT NULL, created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY(user_id) REFERENCES ua_user(id)
);
CREATE TABLE IF NOT EXISTS ua_index_quote (
  index_code VARCHAR(24) NOT NULL, index_name VARCHAR(60) NOT NULL, quote_day DATE NOT NULL,
  close_point DECIMAL(20,6) NOT NULL, turnover_yi DECIMAL(20,6), batch_no VARCHAR(48) NOT NULL,
  PRIMARY KEY(index_code,quote_day),
  CHECK(close_point>0),CHECK(turnover_yi>=0)
);
CREATE TABLE IF NOT EXISTS ua_research_import (
  user_id BIGINT PRIMARY KEY, imported_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY(user_id) REFERENCES ua_user(id)
);
