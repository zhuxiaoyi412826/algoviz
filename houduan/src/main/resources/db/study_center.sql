-- 学习中心：站内消息中心、计划补卡
-- 执行前请先选择 algovize 数据库。脚本不包含 DROP/TRUNCATE，可重复执行。

CREATE TABLE IF NOT EXISTS `user_message` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `type` VARCHAR(30) NOT NULL DEFAULT 'SYSTEM' COMMENT 'SYSTEM/REPORT/PLAN/COMMENT/WEEKLY_REPORT/ANNOUNCEMENT',
    `title` VARCHAR(200) NOT NULL,
    `content` TEXT,
    `link` VARCHAR(500) DEFAULT NULL,
    `is_read` TINYINT(1) NOT NULL DEFAULT 0,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_user_message_user_read` (`user_id`, `is_read`),
    KEY `idx_user_message_user_created` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='站内消息';

CREATE TABLE IF NOT EXISTS `growth_checkin_makeup` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `checkin_date` DATE NOT NULL,
    `reason` VARCHAR(200) DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_growth_makeup_user_date` (`user_id`, `checkin_date`),
    KEY `idx_growth_makeup_user_created` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='成长计划补卡';
