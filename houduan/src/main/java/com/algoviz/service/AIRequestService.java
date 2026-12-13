package com.algoviz.service;

import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.dto.ChatRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import javax.net.ssl.SSLException;
import java.io.IOException;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AIRequestService {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @org.springframework.beans.factory.annotation.Autowired
    private AiUsageRecorder aiUsageRecorder;

    public HttpURLConnection createChatCompletion(AIConfigService.EffectiveConfig config,
                                                  List<ChatRequest.Message> messages,
                                                  boolean stream,
                                                  Integer maxTokensOverride,
                                                  boolean jsonResponse) throws IOException {
        return createChatCompletion(config, messages, stream, maxTokensOverride, jsonResponse, null);
    }

    /**
     * @param readTimeoutOverride 读取超时覆盖值（毫秒），为空时使用 AI 配置中的 requestTimeout。
     *                            长文本生成场景（如多日成长计划）需要比常规问答更长的等待时间。
     */
    public HttpURLConnection createChatCompletion(AIConfigService.EffectiveConfig config,
                                                  List<ChatRequest.Message> messages,
                                                  boolean stream,
                                                  Integer maxTokensOverride,
                                                  boolean jsonResponse,
                                                  Integer readTimeoutOverride) throws IOException {
        return createChatCompletion(config, messages, stream, maxTokensOverride, jsonResponse, readTimeoutOverride, false);
    }

    public HttpURLConnection createChatCompletion(AIConfigService.EffectiveConfig config,
                                                  List<ChatRequest.Message> messages,
                                                  boolean stream,
                                                  Integer maxTokensOverride,
                                                  boolean jsonResponse,
                                                  Integer readTimeoutOverride,
                                                  boolean disableThinking) throws IOException {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", config.getModel());
        request.put("messages", messages);
        request.put("stream", stream);
        if (stream) {
            // 流式响应默认不返回 usage，需显式开启，用于后台统计 Token 消耗
            request.put("stream_options", Map.of("include_usage", true));
        }
        String model = config.getModel() == null ? "" : config.getModel().trim();
        if (disableThinking && model.regionMatches(true, 0, "qwen", 0, 4)) {
            request.put("enable_thinking", false);
        }
        request.put("max_tokens", maxTokensOverride != null ? maxTokensOverride : config.getMaxTokens());
        request.put("temperature", config.getTemperature());
        if (jsonResponse) {
            request.put("response_format", Map.of("type", "json_object"));
        }
        byte[] requestBody = objectMapper.writeValueAsBytes(request);

        HttpURLConnection connection = null;
        try {
            URL url = new URL(chatCompletionsUrl(config.getApiUrl()));
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + config.getApiKey());
            connection.setConnectTimeout(config.getRequestTimeout());
            connection.setReadTimeout(readTimeoutOverride != null ? readTimeoutOverride : config.getRequestTimeout());
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(requestBody.length);
            try (OutputStream os = connection.getOutputStream()) {
                os.write(requestBody);
            }
            // 包装连接：响应读取完成后自动解析 usage 并记录到 ai_call_log
            return new AiUsageRecordingConnection(connection, aiUsageRecorder,
                    AiUsageContext.captureFromRequest(), config.getModel());
        } catch (IOException | RuntimeException e) {
            if (connection != null) {
                connection.disconnect();
            }
            throw e;
        }
    }

    public void testConnection(AIConfigService.EffectiveConfig config) {
        HttpURLConnection connection = null;
        try {
            List<ChatRequest.Message> messages = List.of(new ChatRequest.Message("user", "ping"));
            connection = createChatCompletion(config, messages, false, 1, false);
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "AI 服务连接失败，HTTP 状态码：" + status);
            }
            JsonNode response = objectMapper.readTree(connection.getInputStream());
            if (response == null || !response.path("choices").isArray()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "服务响应不符合 OpenAI 兼容协议");
            }
        } catch (BusinessException e) {
            throw e;
        } catch (SocketTimeoutException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "AI 服务连接超时");
        } catch (UnknownHostException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "无法解析 AI 服务地址");
        } catch (ConnectException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "无法连接 AI 服务");
        } catch (SSLException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "AI 服务 TLS 连接失败");
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "AI 服务网络请求失败");
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private String chatCompletionsUrl(String apiUrl) {
        String url = apiUrl.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url.endsWith("/chat/completions") ? url : url + "/chat/completions";
    }
}
