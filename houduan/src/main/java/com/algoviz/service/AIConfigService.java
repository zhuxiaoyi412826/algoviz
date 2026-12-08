package com.algoviz.service;

import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.dto.AIConfigRequest;
import com.algoviz.dto.AIConfigResponse;
import com.algoviz.entity.AIServiceConfig;
import com.algoviz.mapper.AIServiceConfigMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class AIConfigService {

    private static final Logger logger = LoggerFactory.getLogger(AIConfigService.class);
    private static final String DEFAULT_API_URL = "https://api.deepseek.com";
    private static final String DEFAULT_MODEL = "deepseek-v4-pro";
    private static final Set<String> PROVIDERS = Set.of("deepseek", "qwen", "openai");
    private static final String MASKED_API_KEY = "********";

    @Autowired
    private AIServiceConfigMapper aiServiceConfigMapper;

    @Autowired
    private AIConfigCryptoService cryptoService;

    @Autowired
    private AIRequestService aiRequestService;

    @Value("${deepseek.api-key:}")
    private String fallbackApiKey;

    public List<AIConfigResponse> list() {
        return aiServiceConfigMapper.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public AIConfigResponse create(AIConfigRequest request) {
        validate(request, true);
        ensureUniqueName(request.getName(), null);

        LocalDateTime now = LocalDateTime.now();
        AIServiceConfig config = new AIServiceConfig();
        config.setId(UUID.randomUUID().toString().replace("-", ""));
        copyRequest(request, config);
        config.setApiKeyEncrypted(cryptoService.encrypt(request.getApiKey()));
        config.setActive(aiServiceConfigMapper.count() == 0);
        config.setCreatedAt(now);
        config.setUpdatedAt(now);
        try {
            aiServiceConfigMapper.insert(config);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.CONFLICT, "配置名称已存在");
        }
        return toResponse(config);
    }

    @Transactional(rollbackFor = Exception.class)
    public AIConfigResponse update(String id, AIConfigRequest request) {
        AIServiceConfig config = requireConfig(id);
        validate(request, false);
        ensureUniqueName(request.getName(), id);

        copyRequest(request, config);
        if (hasText(request.getApiKey())) {
            config.setApiKeyEncrypted(cryptoService.encrypt(request.getApiKey()));
        }
        config.setUpdatedAt(LocalDateTime.now());
        try {
            aiServiceConfigMapper.update(config);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.CONFLICT, "配置名称已存在");
        }
        return toResponse(config);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(String id) {
        AIServiceConfig config = requireConfig(id);
        if (Boolean.TRUE.equals(config.getActive())) {
            throw new BusinessException(ErrorCode.CONFLICT, "当前启用的配置不能删除");
        }
        aiServiceConfigMapper.deleteById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public AIConfigResponse activate(String id) {
        AIServiceConfig config = requireConfig(id);
        LocalDateTime now = LocalDateTime.now();
        aiServiceConfigMapper.deactivateAll(now);
        if (aiServiceConfigMapper.activate(id, now) != 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "AI 配置不存在");
        }
        config.setActive(true);
        config.setUpdatedAt(now);
        return toResponse(config);
    }

    public void testConnection(AIConfigRequest request) {
        validate(request, false);
        String apiKey = request.getApiKey();
        if (!hasText(apiKey)) {
            if (!hasText(request.getId())) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "测试新配置时 apiKey 不能为空");
            }
            AIServiceConfig saved = requireConfig(request.getId());
            apiKey = cryptoService.decrypt(saved.getApiKeyEncrypted());
        }
        aiRequestService.testConnection(fromRequest(request, apiKey));
    }

    /** 每次调用均读取当前启用项，使保存和切换在下一个请求生效。 */
    public EffectiveConfig getEffectiveConfig() {
        AIServiceConfig active;
        try {
            active = aiServiceConfigMapper.findActive();
        } catch (DataAccessException e) {
            logger.warn("AI 配置读取失败，使用 DEEPSEEK_API_KEY 回退配置：{}", e.getClass().getSimpleName());
            return fallbackConfig();
        }
        if (active == null) {
            return fallbackConfig();
        }
        EffectiveConfig config = new EffectiveConfig();
        config.setProvider(active.getProvider());
        config.setApiUrl(active.getApiUrl());
        config.setModel(active.getModel());
        config.setMaxTokens(active.getMaxTokens());
        config.setTemperature(active.getTemperature());
        config.setRequestTimeout(active.getRequestTimeout());
        config.setApiKey(cryptoService.decrypt(active.getApiKeyEncrypted()));
        return config;
    }

    private EffectiveConfig fallbackConfig() {
        EffectiveConfig config = new EffectiveConfig();
        config.setProvider("deepseek");
        config.setApiUrl(DEFAULT_API_URL);
        config.setModel(DEFAULT_MODEL);
        config.setMaxTokens(4096);
        config.setTemperature(0.7);
        config.setRequestTimeout(120000);
        config.setApiKey(fallbackApiKey);
        return config;
    }

    private EffectiveConfig fromRequest(AIConfigRequest request, String apiKey) {
        EffectiveConfig config = new EffectiveConfig();
        config.setProvider(request.getProvider());
        config.setApiUrl(request.getApiUrl());
        config.setModel(request.getModel());
        config.setMaxTokens(request.getMaxTokens());
        config.setTemperature(request.getTemperature());
        config.setRequestTimeout(request.getRequestTimeout());
        config.setApiKey(apiKey);
        return config;
    }

    private AIServiceConfig requireConfig(String id) {
        AIServiceConfig config = aiServiceConfigMapper.findById(id);
        if (config == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "AI 配置不存在");
        }
        return config;
    }

    private void ensureUniqueName(String name, String excludedId) {
        AIServiceConfig existing = aiServiceConfigMapper.findByName(name);
        if (existing != null && (excludedId == null || !existing.getId().equals(excludedId))) {
            throw new BusinessException(ErrorCode.CONFLICT, "配置名称已存在");
        }
    }

    private void copyRequest(AIConfigRequest request, AIServiceConfig config) {
        config.setName(request.getName());
        config.setProvider(request.getProvider());
        config.setApiUrl(request.getApiUrl());
        config.setModel(request.getModel());
        config.setMaxTokens(request.getMaxTokens());
        config.setTemperature(request.getTemperature());
        config.setRequestTimeout(request.getRequestTimeout());
    }

    private void validate(AIConfigRequest request, boolean apiKeyRequired) {
        if (request == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        request.setId(trim(request.getId()));
        request.setName(trim(request.getName()));
        request.setProvider(trim(request.getProvider()));
        request.setApiUrl(trim(request.getApiUrl()));
        request.setModel(trim(request.getModel()));
        request.setApiKey(trim(request.getApiKey()));

        if (!hasText(request.getName())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "配置名称不能为空");
        }
        if (request.getName().length() > 100) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "配置名称不能超过 100 个字符");
        }
        if (!PROVIDERS.contains(request.getProvider())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "provider 仅支持 deepseek、qwen、openai");
        }
        validateApiUrl(request.getApiUrl());
        if (!hasText(request.getModel())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "model 不能为空");
        }
        if (apiKeyRequired && !hasText(request.getApiKey())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "创建配置时 apiKey 不能为空");
        }
        if (request.getMaxTokens() == null || request.getMaxTokens() < 100 || request.getMaxTokens() > 32768) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "maxTokens 必须在 100 到 32768 之间");
        }
        if (request.getTemperature() == null || !Double.isFinite(request.getTemperature())
                || request.getTemperature() < 0 || request.getTemperature() > 2) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "temperature 必须在 0 到 2 之间");
        }
        if (request.getRequestTimeout() == null || request.getRequestTimeout() < 5000
                || request.getRequestTimeout() > 120000) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "requestTimeout 必须在 5000 到 120000 之间");
        }
    }

    private void validateApiUrl(String apiUrl) {
        if (!hasText(apiUrl)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "apiUrl 不能为空");
        }
        try {
            URI uri = new URI(apiUrl);
            String scheme = uri.getScheme();
            if (scheme == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    || !hasText(uri.getRawAuthority())) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "apiUrl 必须是有效的 http/https 地址");
            }
        } catch (URISyntaxException e) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "apiUrl 必须是有效的 http/https 地址");
        }
    }

    private AIConfigResponse toResponse(AIServiceConfig config) {
        AIConfigResponse response = new AIConfigResponse();
        response.setId(config.getId());
        response.setName(config.getName());
        response.setProvider(config.getProvider());
        response.setApiUrl(config.getApiUrl());
        response.setModel(config.getModel());
        response.setMaxTokens(config.getMaxTokens());
        response.setTemperature(config.getTemperature());
        response.setRequestTimeout(config.getRequestTimeout());
        boolean hasApiKey = hasText(config.getApiKeyEncrypted());
        response.setHasApiKey(hasApiKey);
        response.setMaskedApiKey(hasApiKey ? MASKED_API_KEY : null);
        response.setActive(Boolean.TRUE.equals(config.getActive()));
        response.setCreatedAt(config.getCreatedAt());
        response.setUpdatedAt(config.getUpdatedAt());
        return response;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    public static class EffectiveConfig {
        private String provider;
        private String apiUrl;
        private String model;
        private Integer maxTokens;
        private Double temperature;
        private Integer requestTimeout;
        private String apiKey;

        public String getProvider() { return provider; }
        public void setProvider(String provider) { this.provider = provider; }
        public String getApiUrl() { return apiUrl; }
        public void setApiUrl(String apiUrl) { this.apiUrl = apiUrl; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
        public Integer getMaxTokens() { return maxTokens; }
        public void setMaxTokens(Integer maxTokens) { this.maxTokens = maxTokens; }
        public Double getTemperature() { return temperature; }
        public void setTemperature(Double temperature) { this.temperature = temperature; }
        public Integer getRequestTimeout() { return requestTimeout; }
        public void setRequestTimeout(Integer requestTimeout) { this.requestTimeout = requestTimeout; }
        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    }
}
