package com.algoviz.service;

import com.algoviz.dto.ChatRequest;
import com.algoviz.entity.OJProblem;
import com.algoviz.entity.OJSolution;
import com.algoviz.mapper.OJProblemMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 后台 AI 题解辅助：生成题解草稿、校对已有题解
 */
@Slf4j
@Service
public class AISolutionAssistantService {

    private static final int AI_READ_TIMEOUT_MILLIS = 150_000;
    private static final int MAX_CONTENT_LENGTH = 12_000;

    @Autowired
    private AIChatService aiChatService;

    @Autowired
    private OJProblemMapper problemMapper;

    @Autowired
    private OJSolutionService solutionService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // ==================== 生成题解 ====================

    public Map<String, Object> generate(Map<String, Object> body) {
        Long problemId = toLong(body.get("problemId"));
        if (problemId == null) {
            throw new IllegalArgumentException("请填写题目 ID");
        }
        OJProblem problem = problemMapper.getProblemById(problemId);
        if (problem == null) {
            throw new IllegalArgumentException("题目不存在：" + problemId);
        }
        String language = Objects.toString(body.get("language"), "java").trim();
        String style = Objects.toString(body.get("style"), "detailed").trim();

        String prompt = "请为下面的算法题写一篇高质量题解，供平台发布给用户学习。\n"
                + "题目：" + problem.getTitle();
        if (problem.getDifficulty() != null) prompt += "（难度 " + problem.getDifficulty() + "）";
        if (problem.getTags() != null && !problem.getTags().isBlank()) prompt += "，标签：" + problem.getTags();
        prompt += "\n";
        String description = Objects.toString(problem.getDescription(), "");
        if (!description.isBlank()) {
            prompt += "题目描述：\n" + truncate(description, 4000) + "\n";
        }
        prompt += "使用语言：" + language + "；风格：" + ("concise".equalsIgnoreCase(style) ? "精简（重点突出，篇幅短）" : "详细（从思路推导到实现细节）") + "\n"
                + "题解需包含：思路分析、关键步骤、完整可运行代码（" + language + "）、复杂度分析、易错点与边界。\n"
                + "只输出 JSON：{\"title\":\"题解标题\",\"content\":\"完整题解 Markdown 正文\"}，"
                + "content 中使用 \\n 表示换行，不要用 Markdown 代码围栏包裹整个 JSON。";

        String content = callAi(List.of(
                new ChatRequest.Message("system", "你是算法题解作者，只输出合法 JSON，内容使用简体中文。"),
                new ChatRequest.Message("user", prompt)));

        JsonNode node = parseJson(content);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("title", node == null ? problem.getTitle() + " 题解" : node.path("title").asText(problem.getTitle() + " 题解"));
        result.put("content", node == null ? content.trim() : node.path("content").asText(content.trim()));
        result.put("problemId", problem.getId());
        result.put("problemTitle", problem.getTitle());
        result.put("language", language);
        return result;
    }

    // ==================== 校对题解 ====================

    public Map<String, Object> review(Map<String, Object> body) {
        Long solutionId = toLong(body.get("solutionId"));
        String rawContent = Objects.toString(body.get("content"), "").trim();

        OJSolution solution = solutionId == null ? null : solutionService.adminGetDetail(solutionId);
        if (solutionId != null && solution == null) {
            throw new IllegalArgumentException("题解不存在：" + solutionId);
        }
        String source;
        if (solution != null) {
            source = composeSolution(solution);
        } else if (!rawContent.isEmpty()) {
            source = rawContent;
        } else {
            throw new IllegalArgumentException("请提供要校对的题解内容");
        }

        String prompt = "请校对下面这篇算法题解，检查：概念与结论错误、代码逻辑/边界错误、复杂度分析是否准确、"
                + "表述是否清晰、是否遗漏关键点。\n"
                + (solution != null && solution.getProblemTitle() != null ? "所属题目：" + solution.getProblemTitle() + "\n" : "")
                + "题解内容：\n" + truncate(source, MAX_CONTENT_LENGTH) + "\n\n"
                + "只输出 JSON：{\"score\":0-100,\"problems\":[\"发现的问题\"],\"suggestions\":[\"修改建议\"],"
                + "\"polished\":\"润色后的完整题解（Markdown）\"}。"
                + "如果题解没有问题，problems 返回空数组。";

        String content = callAi(List.of(
                new ChatRequest.Message("system", "你是严谨的算法题解审校专家，只输出合法 JSON，使用简体中文。"),
                new ChatRequest.Message("user", prompt)));

        JsonNode node = parseJson(content);
        Map<String, Object> result = new LinkedHashMap<>();
        if (node == null) {
            result.put("score", 0);
            result.put("problems", new ArrayList<>());
            result.put("suggestions", new ArrayList<>());
            result.put("polished", "");
            result.put("fallback", content.trim());
            return result;
        }
        result.put("score", node.path("score").asInt(0));
        result.put("problems", stringList(node.path("problems")));
        result.put("suggestions", stringList(node.path("suggestions")));
        result.put("polished", node.path("polished").asText(""));
        return result;
    }

    // ==================== 工具方法 ====================

    private String composeSolution(OJSolution solution) {
        StringBuilder sb = new StringBuilder();
        if (solution.getTitle() != null) sb.append("# ").append(solution.getTitle()).append("\n\n");
        if (solution.getIdea() != null && !solution.getIdea().isBlank()) {
            sb.append("## 思路\n").append(solution.getIdea()).append("\n\n");
        }
        if (solution.getProcess() != null && !solution.getProcess().isBlank()) {
            sb.append("## 解题过程\n").append(solution.getProcess()).append("\n\n");
        }
        if (solution.getCode() != null && !solution.getCode().isBlank()) {
            sb.append("## 代码\n```").append(Objects.toString(solution.getCodeLang(), ""))
                    .append("\n").append(solution.getCode()).append("\n```\n\n");
        }
        if (solution.getComplexity() != null && !solution.getComplexity().isBlank()) {
            sb.append("## 复杂度\n").append(solution.getComplexity()).append("\n");
        }
        return sb.toString().trim();
    }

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
            log.warn("AI 题解助手调用失败: {}", e.getMessage());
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

    private List<String> stringList(JsonNode node) {
        List<String> list = new ArrayList<>();
        if (node == null) return list;
        node.forEach(item -> {
            String value = item.asText("").trim();
            if (!value.isEmpty()) list.add(value);
        });
        return list;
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
