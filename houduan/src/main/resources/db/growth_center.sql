-- 成长中心：成长计划、每日一题、题单收藏、题目版本、举报纠错
-- 执行前请先选择 algovize 数据库。脚本不包含 DROP/TRUNCATE，可重复执行。

CREATE TABLE IF NOT EXISTS `growth_plan` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `title` VARCHAR(200) NOT NULL,
    `goal` TEXT,
    `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/ACTIVE/COMPLETED/ARCHIVED',
    `source` VARCHAR(20) NOT NULL DEFAULT 'CUSTOM' COMMENT 'AI/CUSTOM',
    `start_date` DATE NOT NULL,
    `end_date` DATE NOT NULL,
    `duration_days` INT NOT NULL,
    `daily_problem_count` INT NOT NULL DEFAULT 1,
    `daily_learning_minutes` INT NOT NULL DEFAULT 30,
    `activated_at` DATETIME DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_growth_plan_user_status` (`user_id`, `status`),
    KEY `idx_growth_plan_dates` (`start_date`, `end_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户成长计划';

CREATE TABLE IF NOT EXISTS `growth_plan_day` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `plan_id` BIGINT NOT NULL,
    `day_number` INT NOT NULL,
    `task_date` DATE NOT NULL,
    `title` VARCHAR(200) NOT NULL,
    `learning_content` TEXT,
    `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/COMPLETED',
    `completed_at` DATETIME DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_growth_plan_day_number` (`plan_id`, `day_number`),
    UNIQUE KEY `uk_growth_plan_day_date` (`plan_id`, `task_date`),
    KEY `idx_growth_plan_day_date_status` (`task_date`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='成长计划逐日任务';

CREATE TABLE IF NOT EXISTS `growth_plan_day_problem` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `day_id` BIGINT NOT NULL,
    `problem_id` BIGINT NOT NULL,
    `sort_order` INT NOT NULL DEFAULT 0,
    `is_core` TINYINT(1) NOT NULL DEFAULT 0,
    `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/AC',
    `accepted_at` DATETIME DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_growth_day_problem` (`day_id`, `problem_id`),
    KEY `idx_growth_day_problem_problem` (`problem_id`, `status`),
    KEY `idx_growth_day_problem_day` (`day_id`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='成长计划每日题目';

CREATE TABLE IF NOT EXISTS `learning_setting` (
    `user_id` BIGINT NOT NULL,
    `email_enabled` TINYINT(1) NOT NULL DEFAULT 0,
    `reminder_time` TIME NOT NULL DEFAULT '20:00:00',
    `last_reminder_date` DATE DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学习提醒设置';

CREATE TABLE IF NOT EXISTS `oj_daily_problem` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `problem_id` BIGINT NOT NULL,
    `problem_date` DATE NOT NULL,
    `created_by` VARCHAR(100) DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_oj_daily_problem_date` (`problem_date`),
    KEY `idx_oj_daily_problem_problem` (`problem_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='平台每日一题';

CREATE TABLE IF NOT EXISTS `oj_daily_checkin` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `checkin_date` DATE NOT NULL,
    `problem_id` BIGINT NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_oj_daily_checkin_user_date` (`user_id`, `checkin_date`),
    KEY `idx_oj_daily_checkin_user_date_desc` (`user_id`, `checkin_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='每日一题打卡';

CREATE TABLE IF NOT EXISTS `oj_problem_list` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `name` VARCHAR(100) NOT NULL,
    `description` VARCHAR(500) DEFAULT NULL,
    `is_default` TINYINT(1) NOT NULL DEFAULT 0,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_oj_problem_list_user_name` (`user_id`, `name`),
    KEY `idx_oj_problem_list_user` (`user_id`, `is_default`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户题单与默认收藏夹';

CREATE TABLE IF NOT EXISTS `oj_problem_list_item` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `list_id` BIGINT NOT NULL,
    `problem_id` BIGINT NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_oj_problem_list_item` (`list_id`, `problem_id`),
    KEY `idx_oj_problem_list_item_problem` (`problem_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='题单题目';

CREATE TABLE IF NOT EXISTS `oj_problem_version` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `problem_id` BIGINT NOT NULL,
    `version_no` INT NOT NULL,
    `problem_no` VARCHAR(32) NOT NULL,
    `title` VARCHAR(200) NOT NULL,
    `difficulty` VARCHAR(20) DEFAULT 'easy',
    `tags` VARCHAR(500) DEFAULT NULL,
    `companies` VARCHAR(500) NOT NULL DEFAULT '',
    `description` TEXT,
    `template` MEDIUMTEXT,
    `status` VARCHAR(20) DEFAULT 'ACTIVE',
    `change_note` VARCHAR(500) DEFAULT NULL,
    `created_by` VARCHAR(100) NOT NULL DEFAULT 'SYSTEM',
    `restored_from_version_id` BIGINT DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_oj_problem_version_no` (`problem_id`, `version_no`),
    KEY `idx_oj_problem_version_created` (`problem_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='OJ题目完整版本快照';

CREATE TABLE IF NOT EXISTS `oj_problem_report` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `problem_id` BIGINT NOT NULL,
    `user_id` BIGINT NOT NULL,
    `type` VARCHAR(30) NOT NULL COMMENT 'DESCRIPTION/TESTCASE/SOLUTION/OTHER',
    `description` TEXT NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RESOLVED/REJECTED',
    `admin_reply` TEXT,
    `handled_by` VARCHAR(100) DEFAULT NULL,
    `handled_at` DATETIME DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_oj_problem_report_status` (`status`, `created_at`),
    KEY `idx_oj_problem_report_problem` (`problem_id`, `created_at`),
    KEY `idx_oj_problem_report_user` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='OJ题目举报纠错';

SET @growth_schema = DATABASE();
SET @growth_version_column = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @growth_schema AND TABLE_NAME = 'submission' AND COLUMN_NAME = 'problem_version_id'
);
SET @growth_sql = IF(@growth_version_column = 0,
    'ALTER TABLE `submission` ADD COLUMN `problem_version_id` BIGINT DEFAULT NULL COMMENT ''提交时题目版本ID'' AFTER `problem_id`, ADD KEY `idx_submission_problem_version` (`problem_version_id`)',
    'SELECT ''submission.problem_version_id 已存在'' AS message');
PREPARE growth_stmt FROM @growth_sql;
EXECUTE growth_stmt;
DEALLOCATE PREPARE growth_stmt;

-- 为已有题目建立当前内容 v1；已有任何版本快照的题目不会重复写入。
INSERT INTO `oj_problem_version`
    (`problem_id`, `version_no`, `problem_no`, `title`, `difficulty`, `tags`, `companies`, `description`, `template`, `status`, `change_note`, `created_by`, `created_at`)
SELECT p.`id`, 1, p.`problem_no`, p.`title`, p.`difficulty`, p.`tags`, COALESCE(p.`companies`, ''), p.`description`, p.`template`, p.`status`, '现有题目初始快照', 'MIGRATION', COALESCE(p.`updated_at`, NOW())
FROM `oj_problem` p
WHERE NOT EXISTS (SELECT 1 FROM `oj_problem_version` v WHERE v.`problem_id` = p.`id`);
