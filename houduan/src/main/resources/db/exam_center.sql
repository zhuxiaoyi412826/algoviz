-- AI 模拟考试：试卷、试卷题目、考试记录
-- 执行前请先选择 algovize 数据库。脚本不包含 DROP/TRUNCATE，可重复执行。

CREATE TABLE IF NOT EXISTS `exam_paper` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `title` VARCHAR(200) NOT NULL,
    `description` VARCHAR(500) DEFAULT NULL,
    `source` VARCHAR(20) NOT NULL DEFAULT 'MANUAL' COMMENT 'AI/MANUAL',
    `visibility` VARCHAR(20) NOT NULL DEFAULT 'PUBLIC' COMMENT 'PUBLIC/PRIVATE',
    `question_count` INT NOT NULL DEFAULT 0,
    `total_score` INT NOT NULL DEFAULT 100,
    `difficulty_ratio` VARCHAR(100) DEFAULT NULL COMMENT '简单:中等:困难',
    `knowledge_points` VARCHAR(500) DEFAULT NULL COMMENT '知识点，逗号分隔',
    `time_limit_minutes` INT NOT NULL DEFAULT 60,
    `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED/ARCHIVED',
    `created_by` BIGINT DEFAULT NULL,
    `created_by_name` VARCHAR(64) DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_exam_paper_status` (`status`, `created_at`),
    KEY `idx_exam_paper_creator` (`created_by`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='考试试卷';

CREATE TABLE IF NOT EXISTS `exam_paper_question` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `paper_id` BIGINT NOT NULL,
    `question_id` BIGINT NOT NULL,
    `sort_order` INT NOT NULL DEFAULT 0,
    `score` INT NOT NULL DEFAULT 10,
    `group_name` VARCHAR(50) DEFAULT NULL COMMENT 'AI 分组/分类名',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_exam_paper_question` (`paper_id`, `question_id`),
    KEY `idx_exam_paper_question_paper` (`paper_id`, `sort_order`),
    KEY `idx_exam_paper_question_question` (`question_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='试卷题目';

CREATE TABLE IF NOT EXISTS `exam_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `paper_id` BIGINT NOT NULL,
    `user_id` BIGINT NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ONGOING' COMMENT 'ONGOING/SUBMITTED',
    `answers_json` MEDIUMTEXT,
    `answered_count` INT NOT NULL DEFAULT 0,
    `total_count` INT NOT NULL DEFAULT 0,
    `duration_seconds` INT NOT NULL DEFAULT 0,
    `started_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `submitted_at` DATETIME DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_exam_record_user` (`user_id`, `started_at`),
    KEY `idx_exam_record_paper` (`paper_id`, `started_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='考试记录';
