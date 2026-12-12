-- 独立算法考试模块：仅创建新表，可重复执行，不修改现有面试考试及 OJ 表结构。

CREATE TABLE IF NOT EXISTS `algorithm_exam_paper` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `title` VARCHAR(200) NOT NULL,
    `description` VARCHAR(500) DEFAULT NULL,
    `source` VARCHAR(20) NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/RANDOM/AI',
    `visibility` VARCHAR(20) NOT NULL DEFAULT 'PUBLIC' COMMENT 'PUBLIC/PRIVATE',
    `question_count` INT NOT NULL DEFAULT 0,
    `total_score` INT NOT NULL DEFAULT 100,
    `difficulty_ratio` VARCHAR(100) DEFAULT NULL COMMENT '简单/中等/困难题数',
    `knowledge_points` VARCHAR(500) DEFAULT NULL COMMENT '知识点，逗号分隔',
    `time_limit_minutes` INT NOT NULL DEFAULT 60,
    `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED/ARCHIVED',
    `created_by` BIGINT DEFAULT NULL,
    `created_by_name` VARCHAR(64) DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_algorithm_exam_paper_status` (`status`, `visibility`, `created_at`),
    KEY `idx_algorithm_exam_paper_creator` (`created_by`, `created_at`),
    KEY `idx_algorithm_exam_paper_source` (`source`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='独立算法考试试卷';

CREATE TABLE IF NOT EXISTS `algorithm_exam_question` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `paper_id` BIGINT NOT NULL,
    `problem_id` BIGINT NOT NULL,
    `sort_order` INT NOT NULL DEFAULT 0,
    `score` INT NOT NULL,
    `group_name` VARCHAR(50) DEFAULT NULL COMMENT 'AI 分组/分类名',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_algorithm_exam_paper_problem` (`paper_id`, `problem_id`),
    KEY `idx_algorithm_exam_question_paper` (`paper_id`, `sort_order`),
    KEY `idx_algorithm_exam_question_problem` (`problem_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='独立算法考试试卷题目';

CREATE TABLE IF NOT EXISTS `algorithm_exam_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `paper_id` BIGINT NOT NULL,
    `user_id` BIGINT NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ONGOING' COMMENT 'ONGOING/SUBMITTED',
    `score` INT NOT NULL DEFAULT 0,
    `accepted_count` INT NOT NULL DEFAULT 0,
    `total_count` INT NOT NULL DEFAULT 0,
    `duration_seconds` INT NOT NULL DEFAULT 0,
    `started_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `deadline_at` DATETIME NOT NULL,
    `submitted_at` DATETIME DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_algorithm_exam_record_user` (`user_id`, `started_at`),
    KEY `idx_algorithm_exam_record_paper` (`paper_id`, `started_at`),
    KEY `idx_algorithm_exam_record_ongoing` (`paper_id`, `user_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='独立算法考试记录';

CREATE TABLE IF NOT EXISTS `algorithm_exam_submission` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `record_id` BIGINT NOT NULL,
    `problem_id` BIGINT NOT NULL,
    `submission_id` VARCHAR(50) NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_algorithm_exam_submission_id` (`submission_id`),
    KEY `idx_algorithm_exam_submission_record` (`record_id`, `created_at`),
    KEY `idx_algorithm_exam_submission_record_problem` (`record_id`, `problem_id`),
    KEY `idx_algorithm_exam_submission_problem` (`problem_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='算法考试记录与OJ提交关联';
