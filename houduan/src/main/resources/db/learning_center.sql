-- 学习中心：系统化学习计划、LeetBook 式专栏、视频课程
-- 执行前请先选择 algovize 数据库。脚本不包含 DROP/TRUNCATE，可重复执行。

-- ==================== 1. 系统化学习计划（题单序列，带进度追踪） ====================
CREATE TABLE IF NOT EXISTS `learning_path` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `title` VARCHAR(200) NOT NULL,
    `subtitle` VARCHAR(200) DEFAULT NULL,
    `description` TEXT,
    `level` VARCHAR(20) NOT NULL DEFAULT 'BEGINNER' COMMENT 'BEGINNER/INTERMEDIATE/ADVANCED',
    `cover` VARCHAR(500) DEFAULT NULL,
    `tags` VARCHAR(500) DEFAULT NULL,
    `estimated_days` INT NOT NULL DEFAULT 30,
    `problem_count` INT NOT NULL DEFAULT 0,
    `subscriber_count` INT NOT NULL DEFAULT 0,
    `sort_order` INT NOT NULL DEFAULT 0,
    `status` VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED' COMMENT 'DRAFT/PUBLISHED',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_learning_path_status` (`status`, `sort_order`),
    KEY `idx_learning_path_level` (`level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统化学习计划';

CREATE TABLE IF NOT EXISTS `learning_path_problem` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `path_id` BIGINT NOT NULL,
    `problem_id` BIGINT NOT NULL,
    `stage` VARCHAR(50) DEFAULT NULL COMMENT '阶段名，如 第一阶段：数组与字符串',
    `sort_order` INT NOT NULL DEFAULT 0,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_learning_path_problem` (`path_id`, `problem_id`),
    KEY `idx_learning_path_problem_sort` (`path_id`, `sort_order`),
    KEY `idx_learning_path_problem_problem` (`problem_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学习计划题目';

CREATE TABLE IF NOT EXISTS `learning_path_progress` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `path_id` BIGINT NOT NULL,
    `user_id` BIGINT NOT NULL,
    `problem_id` BIGINT NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/AC',
    `accepted_at` DATETIME DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_learning_path_progress` (`user_id`, `path_id`, `problem_id`),
    KEY `idx_learning_path_progress_user` (`user_id`, `path_id`),
    KEY `idx_learning_path_progress_problem` (`user_id`, `problem_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学习计划用户进度';

-- ==================== 2. LeetBook 式专栏（免费/付费图文教程，可订阅） ====================
CREATE TABLE IF NOT EXISTS `learning_course` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `title` VARCHAR(200) NOT NULL,
    `subtitle` VARCHAR(200) DEFAULT NULL,
    `summary` VARCHAR(1000) DEFAULT NULL,
    `cover` VARCHAR(500) DEFAULT NULL,
    `category` VARCHAR(50) DEFAULT NULL,
    `level` VARCHAR(20) NOT NULL DEFAULT 'BEGINNER' COMMENT 'BEGINNER/INTERMEDIATE/ADVANCED',
    `author` VARCHAR(64) DEFAULT NULL,
    `is_free` TINYINT(1) NOT NULL DEFAULT 1,
    `price_coin` INT NOT NULL DEFAULT 0,
    `chapter_count` INT NOT NULL DEFAULT 0,
    `subscriber_count` INT NOT NULL DEFAULT 0,
    `view_count` INT NOT NULL DEFAULT 0,
    `sort_order` INT NOT NULL DEFAULT 0,
    `status` VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED' COMMENT 'DRAFT/PUBLISHED',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_learning_course_status` (`status`, `sort_order`),
    KEY `idx_learning_course_category` (`category`),
    KEY `idx_learning_course_level` (`level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='LeetBook 式专栏课程';

CREATE TABLE IF NOT EXISTS `learning_course_chapter` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `course_id` BIGINT NOT NULL,
    `chapter_no` INT NOT NULL DEFAULT 1,
    `title` VARCHAR(200) NOT NULL,
    `content` MEDIUMTEXT,
    `is_free` TINYINT(1) NOT NULL DEFAULT 0,
    `sort_order` INT NOT NULL DEFAULT 0,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_learning_chapter_course` (`course_id`, `sort_order`),
    KEY `idx_learning_chapter_no` (`course_id`, `chapter_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='专栏课程章节';

CREATE TABLE IF NOT EXISTS `learning_course_subscription` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `course_id` BIGINT NOT NULL,
    `user_id` BIGINT NOT NULL,
    `last_chapter_id` BIGINT DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_learning_course_subscription` (`course_id`, `user_id`),
    KEY `idx_learning_course_subscription_user` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='专栏课程订阅';

-- ==================== 3. 视频课程体系 ====================
CREATE TABLE IF NOT EXISTS `learning_video` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `title` VARCHAR(200) NOT NULL,
    `description` VARCHAR(1000) DEFAULT NULL,
    `cover` VARCHAR(500) DEFAULT NULL,
    `video_url` VARCHAR(500) NOT NULL,
    `duration_minutes` INT NOT NULL DEFAULT 0,
    `category` VARCHAR(50) DEFAULT NULL,
    `level` VARCHAR(20) NOT NULL DEFAULT 'BEGINNER' COMMENT 'BEGINNER/INTERMEDIATE/ADVANCED',
    `view_count` INT NOT NULL DEFAULT 0,
    `sort_order` INT NOT NULL DEFAULT 0,
    `status` VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED' COMMENT 'DRAFT/PUBLISHED',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_learning_video_status` (`status`, `sort_order`),
    KEY `idx_learning_video_category` (`category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='视频课程';

-- ==================== 4. 示例数据（已存在同名数据不会重复写入） ====================
INSERT INTO `learning_path` (`title`, `subtitle`, `description`, `level`, `tags`, `estimated_days`, `sort_order`)
SELECT '算法入门：数组与字符串', '从零开始建立刷题手感', '面向零基础的学习计划，按「数组 → 字符串 → 哈希表」的顺序推进，每道题都配有可视化演示入口。', 'BEGINNER', '数组,字符串,哈希表', 14, 1
WHERE NOT EXISTS (SELECT 1 FROM `learning_path` WHERE `title` = '算法入门：数组与字符串');

INSERT INTO `learning_path` (`title`, `subtitle`, `description`, `level`, `tags`, `estimated_days`, `sort_order`)
SELECT '进阶专题：链表与树', '掌握指针与递归思维', '在完成入门计划后进入进阶专题，覆盖链表、二叉树与递归回溯，配套模拟面试检验掌握程度。', 'INTERMEDIATE', '链表,二叉树,递归', 21, 2
WHERE NOT EXISTS (SELECT 1 FROM `learning_path` WHERE `title` = '进阶专题：链表与树');

-- 入门计划题目：从现有题库按难度自动挂载（各取 8 题）
INSERT IGNORE INTO `learning_path_problem` (`path_id`, `problem_id`, `stage`, `sort_order`)
SELECT p.`id`, o.`id`, '第一阶段：基础巩固', ROW_NUMBER() OVER (ORDER BY o.`id`)
FROM `learning_path` p
JOIN `oj_problem` o ON o.`status` = 'ACTIVE' AND LOWER(o.`difficulty`) = 'easy'
WHERE p.`title` = '算法入门：数组与字符串'
ORDER BY o.`id`
LIMIT 8;

INSERT IGNORE INTO `learning_path_problem` (`path_id`, `problem_id`, `stage`, `sort_order`)
SELECT p.`id`, o.`id`, '第二阶段：进阶挑战', 100 + ROW_NUMBER() OVER (ORDER BY o.`id`)
FROM `learning_path` p
JOIN `oj_problem` o ON o.`status` = 'ACTIVE' AND LOWER(o.`difficulty`) IN ('medium', 'hard')
WHERE p.`title` = '算法入门：数组与字符串'
ORDER BY o.`id`
LIMIT 6;

INSERT IGNORE INTO `learning_path_problem` (`path_id`, `problem_id`, `stage`, `sort_order`)
SELECT p.`id`, o.`id`, '专题训练：链表与树', ROW_NUMBER() OVER (ORDER BY o.`id`)
FROM `learning_path` p
JOIN `oj_problem` o ON o.`status` = 'ACTIVE'
WHERE p.`title` = '进阶专题：链表与树'
ORDER BY o.`id`
LIMIT 10;

-- 计划题目数回写
UPDATE `learning_path` p
SET p.`problem_count` = (SELECT COUNT(*) FROM `learning_path_problem` pp WHERE pp.`path_id` = p.`id`)
WHERE p.`problem_count` = 0;

INSERT INTO `learning_course` (`title`, `subtitle`, `summary`, `category`, `level`, `author`, `is_free`, `price_coin`, `sort_order`)
SELECT '算法面试通关手册', '高频考点图文精讲', '覆盖数组、链表、动态规划等高频面试考点，配套题单与模拟面试，适合准备校招与社招的同学。', '面试', 'INTERMEDIATE', 'AlgoVize 教研组', 1, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM `learning_course` WHERE `title` = '算法面试通关手册');

INSERT INTO `learning_course` (`title`, `subtitle`, `summary`, `category`, `level`, `author`, `is_free`, `price_coin`, `sort_order`)
SELECT '动态规划入门 30 讲', '从状态定义到空间优化', '以题带讲，把动态规划拆成状态定义、状态转移、边界处理和空间优化四步，配套 30 道练习。', '算法专题', 'ADVANCED', 'AlgoVize 教研组', 0, 100, 2
WHERE NOT EXISTS (SELECT 1 FROM `learning_course` WHERE `title` = '动态规划入门 30 讲');

INSERT INTO `learning_course_chapter` (`course_id`, `chapter_no`, `title`, `content`, `is_free`, `sort_order`)
SELECT c.`id`, 1, '第一章：算法面试考什么',
'## 面试考察的四个维度\n\n1. **基础数据结构**：数组、链表、栈、队列、哈希表、堆、树、图。\n2. **常用算法**：双指针、二分查找、排序、回溯、动态规划、贪心。\n3. **复杂度分析**：能说清时间与空间复杂度，并能估算数据规模。\n4. **工程表达**：先讲思路再写代码，代码要有边界处理。\n\n> 建议每天固定 1 小时：30 分钟做题，30 分钟复盘题解。\n\n### 刷题顺序建议\n\n- 先按专题刷（数组 → 链表 → 二叉树 → 动态规划）\n- 再按公司真题刷，熟悉不同公司的偏好\n- 最后用模拟面试检验表达与临场能力',
1, 1
FROM `learning_course` c
WHERE c.`title` = '算法面试通关手册'
  AND NOT EXISTS (SELECT 1 FROM `learning_course_chapter` ch WHERE ch.`course_id` = c.`id` AND ch.`chapter_no` = 1);

INSERT INTO `learning_course_chapter` (`course_id`, `chapter_no`, `title`, `content`, `is_free`, `sort_order`)
SELECT c.`id`, 2, '第二章：数组与双指针',
'## 双指针的三种常见形态\n\n### 1. 对撞指针\n\n左指针从头、右指针从尾向中间移动，典型题目：两数之和 II、盛最多水的容器。\n\n```java\nint left = 0, right = nums.length - 1;\nwhile (left < right) {\n    int sum = nums[left] + nums[right];\n    if (sum == target) return new int[]{left + 1, right + 1};\n    if (sum < target) left++;\n    else right--;\n}\n```\n\n### 2. 快慢指针\n\n用于原地删除元素、判断环、寻找中点。\n\n### 3. 滑动窗口\n\n维护一个满足条件的区间，典型题目：长度最小的子数组、无重复字符的最长子串。\n\n> 提示：双指针题目一定要先想清楚「指针移动的依据」，再动手写代码。',
1, 2
FROM `learning_course` c
WHERE c.`title` = '算法面试通关手册'
  AND NOT EXISTS (SELECT 1 FROM `learning_course_chapter` ch WHERE ch.`course_id` = c.`id` AND ch.`chapter_no` = 2);

INSERT INTO `learning_course_chapter` (`course_id`, `chapter_no`, `title`, `content`, `is_free`, `sort_order`)
SELECT c.`id`, 1, '第一章：动态规划的基本思路',
'## 什么是动态规划\n\n动态规划（DP）适合处理「重叠子问题 + 最优子结构」的问题。解题分四步：\n\n1. 定义状态：`dp[i]` 表示什么\n2. 写出状态转移方程\n3. 确定初始化与边界\n4. 考虑空间优化\n\n### 示例：爬楼梯\n\n```java\nint climbStairs(int n) {\n    if (n <= 2) return n;\n    int a = 1, b = 2;\n    for (int i = 3; i <= n; i++) {\n        int c = a + b;\n        a = b;\n        b = c;\n    }\n    return b;\n}\n```\n\n时间复杂度 O(n)，空间复杂度 O(1)。',
1, 1
FROM `learning_course` c
WHERE c.`title` = '动态规划入门 30 讲'
  AND NOT EXISTS (SELECT 1 FROM `learning_course_chapter` ch WHERE ch.`course_id` = c.`id` AND ch.`chapter_no` = 1);

INSERT INTO `learning_video` (`title`, `description`, `video_url`, `duration_minutes`, `category`, `level`, `sort_order`)
SELECT 'AlgoVize 平台介绍', '了解平台的数据结构可视化、在线 OJ 与模拟考试能力。', '../avi/1.mp4', 3, '入门导览', 'BEGINNER', 1
WHERE NOT EXISTS (SELECT 1 FROM `learning_video` WHERE `title` = 'AlgoVize 平台介绍');

-- 章节数与订阅数回写
UPDATE `learning_course` c
SET c.`chapter_count` = (SELECT COUNT(*) FROM `learning_course_chapter` ch WHERE ch.`course_id` = c.`id`)
WHERE c.`chapter_count` = 0;
