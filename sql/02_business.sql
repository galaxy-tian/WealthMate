USE advisor_unified_v3;

SET FOREIGN_KEY_CHECKS=0;

CREATE TABLE `account_position` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `wealth_account_id` bigint NOT NULL,
  `fund_id` bigint NOT NULL,
  `share_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `market_value` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `cost_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_account_fund` (`wealth_account_id`,`fund_id`),
  KEY `idx_account_position_fund_id` (`fund_id`),
  KEY `idx_account_position_account_fund` (`wealth_account_id`,`fund_id`),
  CONSTRAINT `fk_account_position_account` FOREIGN KEY (`wealth_account_id`) REFERENCES `wealth_account` (`id`),
  CONSTRAINT `fk_account_position_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `account_rebalance` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `rebalance_no` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `account_id` bigint NOT NULL,
  `customer_id` bigint DEFAULT NULL,
  `product_id` bigint NOT NULL,
  `strategy_id` bigint DEFAULT NULL,
  `trade_order_id` bigint DEFAULT NULL,
  `rebalance_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `total_asset` decimal(20,6) DEFAULT NULL,
  `available_amount` decimal(20,6) DEFAULT NULL,
  `before_risk_level` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `after_risk_level` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `max_deviation` decimal(10,6) DEFAULT NULL,
  `estimated_buy_amount` decimal(20,6) DEFAULT NULL,
  `estimated_sell_amount` decimal(20,6) DEFAULT NULL,
  `estimated_fee` decimal(20,6) DEFAULT NULL,
  `creator_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `confirmer_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `confirm_opinion` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `approved_by` bigint DEFAULT NULL,
  `approved_at` datetime DEFAULT NULL,
  `reject_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'CREATED',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `confirmed_at` datetime DEFAULT NULL,
  `completed_at` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_account_rebalance_no` (`rebalance_no`),
  KEY `idx_account_rebalance_account_id` (`account_id`),
  KEY `idx_account_rebalance_product_id` (`product_id`),
  KEY `idx_account_rebalance_status` (`status`),
  KEY `idx_account_rebalance_order_id` (`trade_order_id`),
  CONSTRAINT `fk_account_rebalance_account` FOREIGN KEY (`account_id`) REFERENCES `wealth_account` (`id`),
  CONSTRAINT `fk_account_rebalance_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `account_rebalance_detail` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `account_rebalance_id` bigint NOT NULL,
  `fund_id` bigint NOT NULL,
  `standard_weight` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `current_weight` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `weight_deviation` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `current_market_value` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `target_market_value` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `adjustment_direction` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'HOLD',
  `adjustment_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `estimated_share` decimal(20,6) DEFAULT NULL,
  `adjustment_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_account_rebalance_detail_task` (`account_rebalance_id`),
  KEY `idx_account_rebalance_detail_fund` (`fund_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `account_rebalance_snapshot` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `account_rebalance_id` bigint NOT NULL,
  `snapshot_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `fund_id` bigint NOT NULL,
  `weight` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `market_value` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `share` decimal(20,6) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_account_rebalance_snapshot_task` (`account_rebalance_id`),
  KEY `idx_account_rebalance_snapshot_type` (`snapshot_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `agreement_template` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `template_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `template_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `template_content` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `version` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_agreement_template_code_version` (`template_code`,`version`),
  KEY `idx_agreement_template_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `ai_conversation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `conversation_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `customer_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `title` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `scene` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ai_conversation_id` (`conversation_id`),
  KEY `idx_ai_conversation_customer_update` (`customer_id`,`update_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `ai_message` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `message_id` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `conversation_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `customer_id` bigint NOT NULL,
  `role` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `scene` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `content` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `client_request_id` varchar(80) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `model_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'OK',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ai_message_id` (`message_id`),
  UNIQUE KEY `uk_ai_message_request_role` (`customer_id`,`conversation_id`,`client_request_id`,`role`),
  KEY `idx_ai_message_conversation_time` (`conversation_id`,`create_time`),
  KEY `idx_ai_message_customer_time` (`customer_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `business_no_counter` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `counter_key` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `prefix` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL,
  `biz_date` date NOT NULL,
  `current_value` bigint NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_business_no_counter_key` (`counter_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `client_disclosure_read` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `disclosure_id` bigint NOT NULL,
  `customer_id` bigint NOT NULL,
  `read_status` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'UNREAD',
  `first_read_time` datetime DEFAULT NULL,
  `last_read_time` datetime DEFAULT NULL,
  `read_count` int NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_client_disclosure_read` (`disclosure_id`,`customer_id`),
  KEY `idx_client_disclosure_read_customer` (`customer_id`),
  CONSTRAINT `fk_client_disclosure_read_customer` FOREIGN KEY (`customer_id`) REFERENCES `customer` (`id`),
  CONSTRAINT `fk_client_disclosure_read_disclosure` FOREIGN KEY (`disclosure_id`) REFERENCES `portfolio_product_disclosure` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `client_investment_report` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `customer_id` bigint NOT NULL,
  `account_id` bigint NOT NULL,
  `report_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `report_period` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `period_start` date NOT NULL,
  `period_end` date NOT NULL,
  `report_title` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'GENERATED',
  `publish_time` datetime DEFAULT NULL,
  `generated_at` datetime DEFAULT NULL,
  `data_version` int NOT NULL DEFAULT '1',
  `summary` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `risk_notice` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `failure_step` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `failure_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `retryable` tinyint NOT NULL DEFAULT '1',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_client_report_no` (`report_no`),
  UNIQUE KEY `uk_client_report_effective` (`customer_id`,`account_id`,`report_type`,`report_period`),
  KEY `idx_client_report_customer` (`customer_id`),
  KEY `idx_client_report_account` (`account_id`),
  KEY `idx_client_report_period` (`period_start`,`period_end`),
  CONSTRAINT `fk_client_report_account` FOREIGN KEY (`account_id`) REFERENCES `wealth_account` (`id`),
  CONSTRAINT `fk_client_report_customer` FOREIGN KEY (`customer_id`) REFERENCES `customer` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `client_message` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `customer_id` bigint NOT NULL,
  `message_key` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `category` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `title` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `summary` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `content` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `priority` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'LOW',
  `action_text` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `action_path` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `related_type` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `related_id` bigint DEFAULT NULL,
  `read_status` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'UNREAD',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_client_message_key` (`message_key`),
  KEY `idx_client_message_customer` (`customer_id`),
  CONSTRAINT `fk_client_message_customer` FOREIGN KEY (`customer_id`) REFERENCES `customer` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `client_report_asset_allocation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_id` bigint NOT NULL,
  `allocation_date` date NOT NULL,
  `snapshot_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `asset_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `asset_ratio` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `asset_value` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_report_allocation_report` (`report_id`),
  CONSTRAINT `fk_report_allocation_report` FOREIGN KEY (`report_id`) REFERENCES `client_investment_report` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `client_report_asset_summary` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_id` bigint NOT NULL,
  `opening_asset` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `closing_asset` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `available_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `invested_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `period_income` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `cumulative_income` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `period_return` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `cumulative_return` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `benchmark_return` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `net_cash_flow` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_report_asset_summary` (`report_id`),
  CONSTRAINT `fk_report_asset_summary_report` FOREIGN KEY (`report_id`) REFERENCES `client_investment_report` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `client_report_curve` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_id` bigint NOT NULL,
  `curve_date` date NOT NULL,
  `asset_value` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `cumulative_income` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `benchmark_return` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `period_income` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_report_curve_date` (`report_id`,`curve_date`),
  CONSTRAINT `fk_report_curve_report` FOREIGN KEY (`report_id`) REFERENCES `client_investment_report` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `client_report_fee_summary` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_id` bigint NOT NULL,
  `fee_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `fee_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_report_fee_report` (`report_id`),
  CONSTRAINT `fk_report_fee_report` FOREIGN KEY (`report_id`) REFERENCES `client_investment_report` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `client_report_position` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_id` bigint NOT NULL,
  `product_id` bigint NOT NULL,
  `product_name_snapshot` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `opening_market_value` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `closing_market_value` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `holding_ratio` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `period_income` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `income_contribution` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `buy_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `redeem_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_report_position_report` (`report_id`),
  KEY `idx_report_position_product` (`product_id`),
  CONSTRAINT `fk_report_position_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`),
  CONSTRAINT `fk_report_position_report` FOREIGN KEY (`report_id`) REFERENCES `client_investment_report` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `client_report_risk_metric` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_id` bigint NOT NULL,
  `annual_volatility` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `max_drawdown` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `sharpe_ratio` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `concentration` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `risk_level` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'MEDIUM',
  `risk_change` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_report_risk_metric` (`report_id`),
  CONSTRAINT `fk_report_risk_metric_report` FOREIGN KEY (`report_id`) REFERENCES `client_investment_report` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `client_report_trade_summary` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_id` bigint NOT NULL,
  `trade_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `trade_count` int NOT NULL DEFAULT '0',
  `total_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `confirmed_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `failed_count` int NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_report_trade_report` (`report_id`),
  CONSTRAINT `fk_report_trade_report` FOREIGN KEY (`report_id`) REFERENCES `client_investment_report` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `customer` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `customer_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `customer_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `mobile` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `email` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `gender` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `age` int DEFAULT NULL,
  `region` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `risk_level` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_customer_no` (`customer_no`),
  KEY `idx_customer_mobile` (`mobile`),
  KEY `idx_customer_risk_level` (`risk_level`),
  KEY `idx_customer_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `customer_kyc_answer` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `customer_id` bigint NOT NULL,
  `question_id` bigint NOT NULL,
  `option_id` bigint DEFAULT NULL,
  `answer_text` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `batch_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `answered_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_customer_kyc_answer_customer_id` (`customer_id`),
  KEY `idx_customer_kyc_answer_batch_no` (`batch_no`),
  KEY `idx_customer_kyc_answer_question_id` (`question_id`),
  KEY `fk_customer_kyc_answer_option` (`option_id`),
  CONSTRAINT `fk_customer_kyc_answer_customer` FOREIGN KEY (`customer_id`) REFERENCES `customer` (`id`),
  CONSTRAINT `fk_customer_kyc_answer_option` FOREIGN KEY (`option_id`) REFERENCES `customer_kyc_option` (`id`),
  CONSTRAINT `fk_customer_kyc_answer_question` FOREIGN KEY (`question_id`) REFERENCES `customer_kyc_question` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `customer_kyc_option` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `question_id` bigint NOT NULL,
  `option_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `option_text` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL,
  `score` decimal(10,2) NOT NULL DEFAULT '0.00',
  `sort_no` int NOT NULL DEFAULT '0',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_customer_kyc_option_code` (`question_id`,`option_code`),
  KEY `idx_customer_kyc_option_question_id` (`question_id`),
  CONSTRAINT `fk_customer_kyc_option_question` FOREIGN KEY (`question_id`) REFERENCES `customer_kyc_question` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `customer_kyc_question` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `questionnaire_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `questionnaire_title` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `questionnaire_version` int NOT NULL DEFAULT '1',
  `effective_from` datetime DEFAULT NULL,
  `effective_to` datetime DEFAULT NULL,
  `test_data` tinyint(1) NOT NULL DEFAULT '0',
  `question_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `question_text` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL,
  `question_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'SINGLE',
  `sort_no` int NOT NULL DEFAULT '0',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_customer_kyc_question_code` (`question_code`),
  KEY `idx_customer_kyc_question_status` (`status`),
  KEY `idx_customer_kyc_question_current` (`questionnaire_code`,`questionnaire_version`,`status`,`test_data`,`effective_from`,`effective_to`,`sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `customer_risk_assessment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `customer_id` bigint NOT NULL,
  `batch_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `total_score` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `risk_level` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `assess_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `expire_time` datetime DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'VALID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_customer_risk_assessment_batch` (`batch_no`),
  KEY `idx_customer_risk_assessment_customer_id` (`customer_id`),
  KEY `idx_customer_risk_assessment_status` (`status`),
  CONSTRAINT `fk_customer_risk_assessment_customer` FOREIGN KEY (`customer_id`) REFERENCES `customer` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `delivery_order` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `delivery_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `order_id` bigint NOT NULL,
  `order_item_id` bigint NOT NULL,
  `wealth_account_id` bigint NOT NULL,
  `fund_id` bigint NOT NULL,
  `direction` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL,
  `confirmed_amount` decimal(20,6) DEFAULT NULL,
  `confirmed_share` decimal(20,6) DEFAULT NULL,
  `result` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'SUCCESS / FAILED',
  `error_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `error_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `confirmed_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_delivery_no` (`delivery_no`),
  KEY `idx_delivery_order_order_id` (`order_id`),
  KEY `idx_delivery_order_order_item_id` (`order_item_id`),
  KEY `idx_delivery_order_account_id` (`wealth_account_id`),
  KEY `idx_delivery_order_result` (`result`),
  KEY `fk_delivery_order_fund` (`fund_id`),
  CONSTRAINT `fk_delivery_order_account` FOREIGN KEY (`wealth_account_id`) REFERENCES `wealth_account` (`id`),
  CONSTRAINT `fk_delivery_order_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`),
  CONSTRAINT `fk_delivery_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `trade_order_item` (`id`),
  CONSTRAINT `fk_delivery_order_order` FOREIGN KEY (`order_id`) REFERENCES `trade_order` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `derived_factor_calculation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `derived_factor_id` bigint NOT NULL,
  `calculation_date` date NOT NULL,
  `calculation_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING',
  `total_fund_count` int NOT NULL DEFAULT '0',
  `success_count` int NOT NULL DEFAULT '0',
  `failure_count` int NOT NULL DEFAULT '0',
  `error_message` text COLLATE utf8mb4_unicode_ci,
  `started_at` datetime DEFAULT NULL,
  `finished_at` datetime DEFAULT NULL,
  `operator_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_derived_calc_factor_date` (`derived_factor_id`,`calculation_date`),
  KEY `idx_derived_calc_status` (`calculation_status`),
  CONSTRAINT `fk_derived_calc_factor` FOREIGN KEY (`derived_factor_id`) REFERENCES `ua_factor` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `derived_factor_result_detail` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `result_id` bigint NOT NULL,
  `base_factor_id` bigint NOT NULL,
  `raw_value` decimal(20,6) DEFAULT NULL,
  `processed_value` decimal(20,6) DEFAULT NULL,
  `standardized_value` decimal(20,6) DEFAULT NULL,
  `weighted_score` decimal(20,6) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_derived_result_detail_result` (`result_id`),
  KEY `fk_derived_result_detail_factor` (`base_factor_id`),
  CONSTRAINT `fk_derived_result_detail_factor` FOREIGN KEY (`base_factor_id`) REFERENCES `ua_factor` (`id`),
  CONSTRAINT `fk_derived_result_detail_result` FOREIGN KEY (`result_id`) REFERENCES `ua_factor_value` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `error_handling_task` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `error_task_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `delivery_order_id` bigint NOT NULL,
  `original_order_id` bigint NOT NULL,
  `original_order_item_id` bigint NOT NULL,
  `wealth_account_id` bigint NOT NULL,
  `original_fund_id` bigint NOT NULL,
  `replacement_fund_id` bigint DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / REPLACED / RESUBMITTED / CLOSED',
  `error_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_error_task_no` (`error_task_no`),
  KEY `idx_error_handling_delivery_id` (`delivery_order_id`),
  KEY `idx_error_handling_order_id` (`original_order_id`),
  KEY `idx_error_handling_account_id` (`wealth_account_id`),
  KEY `idx_error_handling_status` (`status`),
  KEY `fk_error_handling_order_item` (`original_order_item_id`),
  KEY `fk_error_handling_original_fund` (`original_fund_id`),
  KEY `fk_error_handling_replacement_fund` (`replacement_fund_id`),
  CONSTRAINT `fk_error_handling_account` FOREIGN KEY (`wealth_account_id`) REFERENCES `wealth_account` (`id`),
  CONSTRAINT `fk_error_handling_delivery` FOREIGN KEY (`delivery_order_id`) REFERENCES `delivery_order` (`id`),
  CONSTRAINT `fk_error_handling_order` FOREIGN KEY (`original_order_id`) REFERENCES `trade_order` (`id`),
  CONSTRAINT `fk_error_handling_order_item` FOREIGN KEY (`original_order_item_id`) REFERENCES `trade_order_item` (`id`),
  CONSTRAINT `fk_error_handling_original_fund` FOREIGN KEY (`original_fund_id`) REFERENCES `ua_fund` (`id`),
  CONSTRAINT `fk_error_handling_replacement_fund` FOREIGN KEY (`replacement_fund_id`) REFERENCES `ua_fund` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `error_trade_handle_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `error_record_id` bigint NOT NULL,
  `operation_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `before_status` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `after_status` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `original_fund_id` bigint DEFAULT NULL,
  `replacement_fund_id` bigint DEFAULT NULL,
  `operation_content` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `operator_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_error_trade_log_record` (`error_record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `error_trade_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `error_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `settlement_id` bigint NOT NULL,
  `order_id` bigint NOT NULL,
  `order_detail_id` bigint NOT NULL,
  `product_id` bigint NOT NULL,
  `account_id` bigint NOT NULL,
  `original_fund_id` bigint NOT NULL,
  `error_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `error_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `failed_amount` decimal(20,6) DEFAULT NULL,
  `failed_share` decimal(20,6) DEFAULT NULL,
  `handle_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'OPEN',
  `handle_method` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `replacement_fund_id` bigint DEFAULT NULL,
  `retry_order_id` bigint DEFAULT NULL,
  `handler_id` bigint DEFAULT NULL,
  `handler_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `handle_opinion` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `resolved_at` datetime DEFAULT NULL,
  `closed_at` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_error_trade_no` (`error_no`),
  UNIQUE KEY `uk_error_trade_settlement` (`settlement_id`),
  KEY `idx_error_trade_order` (`order_id`),
  KEY `idx_error_trade_account` (`account_id`),
  KEY `idx_error_trade_status` (`handle_status`),
  KEY `idx_error_trade_type` (`error_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `error_trade_replacement_candidate` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `error_record_id` bigint NOT NULL,
  `candidate_fund_id` bigint NOT NULL,
  `similarity_score` decimal(10,2) NOT NULL DEFAULT '0.00',
  `risk_match` tinyint(1) NOT NULL DEFAULT '1',
  `type_match` tinyint(1) NOT NULL DEFAULT '1',
  `liquidity_score` decimal(10,2) NOT NULL DEFAULT '80.00',
  `selection_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `recommended` tinyint(1) NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_error_candidate` (`error_record_id`,`candidate_fund_id`),
  KEY `idx_error_candidate_record` (`error_record_id`),
  KEY `idx_error_candidate_fund` (`candidate_fund_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `factor_data_source` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `source_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `source_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `config_summary` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `last_sync_time` datetime DEFAULT NULL,
  `description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_factor_data_source_name` (`source_name`),
  KEY `idx_factor_data_source_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `factor_import_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `batch_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `factor_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `file_name` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `source_type` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `import_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING',
  `total_count` int NOT NULL DEFAULT '0',
  `success_count` int NOT NULL DEFAULT '0',
  `fail_count` int NOT NULL DEFAULT '0',
  `error_message` text COLLATE utf8mb4_unicode_ci,
  `operator_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `finish_time` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_factor_import_log_batch_no` (`batch_no`),
  KEY `idx_factor_import_log_status` (`import_status`),
  KEY `fk_factor_import_log_created_by` (`created_by`),
  KEY `idx_factor_import_log_factor_code` (`factor_code`),
  CONSTRAINT `fk_factor_import_log_created_by` FOREIGN KEY (`created_by`) REFERENCES `ua_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `factor_tree` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tree_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `tree_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `scene_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'SELECT_FUND / QUANT_RESEARCH / STYLE_INVEST',
  `description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_factor_tree_code` (`tree_code`),
  KEY `idx_factor_tree_scene_code` (`scene_code`),
  KEY `idx_factor_tree_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `factor_tree_node` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tree_id` bigint NOT NULL,
  `parent_id` bigint DEFAULT NULL,
  `node_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `node_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'CATEGORY / FACTOR',
  `factor_id` bigint DEFAULT NULL,
  `sort_no` int NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_factor_tree_node_tree_id` (`tree_id`),
  KEY `idx_factor_tree_node_parent_id` (`parent_id`),
  KEY `idx_factor_tree_node_factor_id` (`factor_id`),
  CONSTRAINT `fk_factor_tree_node_factor` FOREIGN KEY (`factor_id`) REFERENCES `ua_factor` (`id`),
  CONSTRAINT `fk_factor_tree_node_parent` FOREIGN KEY (`parent_id`) REFERENCES `factor_tree_node` (`id`),
  CONSTRAINT `fk_factor_tree_node_tree` FOREIGN KEY (`tree_id`) REFERENCES `factor_tree` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `fee_detail` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `fee_no` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `customer_id` bigint DEFAULT NULL,
  `account_id` bigint NOT NULL,
  `product_id` bigint NOT NULL,
  `order_id` bigint DEFAULT NULL,
  `trade_order_id` bigint DEFAULT NULL,
  `settlement_id` bigint DEFAULT NULL,
  `transaction_flow_id` bigint DEFAULT NULL,
  `delivery_order_id` bigint DEFAULT NULL,
  `business_key` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `source_type` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `source_id` bigint DEFAULT NULL,
  `reversal_of_fee_id` bigint DEFAULT NULL,
  `idempotency_key` varchar(160) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `fee_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `fee_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `fee_date` date NOT NULL,
  `fee_rate` decimal(10,6) DEFAULT NULL,
  `calculation_base` decimal(20,6) DEFAULT NULL,
  `fee_description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `charge_date` date DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'CHARGED',
  `create_time` datetime DEFAULT NULL,
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fee_detail_idempotency_key` (`idempotency_key`),
  KEY `idx_fee_detail_account_id` (`account_id`),
  KEY `idx_fee_detail_product_id` (`product_id`),
  KEY `idx_fee_detail_date` (`fee_date`),
  KEY `idx_fee_detail_transaction_flow_id` (`transaction_flow_id`),
  KEY `idx_fee_detail_delivery_order_id` (`delivery_order_id`),
  KEY `idx_fee_detail_business_key` (`business_key`),
  KEY `idx_fee_detail_source` (`source_type`,`source_id`),
  KEY `idx_fee_detail_reversal` (`reversal_of_fee_id`),
  CONSTRAINT `fk_fee_detail_account` FOREIGN KEY (`account_id`) REFERENCES `wealth_account` (`id`),
  CONSTRAINT `fk_fee_detail_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `fund_announcement` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `fund_id` bigint NOT NULL,
  `title` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `announcement_type` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `publish_date` date NOT NULL,
  `content` text COLLATE utf8mb4_unicode_ci,
  `source_url` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_fund_announcement_fund_id` (`fund_id`),
  KEY `idx_fund_announcement_publish_date` (`publish_date`),
  KEY `idx_fund_announcement_status` (`status`),
  CONSTRAINT `fk_fund_announcement_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `fund_holding` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `fund_id` bigint NOT NULL,
  `report_date` date NOT NULL,
  `holding_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `holding_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `holding_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `market_value` decimal(20,6) DEFAULT NULL,
  `ratio` decimal(10,6) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_fund_holding_fund_id` (`fund_id`),
  KEY `idx_fund_holding_report_date` (`report_date`),
  CONSTRAINT `fk_fund_holding_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `fund_industry_allocation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `fund_id` bigint NOT NULL,
  `report_date` date NOT NULL,
  `industry_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `ratio` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fund_industry_allocation` (`fund_id`,`report_date`,`industry_name`),
  KEY `idx_fund_industry_allocation_date` (`report_date`),
  CONSTRAINT `fk_fund_industry_allocation_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `fund_pool` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `fund_id` bigint NOT NULL,
  `pool_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'IN_POOL',
  `in_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `out_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fund_pool_fund` (`fund_id`),
  KEY `idx_fund_pool_status` (`pool_status`),
  KEY `fk_fund_pool_created_by` (`created_by`),
  CONSTRAINT `fk_fund_pool_created_by` FOREIGN KEY (`created_by`) REFERENCES `ua_user` (`id`),
  CONSTRAINT `fk_fund_pool_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `fund_pool_audit` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `fund_pool_id` bigint NOT NULL,
  `audit_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'IN / OUT',
  `audit_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING',
  `auditor_id` bigint DEFAULT NULL,
  `audit_opinion` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `audit_time` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_fund_pool_audit_pool_id` (`fund_pool_id`),
  KEY `idx_fund_pool_audit_status` (`audit_status`),
  KEY `fk_fund_pool_audit_auditor` (`auditor_id`),
  CONSTRAINT `fk_fund_pool_audit_auditor` FOREIGN KEY (`auditor_id`) REFERENCES `ua_user` (`id`),
  CONSTRAINT `fk_fund_pool_audit_pool` FOREIGN KEY (`fund_pool_id`) REFERENCES `fund_pool` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `income_detail` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `account_id` bigint NOT NULL,
  `product_id` bigint NOT NULL,
  `fund_id` bigint DEFAULT NULL,
  `income_date` date NOT NULL,
  `income_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `income_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `accumulated_income` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_income_detail_account_id` (`account_id`),
  KEY `idx_income_detail_product_id` (`product_id`),
  KEY `idx_income_detail_fund_id` (`fund_id`),
  KEY `idx_income_detail_date` (`income_date`),
  CONSTRAINT `fk_income_detail_account` FOREIGN KEY (`account_id`) REFERENCES `wealth_account` (`id`),
  CONSTRAINT `fk_income_detail_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`),
  CONSTRAINT `fk_income_detail_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `investment_agreement` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `agreement_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `customer_id` bigint NOT NULL,
  `product_id` bigint NOT NULL,
  `template_id` bigint NOT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'SIGNED' COMMENT 'SIGNED / REVOKED / TERMINATED',
  `signed_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `revoked_at` datetime DEFAULT NULL,
  `terminated_at` datetime DEFAULT NULL,
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_investment_agreement_no` (`agreement_no`),
  KEY `idx_investment_agreement_customer_id` (`customer_id`),
  KEY `idx_investment_agreement_product_id` (`product_id`),
  KEY `idx_investment_agreement_status` (`status`),
  KEY `fk_investment_agreement_template` (`template_id`),
  CONSTRAINT `fk_investment_agreement_customer` FOREIGN KEY (`customer_id`) REFERENCES `customer` (`id`),
  CONSTRAINT `fk_investment_agreement_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`),
  CONSTRAINT `fk_investment_agreement_template` FOREIGN KEY (`template_id`) REFERENCES `agreement_template` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `portfolio_holding` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_id` bigint NOT NULL,
  `fund_id` bigint NOT NULL,
  `target_weight` decimal(10,6) NOT NULL,
  `min_weight` decimal(10,6) DEFAULT NULL,
  `max_weight` decimal(10,6) DEFAULT NULL,
  `sort_no` int NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_fund` (`product_id`,`fund_id`),
  KEY `idx_portfolio_holding_fund_id` (`fund_id`),
  KEY `idx_portfolio_holding_product_fund` (`product_id`,`fund_id`),
  CONSTRAINT `fk_portfolio_holding_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`),
  CONSTRAINT `fk_portfolio_holding_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `portfolio_product` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `product_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `strategy_id` bigint DEFAULT NULL,
  `strategy_version` int DEFAULT NULL,
  `risk_level` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_return` decimal(10,6) DEFAULT NULL,
  `investment_horizon` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `min_holding_days` int DEFAULT NULL,
  `suitable_customer` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `product_tags` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `product_summary` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `invest_period` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'SHORT / MID / LONG',
  `product_type` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'FOF / FUND_INDEX / TIMING / ASSET_ALLOC',
  `description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PENDING_APPROVAL / APPROVED / REJECTED / LISTED / SUSPENDED / TERMINATED',
  `version` int NOT NULL DEFAULT '1',
  `current_scale` decimal(20,6) DEFAULT NULL,
  `scale_limit` decimal(20,6) DEFAULT NULL,
  `creator_id` bigint DEFAULT NULL,
  `creator_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `listed_time` datetime DEFAULT NULL,
  `terminated_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_portfolio_product_code` (`product_code`),
  KEY `idx_portfolio_product_strategy_id` (`strategy_id`),
  KEY `idx_portfolio_product_status` (`status`),
  KEY `idx_portfolio_product_status_code` (`status`,`product_code`),
  CONSTRAINT `fk_portfolio_product_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `portfolio_product_asset_allocation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_id` bigint NOT NULL,
  `asset_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_ratio` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `lower_limit` decimal(10,6) DEFAULT NULL,
  `upper_limit` decimal(10,6) DEFAULT NULL,
  `sort_no` int NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_asset_allocation` (`product_id`,`asset_type`),
  CONSTRAINT `fk_product_asset_allocation_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `portfolio_product_disclosure` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_id` bigint NOT NULL,
  `disclosure_no` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `title` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `disclosure_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `summary` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `content` text COLLATE utf8mb4_unicode_ci,
  `file_url` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `publish_time` datetime DEFAULT NULL,
  `effective_date` date DEFAULT NULL,
  `creator_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `visibility_scope` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PUBLIC',
  `important_flag` tinyint NOT NULL DEFAULT '0',
  `risk_level` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PUBLISHED',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_portfolio_product_disclosure_product_id` (`product_id`),
  KEY `idx_portfolio_product_disclosure_type` (`disclosure_type`),
  CONSTRAINT `fk_portfolio_product_disclosure_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `portfolio_product_disclosure_target` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `disclosure_id` bigint NOT NULL,
  `customer_id` bigint NOT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_disclosure_target_customer` (`disclosure_id`,`customer_id`),
  KEY `idx_disclosure_target_customer` (`customer_id`),
  CONSTRAINT `fk_disclosure_target_customer` FOREIGN KEY (`customer_id`) REFERENCES `customer` (`id`),
  CONSTRAINT `fk_disclosure_target_disclosure` FOREIGN KEY (`disclosure_id`) REFERENCES `portfolio_product_disclosure` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `portfolio_product_risk_metric` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_id` bigint NOT NULL,
  `calculation_date` date NOT NULL,
  `annual_return` decimal(10,6) DEFAULT NULL,
  `annual_volatility` decimal(10,6) DEFAULT NULL,
  `max_drawdown` decimal(10,6) DEFAULT NULL,
  `sharpe_ratio` decimal(10,6) DEFAULT NULL,
  `sortino_ratio` decimal(10,6) DEFAULT NULL,
  `calmar_ratio` decimal(10,6) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_risk_metric` (`product_id`,`calculation_date`),
  KEY `idx_portfolio_risk_metric_product_date_id` (`product_id`,`calculation_date`,`id`),
  CONSTRAINT `fk_product_risk_metric_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `portfolio_product_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_id` bigint NOT NULL,
  `min_buy_amount` decimal(20,6) DEFAULT NULL,
  `min_append_amount` decimal(20,6) DEFAULT NULL,
  `min_additional_amount` decimal(20,6) DEFAULT NULL,
  `min_redeem_amount` decimal(20,6) DEFAULT NULL,
  `min_redeem_share` decimal(20,6) DEFAULT NULL,
  `buy_fee_rate` decimal(10,6) DEFAULT NULL,
  `redeem_fee_rate` decimal(10,6) DEFAULT NULL,
  `advisory_fee_rate` decimal(10,6) DEFAULT NULL,
  `management_fee_rate` decimal(10,6) DEFAULT NULL,
  `performance_fee_rule` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `settlement_days` int DEFAULT NULL,
  `buy_confirm_days` int DEFAULT NULL,
  `redeem_confirm_days` int DEFAULT NULL,
  `allow_partial_redeem` tinyint NOT NULL DEFAULT '1',
  `allow_full_redeem` tinyint NOT NULL DEFAULT '1',
  `lock_period_days` int DEFAULT NULL,
  `fee_rule` text COLLATE utf8mb4_unicode_ci,
  `redeem_rule` text COLLATE utf8mb4_unicode_ci,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_portfolio_product_rule_product` (`product_id`),
  CONSTRAINT `fk_portfolio_product_rule_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `portfolio_product_version` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_id` bigint NOT NULL,
  `version` int NOT NULL DEFAULT '1',
  `strategy_snapshot` json DEFAULT NULL,
  `product_snapshot` json DEFAULT NULL,
  `fund_snapshot` json DEFAULT NULL,
  `rule_snapshot` json DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `created_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_version_snapshot` (`product_id`,`version`,`status`),
  CONSTRAINT `fk_product_version_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `position_change_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `wealth_account_id` bigint NOT NULL,
  `fund_id` bigint NOT NULL,
  `trade_order_id` bigint DEFAULT NULL,
  `delivery_order_id` bigint DEFAULT NULL,
  `business_key` varchar(128) DEFAULT NULL,
  `source_type` varchar(64) DEFAULT NULL,
  `source_id` bigint DEFAULT NULL,
  `change_type` varchar(64) NOT NULL,
  `before_quantity` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `change_quantity` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `after_quantity` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `unit_nav` decimal(20,6) DEFAULT NULL,
  `change_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `before_cost_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `cost_change_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `after_cost_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `is_reversal` tinyint(1) NOT NULL DEFAULT '0',
  `reversal_of_log_id` bigint DEFAULT NULL,
  `remark` varchar(500) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `created_by` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_position_change_delivery` (`delivery_order_id`,`wealth_account_id`,`fund_id`,`change_type`),
  KEY `idx_position_change_account_fund_time` (`wealth_account_id`,`fund_id`,`created_at`),
  KEY `idx_position_change_trade_order` (`trade_order_id`),
  KEY `idx_position_change_delivery_order` (`delivery_order_id`),
  KEY `idx_position_change_business_key` (`business_key`),
  KEY `idx_position_change_source` (`source_type`,`source_id`),
  KEY `idx_position_change_reversal` (`reversal_of_log_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `product_approval` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_id` bigint NOT NULL,
  `product_version` int DEFAULT '1',
  `audit_no` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `approval_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'LISTING',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED',
  `submitter_id` bigint DEFAULT NULL,
  `submitter_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `approver_id` bigint DEFAULT NULL,
  `auditor_id` bigint DEFAULT NULL,
  `auditor_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `opinion` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `audit_result` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `submitted_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `approved_at` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_approval_audit_no` (`audit_no`),
  KEY `idx_product_approval_product_id` (`product_id`),
  KEY `idx_product_approval_status` (`status`),
  CONSTRAINT `fk_product_approval_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `product_performance` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_id` bigint NOT NULL,
  `performance_date` date NOT NULL,
  `nav` decimal(20,6) NOT NULL,
  `daily_return` decimal(20,6) DEFAULT NULL,
  `cumulative_return` decimal(20,6) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_performance` (`product_id`,`performance_date`),
  KEY `idx_product_performance_date` (`performance_date`),
  KEY `idx_product_performance_product_date_id` (`product_id`,`performance_date`,`id`),
  CONSTRAINT `fk_product_performance_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `product_risk_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_id` bigint NOT NULL,
  `rule_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `rule_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `rule_value` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `enabled` tinyint NOT NULL DEFAULT '1',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_product_risk_rule_product_id` (`product_id`),
  CONSTRAINT `fk_product_risk_rule_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `rebalance_approval_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_id` bigint NOT NULL,
  `approval_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `approval_role` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `before_status` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `after_status` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `approval_result` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `approval_opinion` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `approver_id` bigint DEFAULT NULL,
  `approver_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `approval_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_rebalance_approval_no` (`approval_no`),
  KEY `idx_rebalance_approval_task_id` (`task_id`),
  KEY `idx_rebalance_approval_result` (`approval_result`),
  CONSTRAINT `fk_rebalance_approval_task` FOREIGN KEY (`task_id`) REFERENCES `rebalance_task` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `rebalance_comparison_snapshot` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_id` bigint NOT NULL,
  `fund_id` bigint NOT NULL,
  `before_weight` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `after_weight` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `target_weight` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `before_market_value` decimal(20,2) NOT NULL DEFAULT '0.00',
  `after_market_value` decimal(20,2) NOT NULL DEFAULT '0.00',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_rebalance_comparison_task_fund` (`task_id`,`fund_id`),
  KEY `idx_rebalance_comparison_fund` (`fund_id`),
  CONSTRAINT `fk_rebalance_comparison_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`),
  CONSTRAINT `fk_rebalance_comparison_task` FOREIGN KEY (`task_id`) REFERENCES `rebalance_task` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `rebalance_task` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `task_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `product_id` bigint DEFAULT NULL,
  `strategy_id` bigint DEFAULT NULL,
  `rule_id` bigint DEFAULT NULL,
  `source_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'MANUAL',
  `task_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING',
  `total_asset` decimal(20,2) NOT NULL DEFAULT '0.00',
  `estimated_buy_amount` decimal(20,2) NOT NULL DEFAULT '0.00',
  `estimated_sell_amount` decimal(20,2) NOT NULL DEFAULT '0.00',
  `estimated_fee` decimal(20,2) NOT NULL DEFAULT '0.00',
  `operator_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `confirm_time` datetime DEFAULT NULL,
  `complete_time` datetime DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `trigger_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'CREATED' COMMENT 'CREATED / ORDER_GENERATED / SUBMITTED / COMPLETED / CANCELLED',
  `created_by` bigint DEFAULT NULL,
  `approved_by` bigint DEFAULT NULL,
  `approved_at` datetime DEFAULT NULL,
  `reject_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_rebalance_task_no` (`task_no`),
  KEY `idx_rebalance_task_product_id` (`product_id`),
  KEY `idx_rebalance_task_status` (`status`),
  KEY `idx_rebalance_task_strategy_id` (`strategy_id`),
  KEY `idx_rebalance_task_task_status` (`task_status`),
  KEY `idx_rebalance_task_source_type` (`source_type`),
  KEY `fk_rebalance_task_rule` (`rule_id`),
  CONSTRAINT `fk_rebalance_task_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`),
  CONSTRAINT `fk_rebalance_task_rule` FOREIGN KEY (`rule_id`) REFERENCES `strategy_rebalance_rule` (`id`),
  CONSTRAINT `fk_rebalance_task_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `rebalance_task_account` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_id` bigint NOT NULL,
  `wealth_account_id` bigint NOT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'MATCHED',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_account` (`task_id`,`wealth_account_id`),
  KEY `idx_rebalance_task_account_account_id` (`wealth_account_id`),
  CONSTRAINT `fk_rebalance_task_account_account` FOREIGN KEY (`wealth_account_id`) REFERENCES `wealth_account` (`id`),
  CONSTRAINT `fk_rebalance_task_account_task` FOREIGN KEY (`task_id`) REFERENCES `rebalance_task` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `rebalance_task_detail` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_id` bigint NOT NULL,
  `fund_id` bigint NOT NULL,
  `current_weight` decimal(10,6) DEFAULT NULL,
  `target_weight` decimal(10,6) DEFAULT NULL,
  `weight_deviation` decimal(10,6) DEFAULT NULL,
  `current_market_value` decimal(20,2) DEFAULT NULL,
  `target_market_value` decimal(20,2) DEFAULT NULL,
  `adjustment_direction` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `adjustment_amount` decimal(20,2) DEFAULT NULL,
  `estimated_share` decimal(24,6) DEFAULT NULL,
  `reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `old_weight` decimal(10,6) DEFAULT NULL,
  `new_weight` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `diff_weight` decimal(10,6) DEFAULT NULL,
  `trade_direction` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `estimate_amount` decimal(20,6) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_rebalance_task_detail` (`task_id`,`fund_id`),
  KEY `idx_rebalance_task_detail_fund_id` (`fund_id`),
  CONSTRAINT `fk_rebalance_task_detail_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`),
  CONSTRAINT `fk_rebalance_task_detail_task` FOREIGN KEY (`task_id`) REFERENCES `rebalance_task` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `strategy_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `strategy_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `strategy_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'ASSET_ALLOC / FOF / FUND_INDEX / TIMING',
  `risk_level` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `investment_objective` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `investment_horizon` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `target_return` decimal(10,6) DEFAULT NULL,
  `max_drawdown_limit` decimal(10,6) DEFAULT NULL,
  `applicable_customer` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'DRAFT',
  `version` int NOT NULL DEFAULT '1',
  `creator_id` bigint DEFAULT NULL,
  `creator_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_code` (`strategy_code`),
  KEY `idx_strategy_type` (`strategy_type`),
  KEY `idx_strategy_risk_level` (`risk_level`),
  KEY `idx_strategy_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_asset_allocation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `strategy_id` bigint NOT NULL,
  `asset_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_ratio` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `lower_limit` decimal(10,6) DEFAULT NULL,
  `upper_limit` decimal(10,6) DEFAULT NULL,
  `sort_no` int NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_asset_allocation` (`strategy_id`,`asset_type`),
  CONSTRAINT `fk_strategy_asset_allocation_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_backtest` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `backtest_no` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `backtest_name` varchar(120) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `strategy_id` bigint NOT NULL,
  `strategy_version` int NOT NULL DEFAULT '1',
  `start_date` date NOT NULL,
  `end_date` date NOT NULL,
  `initial_amount` decimal(20,2) NOT NULL DEFAULT '1000000.00',
  `benchmark_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'BALANCED_BENCHMARK',
  `benchmark_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '本地模拟基准',
  `rebalance_cycle` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'MONTHLY',
  `enable_rebalance` tinyint NOT NULL DEFAULT '1',
  `buy_fee_rate` decimal(10,6) NOT NULL DEFAULT '0.001000',
  `sell_fee_rate` decimal(10,6) NOT NULL DEFAULT '0.001000',
  `management_fee_rate` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `slippage_rate` decimal(10,6) NOT NULL DEFAULT '0.000500',
  `risk_free_rate` decimal(10,6) NOT NULL DEFAULT '0.020000',
  `missing_nav_method` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'FORWARD_FILL',
  `min_fund_count` int NOT NULL DEFAULT '2',
  `initial_build_day` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'START_DATE',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING',
  `progress` int NOT NULL DEFAULT '0',
  `current_step` varchar(120) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `error_message` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `creator_id` bigint DEFAULT NULL,
  `creator_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `annual_return` decimal(20,6) DEFAULT NULL,
  `max_drawdown` decimal(20,6) DEFAULT NULL,
  `volatility` decimal(20,6) DEFAULT NULL,
  `sharpe_ratio` decimal(20,6) DEFAULT NULL,
  `description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `started_at` datetime DEFAULT NULL,
  `finished_at` datetime DEFAULT NULL,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_backtest_no` (`backtest_no`),
  KEY `idx_strategy_backtest_strategy_id` (`strategy_id`),
  KEY `idx_strategy_backtest_status` (`status`),
  KEY `idx_strategy_backtest_strategy` (`strategy_id`),
  CONSTRAINT `fk_strategy_backtest_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_backtest_asset_snapshot` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `backtest_id` bigint NOT NULL,
  `snapshot_date` date NOT NULL,
  `asset_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `asset_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_ratio` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `actual_ratio` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `deviation` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `market_value` decimal(20,2) NOT NULL DEFAULT '0.00',
  `sort_no` int NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bt_asset_snapshot` (`backtest_id`,`snapshot_date`,`asset_type`),
  KEY `idx_bt_asset_backtest` (`backtest_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_backtest_holding` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `backtest_id` bigint NOT NULL,
  `snapshot_date` date NOT NULL,
  `fund_id` bigint NOT NULL,
  `fund_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `fund_name` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `fund_type` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `holding_units` decimal(24,6) NOT NULL DEFAULT '0.000000',
  `nav` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `market_value` decimal(20,2) NOT NULL DEFAULT '0.00',
  `weight` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `target_weight` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `deviation` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `cost_amount` decimal(20,2) NOT NULL DEFAULT '0.00',
  `floating_profit` decimal(20,2) NOT NULL DEFAULT '0.00',
  `sort_no` int NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bt_holding_snapshot` (`backtest_id`,`snapshot_date`,`fund_id`),
  KEY `idx_bt_holding_backtest` (`backtest_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_backtest_nav` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `backtest_id` bigint NOT NULL,
  `nav_date` date NOT NULL,
  `nav_value` decimal(20,6) NOT NULL,
  `cumulative_return` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `benchmark_nav` decimal(20,6) NOT NULL DEFAULT '1.000000',
  `benchmark_return` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `daily_return` decimal(20,6) DEFAULT NULL,
  `drawdown` decimal(20,6) DEFAULT NULL,
  `cash_amount` decimal(20,2) NOT NULL DEFAULT '0.00',
  `total_asset` decimal(20,2) NOT NULL DEFAULT '0.00',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_backtest_nav_date` (`backtest_id`,`nav_date`),
  UNIQUE KEY `uk_backtest_nav_date` (`backtest_id`,`nav_date`),
  KEY `idx_strategy_backtest_nav_date` (`nav_date`),
  CONSTRAINT `fk_strategy_backtest_nav_backtest` FOREIGN KEY (`backtest_id`) REFERENCES `strategy_backtest` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_backtest_result` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `backtest_id` bigint NOT NULL,
  `cumulative_return` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `annual_return` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `monthly_return` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `return_3m` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `return_6m` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `return_1y` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `benchmark_return` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `excess_return` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `annual_volatility` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `downside_volatility` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `max_drawdown` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `max_drawdown_start` date DEFAULT NULL,
  `max_drawdown_end` date DEFAULT NULL,
  `var_95` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `sharpe_ratio` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `sortino_ratio` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `calmar_ratio` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `information_ratio` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `rebalance_count` int NOT NULL DEFAULT '0',
  `trade_count` int NOT NULL DEFAULT '0',
  `total_fee` decimal(20,2) NOT NULL DEFAULT '0.00',
  `turnover_rate` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `win_rate` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `positive_day_ratio` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `longest_up_days` int NOT NULL DEFAULT '0',
  `longest_down_days` int NOT NULL DEFAULT '0',
  `nav_count` int NOT NULL DEFAULT '0',
  `report_summary` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_result_backtest` (`backtest_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_backtest_trade` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `backtest_id` bigint NOT NULL,
  `trade_no` varchar(48) COLLATE utf8mb4_unicode_ci NOT NULL,
  `trade_date` date NOT NULL,
  `fund_id` bigint NOT NULL,
  `fund_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `fund_name` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `trade_direction` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `trade_reason` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `trade_nav` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `before_weight` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `target_weight` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `after_weight` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `trade_amount` decimal(20,2) NOT NULL DEFAULT '0.00',
  `trade_units` decimal(24,6) NOT NULL DEFAULT '0.000000',
  `fee_amount` decimal(20,2) NOT NULL DEFAULT '0.00',
  `slippage_amount` decimal(20,2) NOT NULL DEFAULT '0.00',
  `turnover_rate` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bt_trade_no` (`trade_no`),
  KEY `idx_bt_trade_backtest` (`backtest_id`,`trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_factor_score` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `strategy_id` bigint NOT NULL,
  `fund_id` bigint NOT NULL,
  `score_date` date NOT NULL,
  `total_score` decimal(20,6) NOT NULL,
  `detail_json` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_fund_score` (`strategy_id`,`fund_id`,`score_date`),
  KEY `idx_strategy_factor_score_fund_id` (`fund_id`),
  CONSTRAINT `fk_strategy_factor_score_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`),
  CONSTRAINT `fk_strategy_factor_score_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_holding` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `strategy_id` bigint NOT NULL,
  `fund_id` bigint NOT NULL,
  `target_weight` decimal(10,6) NOT NULL,
  `lower_limit` decimal(10,6) DEFAULT NULL,
  `upper_limit` decimal(10,6) DEFAULT NULL,
  `role_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'CORE',
  `selection_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `factor_score` decimal(20,6) DEFAULT NULL,
  `sort_no` int NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_fund` (`strategy_id`,`fund_id`),
  KEY `idx_strategy_holding_fund_id` (`fund_id`),
  CONSTRAINT `fk_strategy_holding_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`),
  CONSTRAINT `fk_strategy_holding_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_holding_snapshot` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `strategy_id` bigint NOT NULL,
  `snapshot_date` date NOT NULL,
  `total_asset` decimal(20,2) NOT NULL DEFAULT '0.00',
  `cash_amount` decimal(20,2) NOT NULL DEFAULT '0.00',
  `fund_id` bigint NOT NULL,
  `fund_nav` decimal(20,6) NOT NULL DEFAULT '1.000000',
  `fund_share` decimal(24,6) NOT NULL DEFAULT '0.000000',
  `market_value` decimal(20,2) NOT NULL DEFAULT '0.00',
  `actual_weight` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `target_weight` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_snapshot_fund` (`strategy_id`,`snapshot_date`,`fund_id`),
  KEY `idx_strategy_snapshot_strategy_date` (`strategy_id`,`snapshot_date`),
  KEY `idx_strategy_snapshot_fund` (`fund_id`),
  CONSTRAINT `fk_strategy_snapshot_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`),
  CONSTRAINT `fk_strategy_snapshot_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_monitor_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `strategy_id` bigint NOT NULL,
  `rule_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `monitor_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `warning_level` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'MEDIUM',
  `threshold_value` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `comparison_operator` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'GT',
  `consecutive_days` int NOT NULL DEFAULT '1',
  `enabled` tinyint NOT NULL DEFAULT '1',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_monitor_rule_type` (`strategy_id`,`monitor_type`),
  KEY `idx_strategy_monitor_rule_strategy` (`strategy_id`),
  CONSTRAINT `fk_strategy_monitor_rule_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_performance` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `strategy_id` bigint NOT NULL,
  `performance_date` date NOT NULL,
  `nav_value` decimal(20,6) NOT NULL,
  `daily_return` decimal(20,6) DEFAULT NULL,
  `cumulative_return` decimal(20,6) DEFAULT NULL,
  `benchmark_nav` decimal(20,6) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_performance` (`strategy_id`,`performance_date`),
  KEY `idx_strategy_performance_date` (`performance_date`),
  CONSTRAINT `fk_strategy_performance_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_rebalance_check` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `strategy_id` bigint NOT NULL,
  `rule_id` bigint DEFAULT NULL,
  `check_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `trigger_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'NOT_TRIGGERED',
  `max_deviation` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `trigger_reason` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `total_asset` decimal(20,2) NOT NULL DEFAULT '0.00',
  `current_cash_ratio` decimal(10,6) NOT NULL DEFAULT '0.000000',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_strategy_rebalance_check_strategy` (`strategy_id`,`check_time`),
  KEY `idx_strategy_rebalance_check_status` (`trigger_status`),
  KEY `fk_strategy_rebalance_check_rule` (`rule_id`),
  CONSTRAINT `fk_strategy_rebalance_check_rule` FOREIGN KEY (`rule_id`) REFERENCES `strategy_rebalance_rule` (`id`),
  CONSTRAINT `fk_strategy_rebalance_check_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_rebalance_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `strategy_id` bigint NOT NULL,
  `before_snapshot` text COLLATE utf8mb4_unicode_ci,
  `after_snapshot` text COLLATE utf8mb4_unicode_ci,
  `reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'COMPLETED',
  `created_by` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_strategy_rebalance_record_strategy_id` (`strategy_id`),
  KEY `idx_strategy_rebalance_record_status` (`status`),
  KEY `fk_strategy_rebalance_record_created_by` (`created_by`),
  CONSTRAINT `fk_strategy_rebalance_record_created_by` FOREIGN KEY (`created_by`) REFERENCES `ua_user` (`id`),
  CONSTRAINT `fk_strategy_rebalance_record_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_rebalance_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `strategy_id` bigint NOT NULL,
  `rule_name` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `rebalance_mode` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'THRESHOLD',
  `threshold_value` decimal(10,6) DEFAULT NULL,
  `cycle` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `deviation_threshold` decimal(10,6) NOT NULL DEFAULT '0.050000',
  `single_fund_threshold` decimal(10,6) NOT NULL DEFAULT '0.050000',
  `asset_class_threshold` decimal(10,6) NOT NULL DEFAULT '0.080000',
  `min_trade_amount` decimal(20,6) DEFAULT NULL,
  `min_trade_ratio` decimal(10,6) NOT NULL DEFAULT '0.005000',
  `max_single_fund_weight` decimal(10,6) NOT NULL DEFAULT '0.350000',
  `max_company_concentration` decimal(10,6) NOT NULL DEFAULT '0.450000',
  `max_industry_concentration` decimal(10,6) NOT NULL DEFAULT '0.600000',
  `cash_reserve_ratio` decimal(10,6) NOT NULL DEFAULT '0.030000',
  `enabled` tinyint NOT NULL DEFAULT '1',
  `last_check_time` datetime DEFAULT NULL,
  `next_check_time` datetime DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_rebalance_rule_seed` (`strategy_id`,`rule_name`),
  KEY `idx_strategy_rebalance_rule_strategy_id` (`strategy_id`),
  KEY `idx_strategy_rebalance_rule_status` (`status`),
  CONSTRAINT `fk_strategy_rebalance_rule_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_risk_metric` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `strategy_id` bigint NOT NULL,
  `calculation_date` date NOT NULL,
  `annual_return` decimal(20,6) DEFAULT NULL,
  `annual_volatility` decimal(20,6) DEFAULT NULL,
  `max_drawdown` decimal(20,6) DEFAULT NULL,
  `sharpe_ratio` decimal(20,6) DEFAULT NULL,
  `sortino_ratio` decimal(20,6) DEFAULT NULL,
  `calmar_ratio` decimal(20,6) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_risk_metric` (`strategy_id`,`calculation_date`),
  CONSTRAINT `fk_strategy_risk_metric_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_warning` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `warning_no` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `strategy_id` bigint NOT NULL,
  `monitor_rule_id` bigint DEFAULT NULL,
  `warning_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `warning_level` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `warning_title` varchar(160) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `warning_content` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `metric_value` decimal(20,6) DEFAULT NULL,
  `threshold_value` decimal(20,6) DEFAULT NULL,
  `warning_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'OPEN',
  `trigger_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `warning_message` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'OPEN',
  `warning_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `handled_at` datetime DEFAULT NULL,
  `handled_by` bigint DEFAULT NULL,
  `handler_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `handle_opinion` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_warning_no` (`warning_no`),
  KEY `idx_strategy_warning_strategy_id` (`strategy_id`),
  KEY `idx_strategy_warning_status` (`status`),
  KEY `idx_strategy_warning_time` (`warning_time`),
  KEY `idx_strategy_warning_handled_by` (`handled_by`),
  KEY `idx_strategy_warning_rule` (`monitor_rule_id`),
  KEY `idx_strategy_warning_status_new` (`warning_status`),
  KEY `idx_strategy_warning_trigger_time` (`trigger_time`),
  CONSTRAINT `fk_strategy_warning_monitor_rule` FOREIGN KEY (`monitor_rule_id`) REFERENCES `strategy_monitor_rule` (`id`),
  CONSTRAINT `fk_strategy_warning_strategy` FOREIGN KEY (`strategy_id`) REFERENCES `strategy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `strategy_warning_handle_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `warning_id` bigint NOT NULL,
  `before_status` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `after_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `operation` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `opinion` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `operator_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_strategy_warning_log_warning` (`warning_id`,`create_time`),
  CONSTRAINT `fk_strategy_warning_log_warning` FOREIGN KEY (`warning_id`) REFERENCES `strategy_warning` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `suitability_check` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `customer_id` bigint NOT NULL,
  `product_id` bigint NOT NULL,
  `customer_risk_level` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `product_risk_level` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `check_result` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'PASS / FAIL / CONFIRM_REQUIRED',
  `mismatch_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `confirm_required` tinyint NOT NULL DEFAULT '0',
  `customer_confirmed` tinyint NOT NULL DEFAULT '0',
  `checked_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_suitability_check_customer_id` (`customer_id`),
  KEY `idx_suitability_check_product_id` (`product_id`),
  KEY `idx_suitability_check_result` (`check_result`),
  CONSTRAINT `fk_suitability_check_customer` FOREIGN KEY (`customer_id`) REFERENCES `customer` (`id`),
  CONSTRAINT `fk_suitability_check_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `sys_dict` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `dict_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `dict_label` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `dict_value` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `sort_no` int NOT NULL DEFAULT '0',
  `status` tinyint NOT NULL DEFAULT '1',
  `remark` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_dict_type_value` (`dict_type`,`dict_value`),
  KEY `idx_sys_dict_type` (`dict_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `sys_menu` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `parent_id` bigint DEFAULT NULL,
  `menu_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `menu_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `path` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `component` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `icon` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `sort_no` int NOT NULL DEFAULT '0',
  `status` tinyint NOT NULL DEFAULT '1',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_menu_code` (`menu_code`),
  KEY `idx_sys_menu_parent_id` (`parent_id`),
  CONSTRAINT `fk_sys_menu_parent` FOREIGN KEY (`parent_id`) REFERENCES `sys_menu` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `sys_operation_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint DEFAULT NULL,
  `operation` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `module` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `request_uri` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `request_method` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `ip` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `result` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `error_message` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_sys_operation_log_user_id` (`user_id`),
  KEY `idx_sys_operation_log_module` (`module`),
  KEY `idx_sys_operation_log_created_at` (`created_at`),
  CONSTRAINT `fk_sys_operation_log_user` FOREIGN KEY (`user_id`) REFERENCES `ua_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `sys_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `permission_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `permission_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `permission_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `path` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `request_method` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` tinyint NOT NULL DEFAULT '1',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_permission_code` (`permission_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `sys_role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `role_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `role_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` tinyint NOT NULL DEFAULT '1',
  `remark` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `sys_role_menu` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `role_id` bigint NOT NULL,
  `menu_id` bigint NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_role_menu` (`role_id`,`menu_id`),
  KEY `fk_sys_role_menu_menu` (`menu_id`),
  CONSTRAINT `fk_sys_role_menu_menu` FOREIGN KEY (`menu_id`) REFERENCES `sys_menu` (`id`),
  CONSTRAINT `fk_sys_role_menu_role` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `sys_role_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `role_id` bigint NOT NULL,
  `permission_id` bigint NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_role_permission` (`role_id`,`permission_id`),
  KEY `fk_sys_role_permission_permission` (`permission_id`),
  CONSTRAINT `fk_sys_role_permission_permission` FOREIGN KEY (`permission_id`) REFERENCES `sys_permission` (`id`),
  CONSTRAINT `fk_sys_role_permission_role` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `sys_user_role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_user_role` (`user_id`,`role_id`),
  KEY `fk_sys_user_role_role` (`role_id`),
  CONSTRAINT `fk_sys_user_role_role` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`),
  CONSTRAINT `fk_sys_user_role_user` FOREIGN KEY (`user_id`) REFERENCES `ua_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `trade_order` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `task_id` bigint DEFAULT NULL,
  `product_id` bigint NOT NULL,
  `wealth_account_id` bigint NOT NULL,
  `account_rebalance_id` bigint DEFAULT NULL,
  `original_order_id` bigint DEFAULT NULL,
  `original_delivery_id` bigint DEFAULT NULL,
  `error_record_id` bigint DEFAULT NULL,
  `original_fund_id` bigint DEFAULT NULL,
  `replacement_fund_id` bigint DEFAULT NULL,
  `business_key` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `order_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'REBALANCE / ACCOUNT_REBALANCE / ERROR_RETRY',
  `source_type` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'CREATED' COMMENT 'CREATED / SUBMITTED / REJECTED / CONFIRMED / FAILED',
  `reject_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `submitted_at` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_trade_order_no` (`order_no`),
  UNIQUE KEY `uk_trade_order_business_key` (`business_key`),
  KEY `idx_trade_order_task_id` (`task_id`),
  KEY `idx_trade_order_product_id` (`product_id`),
  KEY `idx_trade_order_account_id` (`wealth_account_id`),
  KEY `idx_trade_order_status` (`status`),
  KEY `idx_trade_order_account_rebalance` (`account_rebalance_id`),
  KEY `idx_trade_order_error_record` (`error_record_id`),
  CONSTRAINT `fk_trade_order_account` FOREIGN KEY (`wealth_account_id`) REFERENCES `wealth_account` (`id`),
  CONSTRAINT `fk_trade_order_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`),
  CONSTRAINT `fk_trade_order_task` FOREIGN KEY (`task_id`) REFERENCES `rebalance_task` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `trade_order_item` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `fund_id` bigint NOT NULL,
  `direction` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'BUY / SELL',
  `amount` decimal(20,6) DEFAULT NULL,
  `share_amount` decimal(20,6) DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'CREATED',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_trade_order_item_order_id` (`order_id`),
  KEY `idx_trade_order_item_fund_id` (`fund_id`),
  CONSTRAINT `fk_trade_order_item_fund` FOREIGN KEY (`fund_id`) REFERENCES `ua_fund` (`id`),
  CONSTRAINT `fk_trade_order_item_order` FOREIGN KEY (`order_id`) REFERENCES `trade_order` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `trade_reconciliation_issue` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `issue_code` varchar(64) NOT NULL,
  `issue_type` varchar(64) NOT NULL,
  `risk_level` varchar(16) NOT NULL,
  `status` varchar(64) NOT NULL,
  `title` varchar(200) NOT NULL,
  `description` text,
  `wealth_account_id` bigint DEFAULT NULL,
  `source_trade_order_id` bigint DEFAULT NULL,
  `source_delivery_order_id` bigint DEFAULT NULL,
  `source_audit_no` varchar(64) DEFAULT NULL,
  `blocking_reasons` varchar(500) DEFAULT NULL,
  `evidence_level` varchar(64) DEFAULT NULL,
  `detail_json` json DEFAULT NULL,
  `discovered_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `last_reviewed_at` datetime DEFAULT NULL,
  `resolution_note` varchar(500) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_trade_reconciliation_issue_code` (`issue_code`),
  KEY `idx_trade_reconciliation_issue_status` (`status`),
  KEY `idx_trade_reconciliation_issue_account` (`wealth_account_id`),
  KEY `idx_trade_reconciliation_issue_source_order` (`source_trade_order_id`),
  KEY `idx_trade_reconciliation_issue_source_delivery` (`source_delivery_order_id`),
  KEY `idx_trade_reconciliation_issue_audit_no` (`source_audit_no`),
  KEY `idx_trade_reconciliation_issue_risk_level` (`risk_level`),
  KEY `idx_trade_reconciliation_issue_discovered_at` (`discovered_at`),
  KEY `idx_trade_reconciliation_issue_status_risk` (`status`,`risk_level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `transaction_flow` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `account_id` bigint NOT NULL,
  `customer_id` bigint DEFAULT NULL,
  `product_id` bigint NOT NULL,
  `trade_order_id` bigint DEFAULT NULL,
  `delivery_order_id` bigint DEFAULT NULL,
  `business_key` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `source_type` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `source_id` bigint DEFAULT NULL,
  `reversal_of_flow_id` bigint DEFAULT NULL,
  `idempotency_key` varchar(160) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `flow_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `flow_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'BUY / REDEEM / FEE / DIVIDEND / TRANSFER',
  `amount` decimal(20,6) NOT NULL,
  `before_amount` decimal(20,6) DEFAULT NULL,
  `after_amount` decimal(20,6) DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'SUCCESS',
  `flow_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_transaction_flow_no` (`flow_no`),
  UNIQUE KEY `uk_transaction_flow_idempotency_key` (`idempotency_key`),
  KEY `idx_transaction_flow_account_id` (`account_id`),
  KEY `idx_transaction_flow_customer_id` (`customer_id`),
  KEY `idx_transaction_flow_product_id` (`product_id`),
  KEY `idx_transaction_flow_time` (`flow_time`),
  KEY `idx_transaction_flow_trade_order_id` (`trade_order_id`),
  KEY `idx_transaction_flow_delivery_order_id` (`delivery_order_id`),
  KEY `idx_transaction_flow_business_key` (`business_key`),
  KEY `idx_transaction_flow_source` (`source_type`,`source_id`),
  KEY `idx_transaction_flow_reversal` (`reversal_of_flow_id`),
  KEY `idx_transaction_flow_customer_account_time` (`customer_id`,`account_id`,`flow_time`,`id`),
  KEY `idx_transaction_flow_account_time` (`account_id`,`flow_time`,`id`),
  CONSTRAINT `fk_transaction_flow_account` FOREIGN KEY (`account_id`) REFERENCES `wealth_account` (`id`),
  CONSTRAINT `fk_transaction_flow_customer` FOREIGN KEY (`customer_id`) REFERENCES `customer` (`id`),
  CONSTRAINT `fk_transaction_flow_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `wealth_account` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `customer_id` bigint DEFAULT NULL,
  `account_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `customer_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `customer_name` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `product_id` bigint NOT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `is_test_data` tinyint(1) NOT NULL DEFAULT '0',
  `available_cash` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `frozen_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `total_asset` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_wealth_account_no` (`account_no`),
  KEY `idx_wealth_account_product_id` (`product_id`),
  KEY `idx_wealth_account_status` (`status`),
  KEY `idx_wealth_account_customer_id` (`customer_id`),
  KEY `idx_wealth_account_test_data` (`is_test_data`,`id`),
  KEY `idx_wealth_account_customer_status_asset` (`customer_id`,`is_test_data`,`status`,`total_asset`,`id`),
  KEY `idx_wealth_account_account_no` (`account_no`),
  KEY `idx_wealth_account_customer_name` (`customer_name`),
  CONSTRAINT `fk_wealth_account_customer` FOREIGN KEY (`customer_id`) REFERENCES `customer` (`id`),
  CONSTRAINT `fk_wealth_account_product` FOREIGN KEY (`product_id`) REFERENCES `portfolio_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `wealth_account_asset` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `account_id` bigint NOT NULL,
  `asset_date` date NOT NULL,
  `total_asset` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `available_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `frozen_amount` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `market_value` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `accumulated_income` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `daily_income` decimal(20,6) NOT NULL DEFAULT '0.000000',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_wealth_account_asset_date` (`account_id`,`asset_date`),
  KEY `idx_wealth_account_asset_date` (`asset_date`),
  CONSTRAINT `fk_wealth_account_asset_account` FOREIGN KEY (`account_id`) REFERENCES `wealth_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS=1;

ALTER TABLE ua_user ADD CONSTRAINT fk_identity_customer FOREIGN KEY(customer_id) REFERENCES customer(id);
CREATE TABLE client_identity_verification(id BIGINT PRIMARY KEY AUTO_INCREMENT,customer_id BIGINT NOT NULL,product_id BIGINT NOT NULL,verification_scene VARCHAR(32) DEFAULT 'PURCHASE',verification_method VARCHAR(32) DEFAULT 'PC_WEB',status VARCHAR(32) NOT NULL,verified_at DATETIME,remark VARCHAR(255),created_at DATETIME DEFAULT CURRENT_TIMESTAMP,updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,UNIQUE(customer_id,product_id,verification_scene),FOREIGN KEY(customer_id) REFERENCES customer(id),FOREIGN KEY(product_id) REFERENCES portfolio_product(id));
CREATE TABLE user_favorite(favorite_id BIGINT PRIMARY KEY AUTO_INCREMENT,user_id BIGINT NOT NULL,fund_id BIGINT NOT NULL,favorite_group VARCHAR(80),remark TEXT,created_time DATETIME DEFAULT CURRENT_TIMESTAMP,UNIQUE(user_id,fund_id,favorite_group),FOREIGN KEY(user_id) REFERENCES ua_user(id),FOREIGN KEY(fund_id) REFERENCES ua_fund(id));
CREATE TABLE user_recent_fund_view(view_id BIGINT PRIMARY KEY AUTO_INCREMENT,user_id BIGINT NOT NULL,fund_id BIGINT NOT NULL,source_page VARCHAR(200),view_time DATETIME DEFAULT CURRENT_TIMESTAMP,UNIQUE(user_id,fund_id),FOREIGN KEY(user_id) REFERENCES ua_user(id),FOREIGN KEY(fund_id) REFERENCES ua_fund(id));
CREATE TABLE user_saved_filter(filter_id BIGINT PRIMARY KEY AUTO_INCREMENT,user_id BIGINT NOT NULL,filter_name VARCHAR(160),filter_summary TEXT,filter_condition TEXT,hit_count BIGINT DEFAULT 0,created_time DATETIME DEFAULT CURRENT_TIMESTAMP,updated_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,FOREIGN KEY(user_id) REFERENCES ua_user(id));
CREATE TABLE fund_compare_record(compare_id BIGINT PRIMARY KEY AUTO_INCREMENT,user_id BIGINT NOT NULL,compare_dimension TEXT,fund_count INT,result_summary TEXT,created_time DATETIME DEFAULT CURRENT_TIMESTAMP,FOREIGN KEY(user_id) REFERENCES ua_user(id));
CREATE TABLE fund_compare_item(item_id BIGINT PRIMARY KEY AUTO_INCREMENT,compare_id BIGINT NOT NULL,fund_id BIGINT NOT NULL,display_order INT,FOREIGN KEY(compare_id) REFERENCES fund_compare_record(compare_id) ON DELETE CASCADE,FOREIGN KEY(fund_id) REFERENCES ua_fund(id));
CREATE TABLE ai_analysis_record(analysis_id BIGINT PRIMARY KEY AUTO_INCREMENT,user_id BIGINT,business_id BIGINT,business_type VARCHAR(64),request_payload LONGTEXT,response_text LONGTEXT,dify_workflow_id VARCHAR(100),error_message TEXT,status VARCHAR(32),created_time DATETIME DEFAULT CURRENT_TIMESTAMP,FOREIGN KEY(user_id) REFERENCES ua_user(id));
CREATE TABLE ai_recommend_record(recommend_id BIGINT PRIMARY KEY AUTO_INCREMENT,user_id BIGINT,recommend_scene VARCHAR(80),status VARCHAR(32),created_time DATETIME DEFAULT CURRENT_TIMESTAMP,FOREIGN KEY(user_id) REFERENCES ua_user(id));
CREATE TABLE ai_recommend_item(item_id BIGINT PRIMARY KEY AUTO_INCREMENT,recommend_id BIGINT,fund_id BIGINT,display_order INT,total_score_snapshot DECIMAL(12,5),recommend_level VARCHAR(50),tags TEXT,created_time DATETIME DEFAULT CURRENT_TIMESTAMP,reason TEXT,risk_warning TEXT,suitable_user TEXT,FOREIGN KEY(recommend_id) REFERENCES ai_recommend_record(recommend_id),FOREIGN KEY(fund_id) REFERENCES ua_fund(id));
CREATE TABLE data_import_batch(batch_id BIGINT PRIMARY KEY AUTO_INCREMENT,batch_no VARCHAR(100),file_name VARCHAR(256),file_hash VARCHAR(128),import_type VARCHAR(64),operator_id BIGINT,field_mapping TEXT,total_count INT,success_count INT,error_count INT,validate_summary TEXT,status VARCHAR(64),created_time DATETIME DEFAULT CURRENT_TIMESTAMP,finished_time DATETIME);
CREATE TABLE data_import_error(error_id BIGINT PRIMARY KEY AUTO_INCREMENT,batch_id BIGINT,row_no INT,fund_code VARCHAR(32),error_field VARCHAR(100),error_reason TEXT,raw_data LONGTEXT,created_time DATETIME DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE community_author_profile(author_id BIGINT PRIMARY KEY AUTO_INCREMENT,user_id BIGINT,nickname VARCHAR(80),avatar TEXT,intro TEXT,profile TEXT,bio TEXT,signature TEXT,description TEXT,article_count INT DEFAULT 0,follower_count INT DEFAULT 0,status VARCHAR(40),created_time DATETIME DEFAULT CURRENT_TIMESTAMP,updated_time DATETIME DEFAULT CURRENT_TIMESTAMP,FOREIGN KEY(user_id) REFERENCES ua_user(id));
CREATE TABLE community_post(post_id BIGINT PRIMARY KEY AUTO_INCREMENT,user_id BIGINT,author_id BIGINT,title VARCHAR(255),summary TEXT,content LONGTEXT,category VARCHAR(128),tags TEXT,cover TEXT,related_fund_id BIGINT,view_count INT DEFAULT 0,like_count INT DEFAULT 0,comment_count INT DEFAULT 0,status VARCHAR(32),created_time DATETIME DEFAULT CURRENT_TIMESTAMP,updated_time DATETIME DEFAULT CURRENT_TIMESTAMP,FOREIGN KEY(related_fund_id) REFERENCES ua_fund(id));
CREATE TABLE community_post_view(view_id BIGINT PRIMARY KEY AUTO_INCREMENT,user_id BIGINT,post_id BIGINT,ip_address VARCHAR(65),user_agent VARCHAR(500),view_time DATETIME DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE community_author_follow(follow_id BIGINT PRIMARY KEY AUTO_INCREMENT,user_id BIGINT,author_id BIGINT,created_time DATETIME DEFAULT CURRENT_TIMESTAMP,UNIQUE(user_id,author_id));
CREATE TABLE community_comment(comment_id BIGINT PRIMARY KEY AUTO_INCREMENT,post_id BIGINT,user_id BIGINT,content TEXT,status VARCHAR(32),like_count BIGINT DEFAULT 0,created_time DATETIME DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE community_like(like_id BIGINT PRIMARY KEY AUTO_INCREMENT,target_type VARCHAR(32),target_id BIGINT,user_id BIGINT,created_time DATETIME DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE fund_holding_report(report_id BIGINT PRIMARY KEY AUTO_INCREMENT,fund_id BIGINT,report_date DATE,report_type VARCHAR(32),stock_ratio DECIMAL(12,6),bond_ratio DECIMAL(12,6),cash_ratio DECIMAL(12,6),top10_concentration DECIMAL(12,6),FOREIGN KEY(fund_id) REFERENCES ua_fund(id));
CREATE TABLE fund_holding_detail(holding_id BIGINT PRIMARY KEY AUTO_INCREMENT,report_id BIGINT,security_code VARCHAR(32),security_name VARCHAR(100),security_type VARCHAR(64),industry_name VARCHAR(100),market_value DECIMAL(24,6),holding_ratio DECIMAL(14,6),FOREIGN KEY(report_id) REFERENCES fund_holding_report(report_id));
CREATE TABLE fund_attribution(attribution_id BIGINT PRIMARY KEY AUTO_INCREMENT,fund_id BIGINT,report_date DATE,period_code VARCHAR(12),allocation_effect DECIMAL(16,6),selection_effect DECIMAL(16,6),industry_effect DECIMAL(16,6),style_effect DECIMAL(16,6),attribution_summary TEXT,FOREIGN KEY(fund_id) REFERENCES ua_fund(id));


CREATE TABLE ua_product_favorite (
  user_id BIGINT NOT NULL, product_id BIGINT NOT NULL, added_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY(user_id,product_id), FOREIGN KEY(user_id) REFERENCES ua_user(id), FOREIGN KEY(product_id) REFERENCES portfolio_product(id));
CREATE TABLE ua_customer_preference (
  customer_id BIGINT PRIMARY KEY, objective VARCHAR(100), horizon VARCHAR(50), interests VARCHAR(150),
  FOREIGN KEY(customer_id) REFERENCES customer(id));
CREATE TABLE ua_bank_link (
  customer_id BIGINT NOT NULL, bank_name VARCHAR(64), last_four CHAR(4), purpose VARCHAR(120), sort_no INT NOT NULL,
  PRIMARY KEY(customer_id,sort_no), FOREIGN KEY(customer_id) REFERENCES customer(id));

CREATE INDEX idx_fee_statement_order ON fee_detail(order_id);
CREATE INDEX idx_fee_statement_trade ON fee_detail(trade_order_id);
CREATE INDEX idx_fee_statement_settlement ON fee_detail(settlement_id);
CREATE INDEX idx_income_scope ON income_detail(account_id,product_id,income_date,fund_id);
CREATE INDEX idx_ua_value_kind_date ON ua_factor_value(factor_id,target_type,value_date,target_id);
