-- Private transaction records. No new master data, no changes to historical instructions.
USE advisor_unified_v3;
CREATE TABLE IF NOT EXISTS trade_funding_rule (
 product_id BIGINT PRIMARY KEY, arrival_days SMALLINT NOT NULL DEFAULT 1,
 drift_limit DECIMAL(7,4) NOT NULL DEFAULT 3.00,
 CHECK (arrival_days BETWEEN 1 AND 30), CHECK (drift_limit > 0 AND drift_limit <= 100)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_funding_limit (
 product_id BIGINT NOT NULL, fund_id BIGINT NOT NULL, direction VARCHAR(4) NOT NULL,
 suspended BOOLEAN NOT NULL DEFAULT FALSE, minimum DECIMAL(20,2) NOT NULL DEFAULT 0, daily_limit DECIMAL(20,2),
 PRIMARY KEY(product_id,fund_id,direction), CHECK(direction IN ('BUY','SELL')),
 CHECK(minimum>=0 AND (daily_limit IS NULL OR daily_limit>=minimum))
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_receivable (
 delivery_id BIGINT PRIMARY KEY, order_id BIGINT NOT NULL, account_id BIGINT NOT NULL,
 confirmed_on DATE NOT NULL, due_on DATE, gross_amount DECIMAL(20,2) NOT NULL,
 fee DECIMAL(20,2) NOT NULL, net_amount DECIMAL(20,2) NOT NULL, paid_amount DECIMAL(20,2) NOT NULL DEFAULT 0,
 CHECK(gross_amount=net_amount+fee AND fee>=0 AND paid_amount BETWEEN 0 AND net_amount),
 KEY ix_receivable_account(account_id), KEY ix_receivable_order(order_id), KEY ix_due(due_on),
 FOREIGN KEY(delivery_id) REFERENCES delivery_order(id), FOREIGN KEY(order_id) REFERENCES trade_order(id)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_cash_receipt (
 voucher VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY, delivery_id BIGINT NOT NULL,
 amount DECIMAL(20,2) NOT NULL, paid_on DATE NOT NULL, operator_id BIGINT NOT NULL, flow_id BIGINT UNIQUE,
 registered_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), CHECK(amount>0),
 FOREIGN KEY(delivery_id) REFERENCES trade_receivable(delivery_id)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_rebalance_stage (
 sell_id BIGINT PRIMARY KEY, buy_id BIGINT NOT NULL UNIQUE, operator_id BIGINT NOT NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(sell_id) REFERENCES trade_order(id), FOREIGN KEY(buy_id) REFERENCES trade_order(id), CHECK(sell_id<>buy_id)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS trade_buy_reserve (
 order_id BIGINT PRIMARY KEY, amount DECIMAL(20,2) NOT NULL, released_at DATETIME,
 FOREIGN KEY(order_id) REFERENCES trade_order(id), CHECK(amount>0)
) ENGINE=InnoDB;
-- Contract captured at submission; never apply a new delay retroactively.
CREATE TABLE IF NOT EXISTS trade_funding_terms (
 order_id BIGINT PRIMARY KEY, arrival_days SMALLINT NOT NULL, CHECK(arrival_days BETWEEN 1 AND 30),
 FOREIGN KEY(order_id) REFERENCES trade_order(id)
) ENGINE=InnoDB;
