package com.algoviz.service;

import com.algoviz.dto.ChatRequest;
import com.algoviz.entity.OJProblem;
import com.algoviz.entity.Submission;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.StudyCenterMapper;
import com.algoviz.mapper.SubmissionMapper;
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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class StudyCenterService {

    private static final int MAX_CODE_LENGTH = 8000;
    private static final int AI_READ_TIMEOUT_MILLIS = 90_000;

    @Autowired
    private StudyCenterMapper studyCenterMapper;
    @Autowired
    private SubmissionMapper submissionMapper;
    @Autowired
    private OJProblemMapper problemMapper;
    @Autowired
    private GrowthPlanService growthPlanService;
    @Autowired
    private UserMessageService userMessageService;
    @Autowired
    private AIChatService aiChatService;
    @Autowired
    private UserExpService userExpService;
    @Autowired
    private ObjectMapper objectMapper;

    // ==================== 错题本 ====================

    public Map<String, Object> wrongBook(Long userId) {
        List<Map<String, Object>> rows = studyCenterMapper.findWrongBook(userId);
        Map<Long, Integer> failureStreaks = computeFailureStreaks(userId);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Long problemId = ((Number) row.get("problemId")).longValue();
            int streak = failureStreaks.getOrDefault(problemId, 0);
            Map<String, Object> item = new LinkedHashMap<>(row);
            item.put("failureStreak", streak);
            item.put("needReminder", streak >= 3);
            items.add(item);
        }
        long reminderCount = items.stream().filter(i -> Boolean.TRUE.equals(i.get("needReminder"))).count();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("items", items);
        result.put("total", items.size());
        result.put("reminderCount", reminderCount);
        return result;
    }

    /** 逐题统计「最近连续未通过次数」：从最近提交向前数，遇到 AC 或换题即停止 */
    private Map<Long, Integer> computeFailureStreaks(Long userId) {
        Map<Long, Integer> streaks = new HashMap<>();
        Set<Long> stopped = new HashSet<>();
        for (Map<String, Object> row : studyCenterMapper.findRecentStatuses(userId)) {
            Long problemId = ((Number) row.get("problemId")).longValue();
            String status = Objects.toString(row.get("status"), "");
            if (stopped.contains(problemId)) continue;
            if ("AC".equals(status)) {
                stopped.add(problemId);
                continue;
            }
            streaks.merge(problemId, 1, Integer::sum);
        }
        return streaks;
    }

    // ==================== 单题提交历史 ====================

    public Map<String, Object> problemSubmissions(Long userId, Long problemId) {
        OJProblem problem = problemMapper.getProblemById(problemId);
        if (problem == null) throw new IllegalArgumentException("题目不存在");
        List<Submission> submissions = studyCenterMapper.findUserProblemSubmissions(userId, problemId);
        int acceptedTotal = studyCenterMapper.countAcceptedRuntimes(problemId);
        List<Map<String, Object>> timeline = new ArrayList<>();
        for (Submission submission : submissions) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("submissionId", submission.getSubmissionId());
            item.put("status", submission.getStatus());
            item.put("language", submission.getLanguage());
            item.put("runtime", submission.getRuntime());
            item.put("memory", submission.getMemory());
            item.put("submitTime", submission.getSubmitTime());
            item.put("code", submission.getCode());
            item.put("errorMessage", submission.getErrorMessage());
            item.put("beatRate", beatRate(problemId, submission));
            timeline.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("problemId", problemId);
        result.put("problemNo", problem.getProblemNo());
        result.put("title", problem.getTitle());
        result.put("difficulty", problem.getDifficulty());
        result.put("totalSubmissions", timeline.size());
        result.put("acceptedSubmissions", acceptedTotal);
        result.put("timeline", timeline);
        return result;
    }

    /** 用时击败百分比：同题所有 AC 提交中，比本次运行时间慢的比例 */
    private Double beatRate(Long problemId, Submission submission) {
        Integer runtime = submission.getRuntime();
        if (!"AC".equals(submission.getStatus()) || runtime == null || runtime <= 0) return null;
        int total = studyCenterMapper.countAcceptedRuntimes(problemId);
        if (total <= 1) return 100D;
        int slower = studyCenterMapper.countAcceptedRuntimeGreater(problemId, runtime);
        return Math.round(slower * 1000D / total) / 10D;
    }

    // ==================== 排行榜 ====================

    public Map<String, Object> leaderboard(Long userId, String type, String range) {
        String normalizedType = type == null ? "solved" : type.trim().toLowerCase();
        String normalizedRange = range == null ? "all" : range.trim().toLowerCase();
        if (!Set.of("solved", "checkin", "plan").contains(normalizedType)) {
            throw new IllegalArgumentException("榜单类型仅支持 solved、checkin、plan");
        }
        if (!Set.of("day", "week", "all").contains(normalizedRange)) {
            throw new IllegalArgumentException("榜单范围仅支持 day、week、all");
        }
        LocalDate today = LocalDate.now();
        LocalDateTime startTime = null;
        LocalDate startDate = null;
        if ("day".equals(normalizedRange)) {
            startTime = today.atStartOfDay();
            startDate = today;
        } else if ("week".equals(normalizedRange)) {
            LocalDate monday = today.with(DayOfWeek.MONDAY);
            startTime = monday.atStartOfDay();
            startDate = monday;
        }
        List<Map<String, Object>> rows;
        if ("checkin".equals(normalizedType)) {
            rows = studyCenterMapper.leaderboardCheckin(startDate);
        } else if ("plan".equals(normalizedType)) {
            rows = studyCenterMapper.leaderboardPlan(startTime);
        } else {
            rows = studyCenterMapper.leaderboardSolved(startTime);
        }
        List<Map<String, Object>> list = new ArrayList<>();
        Integer myRank = null;
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> row = new LinkedHashMap<>(rows.get(i));
            int rank = i + 1;
            row.put("rank", rank);
            Long rowUserId = row.get("userId") == null ? null : ((Number) row.get("userId")).longValue();
            if (userId != null && userId.equals(rowUserId)) myRank = rank;
            list.add(row);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("type", normalizedType);
        result.put("range", normalizedRange);
        result.put("list", list);
        result.put("myRank", myRank);
        return result;
    }

    // ==================== 公开个人主页 ====================

    public Map<String, Object> publicProfile(Long userId, Long viewerId) {
        Map<String, Object> user = studyCenterMapper.findUserBasic(userId);
        if (user == null) throw new IllegalArgumentException("用户不存在或已注销");
        // 访问记录：仅记录登录用户访问他人主页，同一访客每天去重
        if (viewerId != null && !viewerId.equals(userId)) {
            try {
                studyCenterMapper.recordProfileVisit(userId, viewerId);
            } catch (Exception e) {
                log.warn("记录主页访问失败: userId={}, visitorId={}, message={}", userId, viewerId, e.getMessage());
            }
        }
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("userId", userId);
        profile.put("username", user.get("username"));
        profile.put("nickname", user.get("nickname"));
        profile.put("avatar", user.get("avatar"));
        profile.put("joinedAt", user.get("createdAt"));

        int totalSubmissions = submissionMapper.countByUserId(userId);
        int solved = submissionMapper.countSolvedProblemsByUserId(userId);
        int attempted = submissionMapper.countAttemptedProblemsByUserId(userId);
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("solved", solved);
        stats.put("attempted", attempted);
        stats.put("submissions", totalSubmissions);
        stats.put("acRate", totalSubmissions == 0 ? 0D
                : Math.round(submissionMapper.countACByUserId(userId) * 1000D / totalSubmissions) / 10D);
        profile.put("stats", stats);

        LocalDateTime heatmapStart = LocalDate.now().minusDays(364).atStartOfDay();
        Map<String, Integer> heatmap = new LinkedHashMap<>();
        for (Map<String, Object> row : studyCenterMapper.findSubmissionHeatmap(userId, heatmapStart)) {
            heatmap.put(Objects.toString(row.get("day"), ""), ((Number) row.get("count")).intValue());
        }
        profile.put("heatmap", heatmap);

        Map<String, Map<String, Object>> difficulty = new LinkedHashMap<>();
        for (String key : Arrays.asList("easy", "medium", "hard")) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("solved", 0);
            item.put("attempted", 0);
            difficulty.put(key, item);
        }
        for (Map<String, Object> row : studyCenterMapper.findDifficultyStats(userId)) {
            String key = Objects.toString(row.get("difficulty"), "").toLowerCase();
            if (!difficulty.containsKey(key)) continue;
            difficulty.get(key).put("solved", ((Number) row.get("solved")).intValue());
            difficulty.get(key).put("attempted", ((Number) row.get("attempted")).intValue());
        }
        profile.put("difficulty", difficulty);

        Map<String, Integer> tagCount = new LinkedHashMap<>();
        for (String tags : studyCenterMapper.findSolvedTags(userId)) {
            for (String tag : tags.split(",")) {
                String name = tag.trim();
                if (!name.isEmpty()) tagCount.merge(name, 1, Integer::sum);
            }
        }
        List<Map<String, Object>> tagRadar = tagCount.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue())
                .limit(8)
                .map(e -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("tag", e.getKey());
                    item.put("count", e.getValue());
                    return item;
                })
                .collect(Collectors.toList());
        profile.put("tags", tagRadar);

        profile.put("recentAccepted", studyCenterMapper.findRecentAccepted(userId));
        profile.put("checkins", growthPlanService.getCheckinStats(userId));

        // 解题进度：已解 / 题库总量，按难度拆分
        Map<String, Object> totals = studyCenterMapper.findActiveProblemTotals();
        int totalProblems = totals == null || totals.get("total") == null ? 0 : ((Number) totals.get("total")).intValue();
        Map<String, Object> progress = new LinkedHashMap<>();
        progress.put("total", totalProblems);
        progress.put("solved", solved);
        progress.put("percent", percent(solved, totalProblems));
        Map<String, Map<String, Object>> progressByDifficulty = new LinkedHashMap<>();
        for (String key : Arrays.asList("easy", "medium", "hard")) {
            int difficultyTotal = totals == null || totals.get(key) == null ? 0 : ((Number) totals.get(key)).intValue();
            int difficultySolved = difficulty.get(key) == null ? 0 : ((Number) difficulty.get(key).get("solved")).intValue();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("total", difficultyTotal);
            item.put("solved", difficultySolved);
            item.put("percent", percent(difficultySolved, difficultyTotal));
            progressByDifficulty.put(key, item);
        }
        progress.put("byDifficulty", progressByDifficulty);
        profile.put("progress", progress);

        // 主页访问情况（仅展示聚合数据，不暴露访客身份）
        Map<String, Object> visits = new LinkedHashMap<>();
        visits.put("total", studyCenterMapper.countProfileVisits(userId));
        visits.put("visitors", studyCenterMapper.countProfileVisitors(userId));
        profile.put("visits", visits);

        profile.put("exp", userExpService.summary(userId));
        return profile;
    }

    private double percent(int value, int total) {
        if (total <= 0) return 0D;
        return Math.min(100D, Math.round(value * 1000D / total) / 10D);
    }

    // ==================== AI 导师 ====================

    public Map<String, Object> aiTutor(Map<String, Object> body) {
        String content = callAi(buildAiTutorRequest(body));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("content", content);
        return result;
    }

    public SseEmitter aiTutorStream(Map<String, Object> body) {
        return aiChatService.stream(buildAiTutorRequest(body), AI_READ_TIMEOUT_MILLIS, content -> {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("content", content.trim());
            return result;
        });
    }

    private ChatRequest buildAiTutorRequest(Map<String, Object> body) {
        Long problemId = toLong(body.get("problemId"));
        String code = Objects.toString(body.get("code"), "");
        String language = Objects.toString(body.get("language"), "java");
        String question = Objects.toString(body.get("question"), "").trim();
        String followUp = aiChatService.getFollowUp(body);
        if (code.isBlank()) throw new IllegalArgumentException("请先在编辑器中编写代码");
        OJProblem problem = problemId == null ? null : problemMapper.getProblemById(problemId);

        StringBuilder user = new StringBuilder();
        if (problem != null) {
            user.append("题目：").append(problem.getTitle()).append("（")
                    .append(problem.getProblemNo()).append("，难度 ").append(problem.getDifficulty()).append("）\n");
            String description = Objects.toString(problem.getDescription(), "");
            if (!description.isBlank()) {
                user.append("题目描述：").append(truncate(description, 2000)).append('\n');
            }
        }
        user.append("语言：").append(language).append('\n');
        user.append("最初问题：").append(question.isEmpty() ? "请帮我定位代码问题并给出优化方向" : question).append('\n');
        user.append("用户当前代码：\n```").append(language).append('\n').append(truncate(code, MAX_CODE_LENGTH)).append("\n```");

        String systemPrompt = "你是 AlgoViz 算法导师。只做错误定位、复杂度提示和解题思路引导，"
                + "必须遵守：不输出完整可直接提交的答案代码，最多给出不超过 5 行的伪代码或局部片段；"
                + "回答用简体中文，条理清晰，先指出问题再给提示。";
        if (!followUp.isEmpty()) {
            systemPrompt += "当前是对此前评判结果的连续追问，请结合对话历史直接解释用户不理解的部分，不要重复整套分析。";
        }
        List<ChatRequest.Message> messages = new ArrayList<>();
        messages.add(new ChatRequest.Message("system", systemPrompt));
        messages.add(new ChatRequest.Message("user", user.toString()));
        if (!followUp.isEmpty()) {
            aiChatService.appendConversationHistory(messages, body);
            messages.add(new ChatRequest.Message("user", followUp));
        }
        return new ChatRequest(messages);
    }

    // ==================== 复杂度分析 ====================

    public Map<String, Object> analyzeComplexity(Map<String, Object> body) {
        Long problemId = toLong(body.get("problemId"));
        String code = Objects.toString(body.get("code"), "");
        String language = Objects.toString(body.get("language"), "java");
        if (code.isBlank()) throw new IllegalArgumentException("请先在编辑器中编写代码");
        OJProblem problem = problemId == null ? null : problemMapper.getProblemById(problemId);

        String prompt = "请分析下面这段算法代码的时间复杂度和空间复杂度，并提示可能超时的风险用例。\n"
                + "只输出 JSON：{\"timeComplexity\":\"O(n)\",\"spaceComplexity\":\"O(1)\","
                + "\"riskCases\":[\"可能的超时或边界场景\"],\"suggestions\":\"优化建议\"}。\n"
                + (problem == null ? "" : "题目：" + problem.getTitle() + "，难度 " + problem.getDifficulty() + "\n")
                + "语言：" + language + "\n代码：\n```" + language + "\n" + truncate(code, MAX_CODE_LENGTH) + "\n```";

        String content = callAi(new ChatRequest(Arrays.asList(
                new ChatRequest.Message("system", "你是算法复杂度分析专家，必须只输出一个 JSON 对象，不要输出 Markdown。"),
                new ChatRequest.Message("user", prompt))));

        Map<String, Object> result = new LinkedHashMap<>();
        try {
            JsonNode node = objectMapper.readTree(extractJson(content));
            result.put("timeComplexity", node.path("timeComplexity").asText(""));
            result.put("spaceComplexity", node.path("spaceComplexity").asText(""));
            result.put("suggestions", node.path("suggestions").asText(""));
            List<String> risks = new ArrayList<>();
            node.path("riskCases").forEach(item -> risks.add(item.asText("")));
            result.put("riskCases", risks);
        } catch (Exception e) {
            result.put("timeComplexity", "");
            result.put("spaceComplexity", "");
            result.put("suggestions", content);
            result.put("riskCases", Collections.emptyList());
        }
        return result;
    }

    public SseEmitter analyzeComplexityStream(Map<String, Object> body) {
        Long problemId = toLong(body.get("problemId"));
        String code = Objects.toString(body.get("code"), "");
        String language = Objects.toString(body.get("language"), "java");
        String followUp = aiChatService.getFollowUp(body);
        if (code.isBlank()) throw new IllegalArgumentException("请先在编辑器中编写代码");
        OJProblem problem = problemId == null ? null : problemMapper.getProblemById(problemId);

        String context = (problem == null ? "" : "题目：" + problem.getTitle() + "，难度 " + problem.getDifficulty() + "\n")
                + "语言：" + language + "\n代码：\n```" + language + "\n" + truncate(code, MAX_CODE_LENGTH) + "\n```";
        List<ChatRequest.Message> messages = new ArrayList<>();
        if (followUp.isEmpty()) {
            String prompt = "请分析下面这段算法代码，严格按以下 Markdown 格式输出，不要输出 JSON，不要增加其他章节：\n"
                    + "时间复杂度：O(...)\n空间复杂度：O(...)\n"
                    + "### 优化建议\n用简体中文给出具体建议\n### 风险场景\n每行一个可能的超时或边界场景\n\n" + context;
            messages.add(new ChatRequest.Message("system", "你是算法复杂度分析专家，严格按用户指定的 Markdown 格式输出。"));
            messages.add(new ChatRequest.Message("user", prompt));
        } else {
            messages.add(new ChatRequest.Message("system", "你是算法复杂度分析专家，正在回答用户对此前分析结果的追问。"
                    + "结合代码和对话历史，用简洁中文 Markdown 直接解释推导过程，不要重复整套指标卡片，不要输出完整代码。"));
            messages.add(new ChatRequest.Message("user", "以下是最初复杂度分析对应的代码上下文：\n" + context));
            aiChatService.appendConversationHistory(messages, body);
            messages.add(new ChatRequest.Message("user", followUp));
        }
        return aiChatService.stream(new ChatRequest(messages), AI_READ_TIMEOUT_MILLIS,
                followUp.isEmpty() ? this::parseComplexityStream : content -> {
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("content", content.trim());
                    return result;
                });
    }

    private Map<String, Object> parseComplexityStream(String content) {
        String normalized = content.replace("\r\n", "\n").replace('\r', '\n').trim();
        String time = extractComplexityMetric(normalized, "时间复杂度");
        String space = extractComplexityMetric(normalized, "空间复杂度");
        String suggestions = extractMarkdownSection(normalized, "优化建议").trim();
        List<String> risks = new ArrayList<>();
        String riskSection = extractMarkdownSection(normalized, "风险场景");
        if (!riskSection.isBlank()) {
            for (String line : riskSection.split("\\n")) {
                String risk = line.trim().replaceFirst("^([-*+]\\s+|\\d+[.、)]\\s*)", "").trim();
                if (!risk.isEmpty()) risks.add(risk);
            }
        }
        if (time.isEmpty() && space.isEmpty() && suggestions.isEmpty() && risks.isEmpty()) {
            suggestions = normalized;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("timeComplexity", time);
        result.put("spaceComplexity", space);
        result.put("suggestions", suggestions);
        result.put("riskCases", risks);
        return result;
    }

    private String extractComplexityMetric(String content, String label) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile(
                "(?m)^\\s*(?:[#*]+\\s*)?" + java.util.regex.Pattern.quote(label)
                        + "\\s*[：:]\\s*([^\\n]+)").matcher(content);
        if (!matcher.find()) return "";
        return matcher.group(1).replaceAll("^[*\\s]+|[*\\s]+$", "");
    }

    private String extractMarkdownSection(String content, String title) {
        java.util.regex.Matcher heading = java.util.regex.Pattern.compile(
                "(?m)^\\s*#{1,6}\\s*" + java.util.regex.Pattern.quote(title) + "\\s*$").matcher(content);
        if (!heading.find()) return "";
        String rest = content.substring(heading.end()).replaceFirst("^\\n", "");
        java.util.regex.Matcher next = java.util.regex.Pattern.compile(
                "(?m)^\\s*#{1,6}\\s+[^\\n]+$").matcher(rest);
        return next.find() ? rest.substring(0, next.start()) : rest;
    }

    // ==================== AI 复盘周报 ====================

    public Map<String, Object> generateWeeklyReport(Long userId, String username, boolean sendEmail, String email) {
        LocalDate today = LocalDate.now();
        LocalDateTime weekStart = today.minusDays(6).atStartOfDay();
        int submissions = studyCenterMapper.countSubmissionsSince(userId, weekStart);
        int accepted = studyCenterMapper.countAcceptedSince(userId, weekStart);
        int solved = studyCenterMapper.countSolvedSince(userId, weekStart);
        int checkins = studyCenterMapper.countCheckinsSince(userId, today.minusDays(6));
        int planAccepted = studyCenterMapper.countPlanAcceptedSince(userId, weekStart);
        List<Map<String, Object>> wrongItems = studyCenterMapper.findWrongBook(userId);
        List<String> weakTags = new ArrayList<>();
        for (Map<String, Object> item : wrongItems) {
            String tags = Objects.toString(item.get("tags"), "");
            for (String tag : tags.split(",")) {
                String name = tag.trim();
                if (!name.isEmpty() && !weakTags.contains(name)) weakTags.add(name);
            }
            if (weakTags.size() >= 5) break;
        }

        StringBuilder facts = new StringBuilder();
        facts.append("统计区间：").append(today.minusDays(6)).append(" 至 ").append(today).append('\n');
        facts.append("提交次数：").append(submissions).append("，通过提交：").append(accepted)
                .append("，通过题目数：").append(solved).append('\n');
        facts.append("打卡天数：").append(checkins).append("，成长计划完成题数：").append(planAccepted).append('\n');
        facts.append("错题本题数：").append(wrongItems.size()).append('\n');
        if (!weakTags.isEmpty()) facts.append("薄弱标签：").append(String.join("、", weakTags)).append('\n');

        String content;
        try {
            content = callAi(new ChatRequest(Arrays.asList(
                    new ChatRequest.Message("system",
                            "你是算法学习教练，请根据用户本周真实学习数据写一份复盘周报。"
                                    + "使用简体中文，包含：本周亮点、薄弱环节、下周可执行的 3 条建议。不要编造数据。"),
                    new ChatRequest.Message("user", facts.toString()))));
        } catch (Exception e) {
            log.warn("周报 AI 生成失败，使用本地统计兜底: userId={}, message={}", userId, e.getMessage());
            content = "本周提交 " + submissions + " 次，通过 " + accepted + " 次，新通过 " + solved + " 道题，打卡 "
                    + checkins + " 天。\n建议：巩固薄弱标签 " + (weakTags.isEmpty() ? "暂无" : String.join("、", weakTags))
                    + "，保持每日一题，复盘错题本中的题目。";
        }

        String title = "学习周报（" + today.minusDays(6) + " ~ " + today + "）";
        userMessageService.push(userId, "WEEKLY_REPORT", title, content, "/pages/profile.html#notification");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("title", title);
        result.put("content", content);
        result.put("stats", Map.of(
                "submissions", submissions,
                "accepted", accepted,
                "solved", solved,
                "checkins", checkins,
                "planAccepted", planAccepted,
                "wrongCount", wrongItems.size()));
        result.put("weakTags", weakTags);
        return result;
    }

    // ==================== AI 调用工具 ====================

    private String callAi(ChatRequest request) {
        HttpURLConnection connection = null;
        try {
            connection = aiChatService.chat(request, false, AI_READ_TIMEOUT_MILLIS);
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
            String response = stream == null ? "" : new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .lines().collect(Collectors.joining());
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("AI 服务调用失败，请稍后重试");
            }
            JsonNode root = objectMapper.readTree(response);
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) throw new IllegalStateException("AI 未返回内容，请稍后重试");
            return content.trim();
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("AI 服务暂时不可用，请稍后重试");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private String extractJson(String content) {
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start < 0 || end <= start) return "{}";
        return content.substring(start, end + 1);
    }

    private Long toLong(Object value) {
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String truncate(String value, int max) {
        if (value == null) return "";
        return value.length() > max ? value.substring(0, max) : value;
    }
}
