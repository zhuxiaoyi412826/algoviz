-- ============================================================
-- AI 模型调用统计表
-- 说明：可重复执行，仅新增表，不修改任何既有表结构
-- ============================================================
CREATE TABLE IF NOT EXISTS ai_call_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NULL COMMENT '调用用户 ID（未登录时为空）',
    username VARCHAR(64) NULL COMMENT '调用用户名快照',
    scene VARCHAR(200) NULL COMMENT '调用场景（接口路径）',
    model VARCHAR(100) NULL COMMENT '模型名称',
    prompt_tokens INT NOT NULL DEFAULT 0 COMMENT '输入 Token 数',
    completion_tokens INT NOT NULL DEFAULT 0 COMMENT '输出 Token 数',
    total_tokens INT NOT NULL DEFAULT 0 COMMENT '总 Token 数',
    duration_ms INT NOT NULL DEFAULT 0 COMMENT '调用耗时（毫秒）',
    success TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否成功：1=成功，0=失败',
    error_message VARCHAR(500) NULL COMMENT '失败原因',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '调用时间',
    PRIMARY KEY (id),
    KEY idx_ai_call_log_user (user_id),
    KEY idx_ai_call_log_created (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'AI 模型调用日志';
