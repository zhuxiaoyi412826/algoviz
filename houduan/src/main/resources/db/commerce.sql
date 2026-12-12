-- 商业化数据库脚本：执行前请选择 algovize 数据库。
-- 本脚本只新增表，并对 oj_problem / learning_path 幂等新增商业化字段；不会删除或清空数据。

CREATE TABLE IF NOT EXISTS `membership_plan` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `code` VARCHAR(32) NOT NULL COMMENT 'MONTHLY/YEARLY',
    `name` VARCHAR(100) NOT NULL,
    `duration_days` INT NOT NULL COMMENT '30/365',
    `price_cash` INT NOT NULL DEFAULT 0 COMMENT '人民币分',
    `price_coin` INT NOT NULL DEFAULT 0 COMMENT '金币价格，0表示不支持金币购买',
    `description` VARCHAR(1000) DEFAULT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`), UNIQUE KEY `uk_membership_plan_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会员套餐';

CREATE TABLE IF NOT EXISTS `membership_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `plan_id` BIGINT NOT NULL,
    `starts_at` DATETIME NOT NULL,
    `ends_at` DATETIME NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/REVOKED/EXPIRED',
    `source_type` VARCHAR(20) NOT NULL COMMENT 'ORDER/COIN/ADMIN',
    `source_id` VARCHAR(100) NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `revoked_at` DATETIME DEFAULT NULL,
    PRIMARY KEY (`id`), UNIQUE KEY `uk_membership_source` (`source_type`, `source_id`),
    KEY `idx_membership_user_end` (`user_id`, `status`, `ends_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会员开通与续费记录';

CREATE TABLE IF NOT EXISTS `coupon` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `code` VARCHAR(40) NOT NULL,
    `name` VARCHAR(100) NOT NULL,
    `coupon_type` VARCHAR(20) NOT NULL COMMENT 'AMOUNT/PERCENT',
    `discount_amount` INT NOT NULL DEFAULT 0 COMMENT '立减人民币分',
    `discount_percent` INT DEFAULT NULL COMMENT '1-99，减免百分比，20表示减免20%（即8折）',
    `min_amount` INT NOT NULL DEFAULT 0,
    `total_count` INT NOT NULL DEFAULT 0 COMMENT '0表示不限量',
    `claimed_count` INT NOT NULL DEFAULT 0,
    `per_user_limit` INT NOT NULL DEFAULT 1,
    `starts_at` DATETIME NOT NULL,
    `ends_at` DATETIME NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`), UNIQUE KEY `uk_coupon_code` (`code`),
    KEY `idx_coupon_valid` (`status`, `starts_at`, `ends_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='优惠券';

CREATE TABLE IF NOT EXISTS `user_coupon` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `coupon_id` BIGINT NOT NULL,
    `user_id` BIGINT NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE' COMMENT 'AVAILABLE/LOCKED/USED/EXPIRED',
    `locked_order_id` VARCHAR(64) DEFAULT NULL,
    `claimed_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `used_at` DATETIME DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_user_coupon_user` (`user_id`, `status`),
    KEY `idx_user_coupon_coupon` (`coupon_id`, `user_id`),
    KEY `idx_user_coupon_order` (`locked_order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户优惠券';

CREATE TABLE IF NOT EXISTS `promotion` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `name` VARCHAR(100) NOT NULL,
    `promotion_type` VARCHAR(20) NOT NULL COMMENT 'DISCOUNT/FLASH/GROUP',
    `item_type` VARCHAR(20) NOT NULL COMMENT 'MEMBERSHIP/PROBLEM/PATH/ALL',
    `item_id` VARCHAR(64) NOT NULL DEFAULT 'ALL',
    `discount_amount` INT NOT NULL DEFAULT 0,
    `discount_percent` INT DEFAULT NULL,
    `group_price` INT DEFAULT NULL,
    `group_size` INT DEFAULT NULL,
    `group_hours` INT NOT NULL DEFAULT 24,
    `priority` INT NOT NULL DEFAULT 0,
    `starts_at` DATETIME NOT NULL,
    `ends_at` DATETIME NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`), KEY `idx_promotion_item` (`item_type`, `item_id`, `status`, `starts_at`, `ends_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='促销与拼团活动';

CREATE TABLE IF NOT EXISTS `commerce_group` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `group_no` VARCHAR(64) NOT NULL,
    `promotion_id` BIGINT NOT NULL,
    `item_type` VARCHAR(20) NOT NULL,
    `item_id` VARCHAR(64) NOT NULL,
    `required_size` INT NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/FULFILLED/EXPIRED/REFUNDED',
    `expires_at` DATETIME NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `finished_at` DATETIME DEFAULT NULL,
    PRIMARY KEY (`id`), UNIQUE KEY `uk_commerce_group_no` (`group_no`),
    KEY `idx_commerce_group_expire` (`status`, `expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='拼团';

CREATE TABLE IF NOT EXISTS `commerce_order` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `order_id` VARCHAR(64) NOT NULL COMMENT '关联orders.order_id',
    `user_id` BIGINT NOT NULL,
    `item_type` VARCHAR(20) NOT NULL COMMENT 'MEMBERSHIP/PROBLEM/PATH',
    `item_id` VARCHAR(64) NOT NULL,
    `item_name` VARCHAR(200) NOT NULL,
    `original_amount` INT NOT NULL,
    `promotion_amount` INT NOT NULL DEFAULT 0,
    `coupon_amount` INT NOT NULL DEFAULT 0,
    `pay_amount` INT NOT NULL,
    `coin_amount` INT NOT NULL DEFAULT 0,
    `promotion_id` BIGINT DEFAULT NULL,
    `user_coupon_id` BIGINT DEFAULT NULL,
    `group_id` BIGINT DEFAULT NULL,
    `payment_method` VARCHAR(20) NOT NULL DEFAULT 'WECHAT' COMMENT 'WECHAT/COIN',
    `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PAID/GROUPING/FULFILLED/CLOSED/REFUNDED',
    `expires_at` DATETIME NOT NULL,
    `paid_at` DATETIME DEFAULT NULL,
    `refund_amount` INT NOT NULL DEFAULT 0,
    `refunded_at` DATETIME DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`), UNIQUE KEY `uk_commerce_order_id` (`order_id`),
    KEY `idx_commerce_order_user` (`user_id`, `created_at`),
    KEY `idx_commerce_order_group` (`group_id`, `status`),
    KEY `idx_commerce_order_reconcile` (`status`, `paid_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商业订单价格快照';

CREATE TABLE IF NOT EXISTS `commerce_group_member` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `group_id` BIGINT NOT NULL,
    `user_id` BIGINT NOT NULL,
    `order_id` VARCHAR(64) NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PAID/FULFILLED/REFUNDED/CLOSED',
    `paid_at` DATETIME DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`), UNIQUE KEY `uk_commerce_group_order` (`order_id`),
    UNIQUE KEY `uk_commerce_group_user` (`group_id`, `user_id`),
    KEY `idx_commerce_group_member_group` (`group_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='拼团成员';

CREATE TABLE IF NOT EXISTS `payment_fulfillment` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `order_id` VARCHAR(64) NOT NULL,
    `user_id` BIGINT NOT NULL,
    `fulfillment_type` VARCHAR(30) NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    `detail` VARCHAR(500) DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`), UNIQUE KEY `uk_payment_fulfillment_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='支付履约幂等记录';

CREATE TABLE IF NOT EXISTS `user_entitlement` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `target_type` VARCHAR(20) NOT NULL COMMENT 'PROBLEM/PATH',
    `target_id` BIGINT NOT NULL,
    `source_type` VARCHAR(20) NOT NULL COMMENT 'ORDER/COIN/ADMIN',
    `source_id` VARCHAR(100) NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    `unlocked_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `revoked_at` DATETIME DEFAULT NULL,
    PRIMARY KEY (`id`), UNIQUE KEY `uk_user_entitlement_target` (`user_id`, `target_type`, `target_id`),
    UNIQUE KEY `uk_user_entitlement_source` (`source_type`, `source_id`),
    KEY `idx_user_entitlement_user` (`user_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目和题单永久权益';

CREATE TABLE IF NOT EXISTS `commerce_invoice` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `invoice_no` VARCHAR(64) NOT NULL,
    `order_id` VARCHAR(64) NOT NULL,
    `user_id` BIGINT NOT NULL,
    `title` VARCHAR(200) NOT NULL,
    `tax_no` VARCHAR(50) DEFAULT NULL,
    `invoice_type` VARCHAR(20) NOT NULL DEFAULT 'PERSONAL' COMMENT 'PERSONAL/ENTERPRISE',
    `amount` INT NOT NULL,
    `email` VARCHAR(100) NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'APPLIED' COMMENT 'APPLIED/ISSUED/REJECTED/CANCELLED',
    `file_url` VARCHAR(500) DEFAULT NULL,
    `reject_reason` VARCHAR(500) DEFAULT NULL,
    `applied_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `handled_at` DATETIME DEFAULT NULL,
    PRIMARY KEY (`id`), UNIQUE KEY `uk_commerce_invoice_no` (`invoice_no`),
    UNIQUE KEY `uk_commerce_invoice_order` (`order_id`),
    KEY `idx_commerce_invoice_user` (`user_id`, `applied_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='发票申请，一票一订单';

CREATE TABLE IF NOT EXISTS `coin_transaction` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `biz_type` VARCHAR(40) NOT NULL,
    `source_id` VARCHAR(120) NOT NULL,
    `delta` INT NOT NULL COMMENT '正数收入，负数支出',
    `remark` VARCHAR(300) DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`), UNIQUE KEY `uk_coin_transaction_source` (`user_id`, `biz_type`, `source_id`),
    KEY `idx_coin_transaction_user` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='统一金币流水';

CREATE TABLE IF NOT EXISTS `coin_transfer` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `request_id` VARCHAR(100) NOT NULL,
    `sender_id` BIGINT NOT NULL,
    `receiver_id` BIGINT NOT NULL,
    `target_type` VARCHAR(20) NOT NULL DEFAULT 'SOLUTION',
    `target_id` BIGINT NOT NULL,
    `amount` INT NOT NULL COMMENT '10/20/50',
    `status` VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`), UNIQUE KEY `uk_coin_transfer_request` (`request_id`),
    KEY `idx_coin_transfer_sender` (`sender_id`, `created_at`),
    KEY `idx_coin_transfer_receiver` (`receiver_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='金币打赏';

INSERT IGNORE INTO `membership_plan` (`code`, `name`, `duration_days`, `price_cash`, `price_coin`, `description`)
VALUES ('MONTHLY', '月度会员', 30, 3000, 3000, '会员题与题单、会员学习看板、AI模拟面试复盘、去广告标识'),
       ('YEARLY', '年度会员', 365, 29800, 29800, '会员题与题单、会员学习看板、AI模拟面试复盘、去广告标识');

SET @schema_name = DATABASE();
SET @sql = (SELECT IF(COUNT(*)=0, 'ALTER TABLE `oj_problem` ADD COLUMN `is_vip` TINYINT(1) NOT NULL DEFAULT 0 COMMENT ''0公开 1会员内容'' AFTER `ac_rate`', 'SELECT 1') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=@schema_name AND TABLE_NAME='oj_problem' AND COLUMN_NAME='is_vip');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*)=0, 'ALTER TABLE `oj_problem` ADD COLUMN `price_cash` INT NOT NULL DEFAULT 0 COMMENT ''单买价格（分）'' AFTER `is_vip`', 'SELECT 1') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=@schema_name AND TABLE_NAME='oj_problem' AND COLUMN_NAME='price_cash');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*)=0, 'ALTER TABLE `oj_problem` ADD COLUMN `price_coin` INT NOT NULL DEFAULT 0 COMMENT ''单买金币价格'' AFTER `price_cash`', 'SELECT 1') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=@schema_name AND TABLE_NAME='oj_problem' AND COLUMN_NAME='price_coin');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*)=0, 'ALTER TABLE `learning_path` ADD COLUMN `is_vip` TINYINT(1) NOT NULL DEFAULT 0 COMMENT ''0公开 1会员内容'' AFTER `status`', 'SELECT 1') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=@schema_name AND TABLE_NAME='learning_path' AND COLUMN_NAME='is_vip');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*)=0, 'ALTER TABLE `learning_path` ADD COLUMN `price_cash` INT NOT NULL DEFAULT 0 COMMENT ''单买价格（分）'' AFTER `is_vip`', 'SELECT 1') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=@schema_name AND TABLE_NAME='learning_path' AND COLUMN_NAME='price_cash');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*)=0, 'ALTER TABLE `learning_path` ADD COLUMN `price_coin` INT NOT NULL DEFAULT 0 COMMENT ''单买金币价格'' AFTER `price_cash`', 'SELECT 1') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=@schema_name AND TABLE_NAME='learning_path' AND COLUMN_NAME='price_coin');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
