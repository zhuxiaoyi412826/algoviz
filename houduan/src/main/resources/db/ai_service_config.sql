CREATE TABLE IF NOT EXISTS ai_service_config (
    id VARCHAR(32) NOT NULL COMMENT '配置 ID',
    name VARCHAR(100) NOT NULL COMMENT '配置名称',
    provider VARCHAR(20) NOT NULL COMMENT '服务提供商：deepseek/qwen/openai',
    api_url VARCHAR(500) NOT NULL COMMENT 'OpenAI 兼容 API 地址',
    api_key_encrypted TEXT NOT NULL COMMENT 'AES-GCM 加密后的 API Key',
    model VARCHAR(100) NOT NULL COMMENT '模型名称',
    max_tokens INT NOT NULL DEFAULT 4096 COMMENT '最大输出 Token 数',
    temperature DECIMAL(3, 2) NOT NULL DEFAULT 0.70 COMMENT '采样温度',
    request_timeout INT NOT NULL DEFAULT 30000 COMMENT '请求超时时间（毫秒）',
    is_active TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否启用：0=否，1=是',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_service_config_name (name),
    KEY idx_ai_service_config_active (is_active)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'AI 服务配置';
