-- Trade-only extension. No change to shared fund/nav/user data. Reinstallable.
USE advisor_unified_v3;
CREATE TABLE IF NOT EXISTS trade_pricing_order (
  order_id BIGINT PRIMARY KEY, trade_date DATE NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_execution_price (
  delivery_id BIGINT PRIMARY KEY, nav_date DATE NOT NULL, confirmed_nav DECIMAL(20,8) NOT NULL,
  CHECK(confirmed_nav>0)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_fee_policy (
  product_id BIGINT PRIMARY KEY, cycle_months INT NOT NULL DEFAULT 1,
  effective_from DATE NOT NULL, annual_rate DECIMAL(10,8) NOT NULL,
  CHECK (cycle_months IN (1,3)), CHECK(annual_rate BETWEEN 0 AND 1)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_advice_accrual (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, account_id BIGINT NOT NULL, product_id BIGINT NOT NULL,
  fee_day DATE NOT NULL, cycle_end DATE NOT NULL, asset_base DECIMAL(20,6) NOT NULL,
  annual_rate DECIMAL(10,8) NOT NULL, day_count INT NOT NULL, accrued DECIMAL(24,12) NOT NULL,
  charged DECIMAL(20,2) NULL, flow_id BIGINT NULL, created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  created_by BIGINT NOT NULL, charged_by BIGINT NULL, charged_at DATETIME NULL, UNIQUE KEY uk_accrual (account_id,fee_day), KEY ix_period (account_id,cycle_end)
) ENGINE=InnoDB;

-- Rules are scoped to a product and a constituent. A zero rate is an explicit waiver.
CREATE TABLE IF NOT EXISTS trade_fund_tariff (
  product_id BIGINT NOT NULL, fund_id BIGINT NOT NULL, direction VARCHAR(4) NOT NULL,
  min_days INT NOT NULL DEFAULT 0, rate DECIMAL(10,8) NOT NULL,
  PRIMARY KEY(product_id,fund_id,direction,min_days), CHECK (rate BETWEEN 0 AND 1),
  CHECK ((direction='BUY' AND min_days=0) OR (direction='SELL' AND min_days>=0))
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_share_lot (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, account_id BIGINT NOT NULL,fund_id BIGINT NOT NULL,
  acquired DATE NOT NULL, shares DECIMAL(20,6) NOT NULL, remaining DECIMAL(20,6) NOT NULL,
  delivery_id BIGINT UNIQUE, CHECK(remaining>=0 AND remaining<=shares AND shares>0),
  KEY ix_fifo(account_id,fund_id,acquired,id)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_lot_use (
  delivery_id BIGINT NOT NULL,lot_id BIGINT NOT NULL,units DECIMAL(20,6) NOT NULL,
  holding_days INT NOT NULL, rate DECIMAL(10,8) NOT NULL, PRIMARY KEY(delivery_id,lot_id)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_buy_quote (
  order_id BIGINT NOT NULL, fund_id BIGINT NOT NULL, rate DECIMAL(10,8) NOT NULL,
  PRIMARY KEY(order_id,fund_id)
) ENGINE=InnoDB;
