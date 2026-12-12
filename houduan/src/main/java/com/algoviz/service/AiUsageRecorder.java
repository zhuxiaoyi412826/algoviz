package com.algoviz.service;

import com.algoviz.entity.AiCallLog;
import com.algoviz.mapper.AiCallLogMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

/**
 * AI 调用用量落库
 *
 * <p>解析 OpenAI 兼容响应中的 usage（prompt_tokens / completion_tokens / total_tokens），
 * 流式响应则从最后一个携带 usage 的分片中解析。</p>
 */
@Service
public class AiUsageRecorder {

    private static final Logger logger = LoggerFactory.getLogger(AiUsageRecorder.class);

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private AiCallLogMapper aiCallLogMapper;

    /**
     * 记录一次 AI 调用
     *
     * @param snapshot   调用人快照（可为空，表示匿名）
     * @param model      模型名称
     * @param statusCode HTTP 响应码（-1 表示未拿到响应）
     * @param body       响应体原始字节（普通响应为 JSON，流式为 SSE 文本）
     * @param durationMs 调用耗时（毫秒）
     */
    public void record(AiUsageContext.Snapshot snapshot, String model, int statusCode, byte[] body, long durationMs) {
        try {
            int[] usage = parseUsage(body);
            boolean success = statusCode >= 200 && statusCode < 300;

            AiCallLog entry = new AiCallLog();
            entry.setUserId(snapshot == null ? null : snapshot.getUserId());
            entry.setUsername(snapshot == null ? null : snapshot.getUsername());
            entry.setScene(snapshot == null ? null : truncate(snapshot.getScene(), 200));
            entry.setModel(truncate(model, 100));
            entry.setPromptTokens(usage == null ? 0 : usage[0]);
            entry.setCompletionTokens(usage == null ? 0 : usage[1]);
            entry.setTotalTokens(usage == null ? 0 : usage[2]);
            entry.setDurationMs((int) Math.min(durationMs, Integer.MAX_VALUE));
            entry.setSuccess(success ? 1 : 0);
            entry.setErrorMessage(success ? null : truncate(errorMessage(statusCode, body), 500));
            entry.setCreatedAt(LocalDateTime.now());
            aiCallLogMapper.insert(entry);
        } catch (Exception e) {
            logger.warn("AI 用量记录失败: {}", e.getMessage());
        }
    }

    private String errorMessage(int statusCode, byte[] body) {
        if (body == null || body.length == 0) {
            return statusCode < 0 ? "未获取到 AI 服务响应" : "HTTP " + statusCode;
        }
        return new String(body, StandardCharsets.UTF_8);
    }

    /** 解析 usage，返回 {promptTokens, completionTokens, totalTokens}，解析不到返回 null */
    private int[] parseUsage(byte[] body) {
        if (body == null || body.length == 0) return null;
        String text = new String(body, StandardCharsets.UTF_8);
        int[] usage = usageOf(text);
        if (usage != null) return usage;
        if (!text.contains("data:")) return null;
        for (String line : text.split("\\r?\\n")) {
            if (!line.startsWith("data:")) continue;
            String data = line.substring(5).trim();
            if (data.isEmpty() || "[DONE]".equals(data)) continue;
            try {
                JsonNode node = objectMapper.readTree(data);
                if (node != null && node.has("usage") && !node.get("usage").isNull()) {
                    usage = extract(node.get("usage"));
                }
            } catch (Exception ignored) {
            }
        }
        return usage;
    }

    private int[] usageOf(String text) {
        try {
            JsonNode root = objectMapper.readTree(text);
            if (root != null && root.has("usage") && !root.get("usage").isNull()) {
                return extract(root.get("usage"));
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private int[] extract(JsonNode usage) {
        int prompt = usage.path("prompt_tokens").asInt(0);
        int completion = usage.path("completion_tokens").asInt(0);
        int total = usage.path("total_tokens").asInt(prompt + completion);
        return new int[]{prompt, completion, total};
    }

    private String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }
}
