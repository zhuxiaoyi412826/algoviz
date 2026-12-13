package com.algoviz.service;

import com.algoviz.dto.ChatRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

@Slf4j
@Service
public class AIChatService {

    private static final ExecutorService STREAM_EXECUTOR = Executors.newCachedThreadPool();

    @Autowired
    private AIConfigService aiConfigService;

    @Autowired
    private AIRequestService aiRequestService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public HttpURLConnection chat(ChatRequest chatRequest, boolean stream) throws Exception {
        return chat(chatRequest, stream, null);
    }

    public HttpURLConnection chat(ChatRequest chatRequest, boolean stream, Integer readTimeoutMillis) throws Exception {
        AIConfigService.EffectiveConfig config = aiConfigService.getEffectiveConfig();
        return aiRequestService.createChatCompletion(config, chatRequest.getMessages(), stream, null, false, readTimeoutMillis);
    }

    /**
     * 将 OpenAI 兼容的上游增量统一转换为业务 SSE 事件。
     * data: {"d":"增量文本"}；结束时携带解析后的 data，异常时携带 error。
     */
    public SseEmitter stream(ChatRequest chatRequest, int readTimeoutMillis,
                             Function<String, Object> resultMapper) {
        SseEmitter emitter = new SseEmitter(240_000L);
        AtomicReference<HttpURLConnection> activeConnection = new AtomicReference<>();
        emitter.onTimeout(() -> {
            HttpURLConnection connection = activeConnection.get();
            if (connection != null) connection.disconnect();
            try {
                sendEvent(emitter, Map.of("error", "AI 响应超过 240 秒，已终止本次请求，请重试"));
            } catch (Exception ignored) {
            }
            emitter.complete();
        });
        emitter.onError(error -> {
            HttpURLConnection connection = activeConnection.get();
            if (connection != null) connection.disconnect();
        });

        AiUsageContext.Snapshot usageSnapshot = AiUsageContext.captureFromRequest();
        STREAM_EXECUTOR.execute(() -> {
            AiUsageContext.bind(usageSnapshot);
            HttpURLConnection connection = null;
            long startedAt = System.currentTimeMillis();
            int chunks = 0;
            long reasoningChars = 0;
            StringBuilder content = new StringBuilder();
            try {
                sendEvent(emitter, Map.of("status", "connected"));
                AIConfigService.EffectiveConfig config = aiConfigService.getEffectiveConfig();
                connection = aiRequestService.createChatCompletion(config, chatRequest.getMessages(),
                        true, null, false, readTimeoutMillis, true);
                activeConnection.set(connection);
                int responseCode = connection.getResponseCode();
                if (responseCode < 200 || responseCode >= 300) {
                    String error = readUpstreamError(connection.getErrorStream());
                    throw new IllegalStateException("AI 服务调用失败（HTTP " + responseCode + "）"
                            + (error.isBlank() ? "" : "：" + error));
                }

                boolean lengthLimited = false;
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (!line.startsWith("data:")) continue;
                        String data = line.substring(5).trim();
                        if (data.isEmpty() || "[DONE]".equals(data)) continue;
                        JsonNode node;
                        try {
                            node = objectMapper.readTree(data);
                        } catch (Exception ignored) {
                            continue;
                        }
                        chunks++;
                        JsonNode deltaNode = node.path("choices").path(0).path("delta");
                        String finishReason = node.path("choices").path(0).path("finish_reason").asText("");
                        if ("length".equals(finishReason)) lengthLimited = true;
                        reasoningChars += deltaNode.path("reasoning_content").asText("").length();
                        String delta = deltaNode.path("content").asText("");
                        if (!delta.isEmpty()) {
                            content.append(delta);
                            sendEvent(emitter, Map.of("d", delta));
                        }
                    }
                }
                if (content.toString().isBlank()) {
                    String message = reasoningChars > 0
                            ? "模型仅返回了推理内容，未返回可用正文，请重试" : "AI 未返回内容，请稍后重试";
                    throw new IllegalStateException(message);
                }
                if (lengthLimited) {
                    throw new IllegalStateException("AI 输出达到最大 Token 限制，请调大 AI 配置中的最大 Token 后重试");
                }

                Map<String, Object> done = new LinkedHashMap<>();
                done.put("done", true);
                done.put("data", resultMapper.apply(content.toString()));
                sendEvent(emitter, done);
                emitter.complete();
                log.info("AI tool stream finished: elapsedMs={}, chunks={}, contentChars={}, reasoningChars={}",
                        System.currentTimeMillis() - startedAt, chunks, content.length(), reasoningChars);
            } catch (Exception e) {
                log.warn("AI tool stream failed: elapsedMs={}, chunks={}, contentChars={}, reasoningChars={}, error={}",
                        System.currentTimeMillis() - startedAt, chunks, content.length(), reasoningChars, e.getMessage());
                try {
                    String message;
                    if (e instanceof SocketTimeoutException) {
                        message = "AI 服务响应超时，超过 " + (readTimeoutMillis / 1000) + " 秒未收到新数据，请重试";
                    } else {
                        message = e.getMessage() == null || e.getMessage().isBlank()
                                ? "AI 流式响应异常，请稍后重试" : e.getMessage();
                    }
                    sendEvent(emitter, Map.of("error", message));
                    emitter.complete();
                } catch (Exception ignored) {
                    emitter.complete();
                }
            } finally {
                if (connection != null) connection.disconnect();
                activeConnection.set(null);
                AiUsageContext.clear();
            }
        });
        return emitter;
    }

    public String getFollowUp(Map<String, Object> body) {
        Object value = body.get("followUp");
        if (value == null) return "";
        String followUp = String.valueOf(value).trim();
        return followUp.length() > 2000 ? followUp.substring(0, 2000) : followUp;
    }

    public void appendConversationHistory(List<ChatRequest.Message> messages, Map<String, Object> body) {
        if (!(body.get("history") instanceof List<?> history)) return;
        List<ChatRequest.Message> selected = new ArrayList<>();
        int totalChars = 0;
        for (int i = history.size() - 1; i >= 0 && selected.size() < 10; i--) {
            if (!(history.get(i) instanceof Map<?, ?> item)) continue;
            String role = String.valueOf(item.get("role"));
            if (!"user".equals(role) && !"assistant".equals(role)) continue;
            Object value = item.get("content");
            if (value == null) continue;
            String content = String.valueOf(value).trim();
            if (content.isEmpty()) continue;
            if (content.length() > 8000) content = content.substring(0, 8000);
            if (totalChars + content.length() > 24000) continue;
            selected.add(0, new ChatRequest.Message(role, content));
            totalChars += content.length();
        }
        messages.addAll(selected);
    }

    private void sendEvent(SseEmitter emitter, Map<String, Object> data) throws Exception {
        emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(data)));
    }

    private String readUpstreamError(InputStream stream) {
        if (stream == null) return "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder body = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null && body.length() < 1000) {
                body.append(line);
            }
            try {
                String message = objectMapper.readTree(body.toString()).path("error").path("message").asText("");
                if (!message.isBlank()) return message.length() > 300 ? message.substring(0, 300) : message;
            } catch (Exception ignored) {
            }
            String error = body.toString().trim();
            return error.length() > 300 ? error.substring(0, 300) : error;
        } catch (Exception e) {
            return "";
        }
    }
}
