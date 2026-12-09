-- 个人中心：经验值与等级体系、连续打卡奖励、公开主页访问记录
-- 执行前请先选择 algovize 数据库。脚本不包含 DROP/TRUNCATE，可重复执行。

CREATE TABLE IF NOT EXISTS `user_exp` (
    `user_id`     BIGINT   NOT NULL,
    `total_exp`   INT      NOT NULL DEFAULT 0 COMMENT '累计经验',
    `level`       INT      NOT NULL DEFAULT 1 COMMENT '当前等级',
    `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户经验与等级';

CREATE TABLE IF NOT EXISTS `user_exp_log` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT,
    `user_id`     BIGINT       NOT NULL,
    `exp`         INT          NOT NULL COMMENT '本次获得经验',
    `source_type` VARCHAR(30)  NOT NULL COMMENT 'SUBMIT_AC/CHECKIN/CHECKIN_STREAK/SOLUTION',
    `source_id`   VARCHAR(64)  NOT NULL COMMENT '幂等键：题目ID/打卡日期/题解ID',
    `remark`      VARCHAR(200) DEFAULT NULL,
    `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_exp_log_source` (`user_id`, `source_type`, `source_id`),
    KEY `idx_user_exp_log_user_created` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户经验流水';

CREATE TABLE IF NOT EXISTS `user_profile_visit` (
    `id`         BIGINT   NOT NULL AUTO_INCREMENT,
    `user_id`    BIGINT   NOT NULL COMMENT '被访问用户',
    `visitor_id` BIGINT   NOT NULL COMMENT '访问者用户ID',
    `visit_date` DATE     NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_profile_visit` (`user_id`, `visitor_id`, `visit_date`),
    KEY `idx_user_profile_visit_user` (`user_id`, `visit_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='个人主页访问记录';

-- 已通过题目按历史数据一次性补发首次通过经验（幂等，可重复执行）
INSERT IGNORE INTO `user_exp` (`user_id`, `total_exp`, `level`)
SELECT DISTINCT s.`user_id`, 0, 1 FROM `submission` s WHERE s.`user_id` IS NOT NULL;
