package com.algoviz.service;

import com.algoviz.dto.ChatRequest;
import com.algoviz.entity.OJProblem;
import com.algoviz.mapper.OJProblemMapper;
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
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 编辑器内 AI 能力：自然语言转代码 / 代码补全 / 多语言互译 / 代码风格改写
 */
@Slf4j
@Service
public class AICodeService {

    private static final int AI_READ_TIMEOUT_MILLIS = 120_000;
    private static final int MAX_CODE_LENGTH = 8000;
    private static final int MAX_DESCRIPTION_LENGTH = 2000;
    private static final Set<String> SUPPORTED_LANGUAGES = Set.of("java", "c", "python", "go");

    @Autowired
    private AIChatService aiChatService;

    @Autowired
    private OJProblemMapper problemMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // ==================== 生成代码 / 补全代码 ====================

    public Map<String, Object> generate(Map<String, Object> body) {
        String language = normalizeLanguage(Objects.toString(body.get("language"), "java"));
        String content = callAi(buildGenerateRequest(body, false).getMessages());
        Map<String, Object> result = new LinkedHashMap<>();
        JsonNode node = parseJson(content);
        String code = node == null ? "" : node.path("code").asText("");
        if (code.isBlank()) code = extractFence(content);
        result.put("code", code.trim());
        result.put("explanation", node == null ? content.trim() : node.path("explanation").asText(""));
        result.put("complexity", node == null ? "" : node.path("complexity").asText(""));
        result.put("language", language);
        if (code.isBlank()) {
            throw new IllegalStateException("AI 未返回可用的代码，请稍后重试");
        }
        return result;
    }

    public SseEmitter generateStream(Map<String, Object> body) {
        String language = normalizeLanguage(Objects.toString(body.get("language"), "java"));
        String followUp = aiChatService.getFollowUp(body);
        boolean updateCode = Boolean.parseBoolean(String.valueOf(body.getOrDefault("updateCode", "false")));
        ChatRequest request = buildGenerateRequest(body, true);
        return aiChatService.stream(request, AI_READ_TIMEOUT_MILLIS, content -> {
            if (!followUp.isEmpty() && !updateCode) {
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("content", content.trim());
                return result;
            }
            return parseStreamGeneratedCode(content, language);
        });
    }

    private ChatRequest buildGenerateRequest(Map<String, Object> body, boolean streaming) {
        Long problemId = toLong(body.get("problemId"));
        String language = normalizeLanguage(Objects.toString(body.get("language"), "java"));
        String description = Objects.toString(body.get("description"), "").trim();
        String currentCode = Objects.toString(body.get("currentCode"), "");
        String mode = Objects.toString(body.get("mode"), "new");
        String followUp = aiChatService.getFollowUp(body);
        boolean updateCode = Boolean.parseBoolean(String.valueOf(body.getOrDefault("updateCode", "false")));
        OJProblem problem = problemId == null ? null : problemMapper.getProblemById(problemId);

        if (problem == null && description.isEmpty()) {
            throw new IllegalArgumentException("请先打开一道题目，或描述你想要的代码功能");
        }
        boolean complete = "complete".equalsIgnoreCase(mode) && !currentCode.isBlank();

        StringBuilder prompt = new StringBuilder();
        if (problem != null) {
            prompt.append("题目：").append(problem.getTitle());
            if (problem.getDifficulty() != null) prompt.append("（难度 ").append(problem.getDifficulty()).append("）");
            prompt.append('\n');
            String problemDescription = Objects.toString(problem.getDescription(), "");
            if (!problemDescription.isBlank()) {
                prompt.append("题目描述：").append(truncate(problemDescription, 3000)).append('\n');
            }
        }
        if (!description.isEmpty()) {
            prompt.append("最初需求：").append(truncate(description, MAX_DESCRIPTION_LENGTH)).append('\n');
        }
        prompt.append("目标语言：").append(languageLabel(language)).append('\n');
        if (!followUp.isEmpty()) {
            prompt.append("此前生成或用户当前正在讨论的代码：\n```")
                    .append(language).append('\n').append(truncate(currentCode, MAX_CODE_LENGTH)).append("\n```\n");
        } else if (complete) {
            prompt.append("请在下面的已有代码基础上补全为完整可提交的解法（保留原有正确部分）：\n```")
                    .append(language).append('\n').append(truncate(currentCode, MAX_CODE_LENGTH)).append("\n```\n");
        } else {
            prompt.append("请给出可直接提交运行的完整解法代码。\n");
        }
        if (streaming) {
            if (followUp.isEmpty()) {
                prompt.append("严格按以下 Markdown 格式输出，不要输出 JSON，不要增加其他章节：\n"
                        + "### 思路说明\n简体中文说明，200字内\n### 复杂度\n时间复杂度 / 空间复杂度\n"
                        + "### 完整代码\n```").append(language).append("\n完整可提交代码\n```\n"
                        + "代码只能放在最后一个代码围栏中，必须补写结尾的代码围栏。");
                return new ChatRequest(List.of(
                        new ChatRequest.Message("system", "你是算法竞赛教练，精通 Java、C、Python、Go，严格按指定 Markdown 格式输出。"),
                        new ChatRequest.Message("user", prompt.toString())));
            }
            List<ChatRequest.Message> messages = new ArrayList<>();
            String systemPrompt = updateCode
                    ? "你是算法竞赛教练。用户明确要求修改、补全或重写此前代码。结合对话历史，严格按 Markdown 输出："
                        + "### 思路说明、### 复杂度、### 完整代码。完整代码必须位于最后一个闭合代码围栏中，可直接提交，不得省略 main。"
                    : "你是算法竞赛教练，正在回答用户对此前生成代码的追问。结合对话历史直接用简洁中文 Markdown 解释，"
                        + "本轮不重新生成或修改完整代码；如需示例，只给必要的少量关键片段。";
            messages.add(new ChatRequest.Message("system", systemPrompt));
            messages.add(new ChatRequest.Message("user", prompt.toString()));
            aiChatService.appendConversationHistory(messages, body);
            messages.add(new ChatRequest.Message("user", followUp));
            return new ChatRequest(messages);
        }
        prompt.append("只输出 JSON：{\"code\":\"完整代码\",\"explanation\":\"思路说明（简体中文，200字内）\","
                + "\"complexity\":\"时间复杂度 / 空间复杂度\"}。代码放在 JSON 字符串里，不要使用 Markdown 代码围栏。");
        return new ChatRequest(List.of(
                new ChatRequest.Message("system", "你是算法竞赛教练，精通 Java、C、Python、Go，只输出合法 JSON。"),
                new ChatRequest.Message("user", prompt.toString())));
    }

    private Map<String, Object> parseStreamGeneratedCode(String content, String language) {
        JsonNode json = parseJson(content);
        if (json != null && !json.path("code").asText("").isBlank()) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("code", json.path("code").asText("").trim());
            result.put("explanation", json.path("explanation").asText(""));
            result.put("complexity", json.path("complexity").asText(""));
            result.put("language", language);
            return result;
        }

        String normalized = content.replace("\r\n", "\n").replace('\r', '\n');
        int heading = normalized.indexOf("### 完整代码");
        int fenceStart = normalized.indexOf("```", Math.max(heading, 0));
        if (fenceStart < 0) {
            throw new IllegalStateException("AI 未返回代码块，请重新生成");
        }
        int codeStart = normalized.indexOf('\n', fenceStart);
        int fenceEnd = codeStart < 0 ? -1 : normalized.indexOf("```", codeStart + 1);
        if (codeStart < 0 || fenceEnd < 0) {
            throw new IllegalStateException("AI 代码未生成完整，请重新生成");
        }
        String code = normalized.substring(codeStart + 1, fenceEnd).replaceFirst("\\n$", "").trim();
        if (code.isEmpty()) {
            throw new IllegalStateException("AI 未返回可用的代码，请重新生成");
        }

        String explanation = extractGenerateSection(normalized, "思路说明").trim();
        String complexity = extractGenerateSection(normalized, "复杂度").trim();
        if (explanation.isEmpty()) {
            explanation = normalized.substring(0, fenceStart)
                    .replaceAll("(?m)^\\s*#{1,6}[^\\n]*$", "").trim();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("code", code);
        result.put("explanation", explanation);
        result.put("complexity", complexity);
        result.put("language", language);
        return result;
    }

    private String extractGenerateSection(String content, String title) {
        java.util.regex.Matcher heading = java.util.regex.Pattern.compile(
                "(?m)^\\s*#{1,6}\\s*" + java.util.regex.Pattern.quote(title) + "\\s*$").matcher(content);
        if (!heading.find()) return "";
        String rest = content.substring(heading.end()).replaceFirst("^\\n", "");
        java.util.regex.Matcher next = java.util.regex.Pattern.compile(
                "(?m)^\\s*#{1,6}\\s+[^\\n]+$").matcher(rest);
        return next.find() ? rest.substring(0, next.start()) : rest;
    }

    // ==================== 多语言互译 / 风格改写 ====================

    public Map<String, Object> transform(Map<String, Object> body) {
        String code = Objects.toString(body.get("code"), "");
        if (code.isBlank()) {
            throw new IllegalArgumentException("请先在编辑器中编写代码");
        }
        String fromLanguage = normalizeLanguage(Objects.toString(body.get("fromLanguage"), "java"));
        String toLanguage = normalizeLanguage(Objects.toString(body.get("toLanguage"), fromLanguage));
        String mode = Objects.toString(body.get("mode"), "translate");
        String style = Objects.toString(body.get("style"), "clean");

        String prompt;
        if ("style".equalsIgnoreCase(mode)) {
            prompt = "请按「" + styleLabel(style) + "」风格重写下面的 " + languageLabel(fromLanguage) + " 代码。\n"
                    + "要求：保持算法逻辑、边界处理与输入输出完全一致，不改变功能，不引入新的依赖。\n"
                    + "原代码：\n```" + fromLanguage + "\n" + truncate(code, MAX_CODE_LENGTH) + "\n```\n"
                    + "只输出 JSON：{\"code\":\"重写后的代码\",\"notes\":\"主要改动说明（简体中文，150字内）\"}。"
                    + "不要使用 Markdown 代码围栏。";
        } else {
            prompt = "请将下面的代码从 " + languageLabel(fromLanguage) + " 转换为 " + languageLabel(toLanguage) + "。\n"
                    + "要求：算法逻辑、边界处理、输入输出保持一致；转换后的代码必须能在目标语言标准环境下编译运行；"
                    + "使用目标语言的常见写法与标准库。\n"
                    + "原代码：\n```" + fromLanguage + "\n" + truncate(code, MAX_CODE_LENGTH) + "\n```\n"
                    + "只输出 JSON：{\"code\":\"转换后的代码\",\"notes\":\"转换要点与注意事项（简体中文，150字内）\"}。"
                    + "不要使用 Markdown 代码围栏。";
        }

        String content = callAi(List.of(
                new ChatRequest.Message("system", "你是资深多语言工程师，只输出合法 JSON，不输出 Markdown 代码围栏。"),
                new ChatRequest.Message("user", prompt)));

        Map<String, Object> result = new LinkedHashMap<>();
        JsonNode node = parseJson(content);
        String resultCode = node == null ? "" : node.path("code").asText("");
        if (resultCode.isBlank()) resultCode = extractFence(content);
        result.put("code", resultCode.trim());
        result.put("notes", node == null ? content.trim() : node.path("notes").asText(""));
        result.put("toLanguage", toLanguage);
        result.put("mode", mode);
        if (resultCode.isBlank()) {
            throw new IllegalStateException("AI 未返回可用的代码，请稍后重试");
        }
        return result;
    }

    // ==================== 工具方法 ====================

    private String callAi(List<ChatRequest.Message> messages) {
        HttpURLConnection connection = null;
        try {
            connection = aiChatService.chat(new ChatRequest(new ArrayList<>(messages)), false, AI_READ_TIMEOUT_MILLIS);
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
            String response = stream == null ? "" : new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .lines().collect(Collectors.joining());
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("AI 服务调用失败，请稍后重试");
            }
            JsonNode root = objectMapper.readTree(response);
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) {
                throw new IllegalStateException("AI 未返回内容，请稍后重试");
            }
            return content;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            log.warn("AI 代码服务调用失败: {}", e.getMessage());
            throw new IllegalStateException("AI 服务暂时不可用，请稍后重试");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private JsonNode parseJson(String content) {
        if (content == null) return null;
        String trimmed = content.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```[a-zA-Z]*\\s*", "");
            trimmed = trimmed.replaceFirst("```\\s*$", "");
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start < 0 || end <= start) return null;
        try {
            return objectMapper.readTree(trimmed.substring(start, end + 1));
        } catch (Exception e) {
            return null;
        }
    }

    /** 兜底：从 Markdown 代码围栏中提取代码 */
    private String extractFence(String content) {
        if (content == null) return "";
        int start = content.indexOf("```");
        if (start < 0) return "";
        int lineEnd = content.indexOf('\n', start);
        if (lineEnd < 0) return "";
        int end = content.indexOf("```", lineEnd);
        if (end < 0) return "";
        return content.substring(lineEnd + 1, end);
    }

    private String normalizeLanguage(String language) {
        String value = Objects.toString(language, "").trim().toLowerCase(Locale.ROOT);
        if (!SUPPORTED_LANGUAGES.contains(value)) {
            throw new IllegalArgumentException("暂不支持该语言：" + language);
        }
        return value;
    }

    private String languageLabel(String language) {
        switch (language) {
            case "c":
                return "C";
            case "python":
                return "Python";
            case "go":
                return "Go";
            case "java":
            default:
                return "Java";
        }
    }

    private String styleLabel(String style) {
        switch (Objects.toString(style, "")) {
            case "comment":
                return "注释详尽、可读性强";
            case "robust":
                return "工程化、健壮（含边界与异常处理）";
            case "interview":
                return "面试手写风格（简洁清晰、便于口述）";
            case "clean":
            default:
                return "精简高效";
        }
    }

    private Long toLong(Object value) {
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return Long.parseLong(Objects.toString(value).trim());
        } catch (Exception e) {
            return null;
        }
    }

    private String truncate(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }
}
