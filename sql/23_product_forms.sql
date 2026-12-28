USE advisor_unified_v3;
-- Product text and presentation metadata are separate from approved execution rates.
CREATE TABLE IF NOT EXISTS wm_product_form (
  product_id BIGINT PRIMARY KEY,
  payload JSON NOT NULL,
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  FOREIGN KEY(product_id) REFERENCES portfolio_product(id) ON DELETE CASCADE
);
