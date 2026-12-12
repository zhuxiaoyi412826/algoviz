-- 社区功能新增表；仅建表与表内索引，可重复执行。

CREATE TABLE IF NOT EXISTS `user_follow` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `follower_id` BIGINT NOT NULL COMMENT '关注者用户ID',
    `following_id` BIGINT NOT NULL COMMENT '被关注者用户ID',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_follow_pair` (`follower_id`, `following_id`),
    KEY `idx_user_follow_following` (`following_id`, `created_at`),
    KEY `idx_user_follow_follower` (`follower_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户关注关系';

CREATE TABLE IF NOT EXISTS `user_feed` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `actor_id` BIGINT NOT NULL COMMENT '动态产生者用户ID',
    `actor_name` VARCHAR(100) DEFAULT NULL,
    `actor_avatar` VARCHAR(500) DEFAULT NULL,
    `event_type` VARCHAR(40) NOT NULL COMMENT 'SOLUTION_PUBLISHED/PROBLEM_FIRST_AC',
    `target_id` BIGINT NOT NULL COMMENT '题解ID或题目ID',
    `title` VARCHAR(200) NOT NULL,
    `problem_id` BIGINT DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_feed_event` (`actor_id`, `event_type`, `target_id`),
    KEY `idx_user_feed_actor_created` (`actor_id`, `created_at`),
    KEY `idx_user_feed_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户社区动态';

CREATE TABLE IF NOT EXISTS `oj_solution_report` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `solution_id` BIGINT NOT NULL,
    `user_id` BIGINT NOT NULL COMMENT '举报人用户ID',
    `type` VARCHAR(30) NOT NULL COMMENT 'PLAGIARISM/AD/ILLEGAL/ERROR/OTHER',
    `description` TEXT NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RESOLVED/REJECTED',
    `admin_reply` TEXT,
    `handled_by` VARCHAR(100) DEFAULT NULL,
    `handled_at` DATETIME DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_solution_report_user` (`solution_id`, `user_id`),
    KEY `idx_solution_report_status` (`status`, `created_at`),
    KEY `idx_solution_report_solution` (`solution_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='OJ题解举报';

CREATE TABLE IF NOT EXISTS `oj_solution_incentive` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `solution_id` BIGINT NOT NULL,
    `user_id` BIGINT NOT NULL COMMENT '奖励获得者用户ID',
    `coin_amount` INT NOT NULL DEFAULT 100,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_solution_incentive_solution` (`solution_id`),
    KEY `idx_solution_incentive_user` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='OJ题解精选激励记录';
