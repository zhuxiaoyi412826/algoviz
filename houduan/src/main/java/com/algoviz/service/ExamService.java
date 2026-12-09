package com.algoviz.service;

import com.algoviz.dto.ChatRequest;
import com.algoviz.entity.ExamPaper;
import com.algoviz.entity.ExamPaperQuestion;
import com.algoviz.entity.ExamRecord;
import com.algoviz.mapper.ExamMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * AI 模拟考试：只从现有面试题库抽题，AI 负责重排顺序与知识点分组。
 */
@Slf4j
@Service
public class ExamService {

    private static final int MAX_QUESTIONS = 100;
    private static final int AI_READ_TIMEOUT_MILLIS = 120_000;

    @Autowired
    private ExamMapper examMapper;
    @Autowired
    private AIChatService aiChatService;
    @Autowired
    private ObjectMapper objectMapper;

    // ==================== 组卷 ====================

    @Transactional
    public ExamPaper createAiPaper(Map<String, Object> body, Long userId, String userName,
                                   String visibility, String status) throws Exception {
        int easy = intValue(body.get("easyCount"), 0);
        int medium = intValue(body.get("mediumCount"), 0);
        int hard = intValue(body.get("hardCount"), 0);
        int total = easy + medium + hard;
        if (total <= 0) {
            int count = intValue(body.get("count"), 10);
            total = Math.min(Math.max(count, 1), MAX_QUESTIONS);
            // 默认比例：简单 30%、中等 50%、困难 20%
            easy = (int) Math.round(total * 0.3);
            medium = (int) Math.round(total * 0.5);
            hard = total - easy - medium;
        }
        if (total > MAX_QUESTIONS) throw new IllegalArgumentException("单套试卷最多 " + MAX_QUESTIONS + " 题");
        List<String> knowledgePoints = stringList(body.get("knowledgePoints"));

        Map<String, List<ExamPaperQuestion>> pools = new LinkedHashMap<>();
        pools.put("easy", fetchCandidates("easy", knowledgePoints, easy));
        pools.put("medium", fetchCandidates("medium", knowledgePoints, medium));
        pools.put("hard", fetchCandidates("hard", knowledgePoints, hard));
        if (pools.values().stream().allMatch(List::isEmpty)) {
            throw new IllegalArgumentException("没有符合条件（知识点/难度）的题目，请放宽条件后重试");
        }

        // 难度不足时自动用其他难度候选补齐，保证题量
        List<ExamPaperQuestion> selected = new ArrayList<>();
        int[] targets = {easy, medium, hard};
        String[] keys = {"easy", "medium", "hard"};
        List<ExamPaperQuestion> leftovers = new ArrayList<>();
        for (int i = 0; i < keys.length; i++) {
            List<ExamPaperQuestion> pool = pools.get(keys[i]);
            int take = Math.min(targets[i], pool.size());
            selected.addAll(pool.subList(0, take));
            leftovers.addAll(pool.subList(take, pool.size()));
        }
        if (selected.size() < total) {
            Collections.shuffle(leftovers);
            int need = total - selected.size();
            selected.addAll(leftovers.subList(0, Math.min(need, leftovers.size())));
        }
        if (selected.isEmpty()) throw new IllegalArgumentException("题库中没有可用题目");

        List<ExamPaperQuestion> ordered = arrangeByAi(body, selected, knowledgePoints);

        ExamPaper paper = new ExamPaper();
        paper.setTitle(nullToDefault((String) body.get("title"), "AI 模拟考试（" + ordered.size() + " 题）"));
        paper.setDescription(nullToDefault((String) body.get("description"), "由 AI 从现有面试题库抽题并按知识点分类生成"));
        paper.setSource("AI");
        paper.setVisibility(visibility == null ? "PRIVATE" : visibility);
        paper.setStatus(status == null ? "PUBLISHED" : status);
        paper.setQuestionCount(ordered.size());
        paper.setTotalScore(intValue(body.get("totalScore"), 100));
        paper.setTimeLimitMinutes(Math.min(Math.max(intValue(body.get("timeLimitMinutes"), 60), 5), 300));
        paper.setDifficultyRatio("简单" + easy + " / 中等" + medium + " / 困难" + hard);
        paper.setKnowledgePoints(String.join(",", knowledgePoints));
        paper.setCreatedBy(userId);
        paper.setCreatedByName(userName);
        persist(paper, ordered);
        return loadPaper(paper.getId());
    }

    private List<ExamPaperQuestion> fetchCandidates(String difficulty, List<String> knowledgePoints, int count) {
        if (count <= 0) return new ArrayList<>();
        int limit = Math.min(Math.max(count * 5, 20), 200);
        return new ArrayList<>(examMapper.findCandidates(difficulty, knowledgePoints, limit));
    }

    /**
     * AI 重排顺序并按知识点分组；只允许使用已选中的题目 ID，避免编造题目。
     */
    private List<ExamPaperQuestion> arrangeByAi(Map<String, Object> body, List<ExamPaperQuestion> selected,
                                                List<String> knowledgePoints) {
        Map<Long, ExamPaperQuestion> byId = selected.stream()
                .collect(Collectors.toMap(ExamPaperQuestion::getQuestionId, q -> q, (a, b) -> a));
        try {
            List<Map<String, Object>> candidates = selected.stream().map(q -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", q.getQuestionId());
                item.put("title", q.getTitle());
                item.put("difficulty", q.getDifficulty());
                item.put("tags", q.getTags());
                item.put("category", q.getCategory());
                return item;
            }).collect(Collectors.toList());

            String prompt = "请把下面的面试题按知识点/分类分组，并给出合理的考试作答顺序。\n"
                    + "只能使用给定题目 ID，不能新增、删除或编造题目，且每个 ID 必须且只能出现一次。\n"
                    + "只输出一个 JSON 对象，不要输出 Markdown：\n"
                    + "{\"title\":\"试卷标题\",\"groups\":[{\"name\":\"分组名\",\"questionIds\":[1,2]}]}\n"
                    + "用户要求的知识点：" + (knowledgePoints.isEmpty() ? "不限" : String.join("、", knowledgePoints)) + "\n"
                    + "题目列表：" + objectMapper.writeValueAsString(candidates);

            String content = callAi(new ChatRequest(Arrays.asList(
                    new ChatRequest.Message("system", "你是组卷老师，必须严格遵守题目 ID 约束，只输出 JSON。"),
                    new ChatRequest.Message("user", prompt))));
            JsonNode root = objectMapper.readTree(extractJson(content));
            List<ExamPaperQuestion> result = new ArrayList<>();
            Set<Long> used = new HashSet<>();
            JsonNode groups = root.path("groups");
            if (groups.isArray()) {
                for (JsonNode group : groups) {
                    String name = group.path("name").asText("综合");
                    for (JsonNode idNode : group.path("questionIds")) {
                        long id = idNode.asLong(0);
                        ExamPaperQuestion question = byId.get(id);
                        if (question == null || !used.add(id)) continue;
                        question.setGroupName(name);
                        result.add(question);
                    }
                }
            }
            if (result.size() < selected.size()) {
                for (ExamPaperQuestion question : selected) {
                    if (used.add(question.getQuestionId())) {
                        question.setGroupName(defaultGroup(question));
                        result.add(question);
                    }
                }
            }
            if (!result.isEmpty()) {
                if (body.get("title") == null || String.valueOf(body.get("title")).isBlank()) {
                    String aiTitle = root.path("title").asText("");
                    if (!aiTitle.isBlank()) body.put("title", aiTitle.length() > 60 ? aiTitle.substring(0, 60) : aiTitle);
                }
                for (ExamPaperQuestion question : result) {
                    if (question.getScore() == null || question.getScore() <= 0) question.setScore(10);
                }
                return result;
            }
        } catch (Exception e) {
            log.warn("AI 组卷失败，使用本地分类兜底：{}", e.getMessage());
        }
        selected.forEach(q -> q.setGroupName(defaultGroup(q)));
        return selected;
    }

    private String defaultGroup(ExamPaperQuestion question) {
        if (question.getCategory() != null && !question.getCategory().isBlank()) return question.getCategory();
        if (question.getTags() != null && !question.getTags().isBlank()) {
            return question.getTags().split(",")[0].trim();
        }
        return "综合";
    }

    @Transactional
    public ExamPaper createManualPaper(Map<String, Object> body, Long userId, String userName) {
        List<Long> questionIds = longList(body.get("questionIds"));
        if (questionIds.isEmpty()) throw new IllegalArgumentException("请至少选择一道题目");
        if (questionIds.size() > MAX_QUESTIONS) throw new IllegalArgumentException("单套试卷最多 " + MAX_QUESTIONS + " 题");

        ExamPaper paper = new ExamPaper();
        paper.setTitle(nullToDefault((String) body.get("title"), "自定义试卷"));
        paper.setDescription(nullToDefault((String) body.get("description"), null));
        paper.setSource("MANUAL");
        paper.setVisibility(nullToDefault((String) body.get("visibility"), "PUBLIC"));
        paper.setStatus(nullToDefault((String) body.get("status"), "DRAFT"));
        paper.setQuestionCount(questionIds.size());
        paper.setTotalScore(intValue(body.get("totalScore"), 100));
        paper.setTimeLimitMinutes(Math.min(Math.max(intValue(body.get("timeLimitMinutes"), 60), 5), 300));
        paper.setKnowledgePoints(String.join(",", stringList(body.get("knowledgePoints"))));
        paper.setCreatedBy(userId);
        paper.setCreatedByName(userName);

        Map<Long, ExamPaperQuestion> info = loadQuestionInfo(questionIds);
        List<ExamPaperQuestion> questions = new ArrayList<>();
        int index = 0;
        for (Long questionId : questionIds) {
            ExamPaperQuestion item = info.getOrDefault(questionId, new ExamPaperQuestion());
            item.setQuestionId(questionId);
            item.setSortOrder(index++);
            item.setScore(item.getScore() == null || item.getScore() <= 0 ? 10 : item.getScore());
            item.setGroupName(defaultGroup(item));
            questions.add(item);
        }
        persist(paper, questions);
        return loadPaper(paper.getId());
    }

    @Transactional
    public ExamPaper updatePaper(Long paperId, Map<String, Object> body, Long userId, String userName) {
        ExamPaper paper = examMapper.findPaperById(paperId);
        if (paper == null) throw new IllegalArgumentException("试卷不存在");
        List<Long> questionIds = longList(body.get("questionIds"));
        if (questionIds.isEmpty()) throw new IllegalArgumentException("请至少选择一道题目");
        paper.setTitle(nullToDefault((String) body.get("title"), paper.getTitle()));
        paper.setDescription(body.get("description") == null ? paper.getDescription() : String.valueOf(body.get("description")));
        paper.setVisibility(nullToDefault((String) body.get("visibility"), paper.getVisibility()));
        paper.setStatus(nullToDefault((String) body.get("status"), paper.getStatus()));
        paper.setQuestionCount(questionIds.size());
        paper.setTotalScore(intValue(body.get("totalScore"), paper.getTotalScore()));
        paper.setTimeLimitMinutes(Math.min(Math.max(intValue(body.get("timeLimitMinutes"), paper.getTimeLimitMinutes()), 5), 300));
        paper.setKnowledgePoints(String.join(",", stringList(body.get("knowledgePoints"))));
        examMapper.updatePaper(paper);
        examMapper.deletePaperQuestions(paperId);

        Map<Long, ExamPaperQuestion> info = loadQuestionInfo(questionIds);
        int index = 0;
        for (Long questionId : questionIds) {
            ExamPaperQuestion item = info.getOrDefault(questionId, new ExamPaperQuestion());
            item.setPaperId(paperId);
            item.setQuestionId(questionId);
            item.setSortOrder(index++);
            item.setScore(item.getScore() == null || item.getScore() <= 0 ? 10 : item.getScore());
            if (item.getGroupName() == null) item.setGroupName(defaultGroup(item));
            examMapper.insertPaperQuestion(item);
        }
        return loadPaper(paperId);
    }

    private Map<Long, ExamPaperQuestion> loadQuestionInfo(List<Long> ids) {
        Map<Long, ExamPaperQuestion> result = new HashMap<>();
        if (ids == null || ids.isEmpty()) return result;
        List<Long> distinct = ids.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (distinct.isEmpty()) return result;
        for (ExamPaperQuestion question : examMapper.findQuestionsByIds(distinct)) {
            result.put(question.getQuestionId(), question);
        }
        return result;
    }

    private void persist(ExamPaper paper, List<ExamPaperQuestion> questions) {
        if (paper.getId() == null) examMapper.insertPaper(paper);
        else examMapper.updatePaper(paper);
        int count = questions.size();
        int totalScore = paper.getTotalScore() == null || paper.getTotalScore() <= 0 ? 100 : paper.getTotalScore();
        int baseScore = Math.max(1, totalScore / Math.max(count, 1));
        int index = 0;
        for (ExamPaperQuestion question : questions) {
            question.setPaperId(paper.getId());
            question.setSortOrder(index);
            question.setScore(index == count - 1 ? totalScore - baseScore * (count - 1) : baseScore);
            if (question.getGroupName() == null) question.setGroupName("综合");
            examMapper.insertPaperQuestion(question);
            index++;
        }
    }

    public void updateStatus(Long paperId, String status) {
        if (!Set.of("DRAFT", "PUBLISHED", "ARCHIVED").contains(status)) {
            throw new IllegalArgumentException("试卷状态无效");
        }
        if (examMapper.updatePaperStatus(paperId, status) != 1) throw new IllegalArgumentException("试卷不存在");
    }

    @Transactional
    public void deletePaper(Long paperId) {
        examMapper.deleteRecordsByPaper(paperId);
        examMapper.deletePaperQuestions(paperId);
        examMapper.deletePaper(paperId);
    }

    public Map<String, Object> adminPapers(String keyword, String source, String status, String visibility,
                                           int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 50);
        List<ExamPaper> list = examMapper.findPapers(keyword, source, status, visibility,
                (safePage - 1) * safeSize, safeSize);
        int total = examMapper.countPapers(keyword, source, status, visibility);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("page", safePage);
        result.put("pageSize", safeSize);
        return result;
    }

    public ExamPaper loadPaper(Long paperId) {
        ExamPaper paper = examMapper.findPaperById(paperId);
        if (paper == null) throw new IllegalArgumentException("试卷不存在");
        paper.setQuestions(examMapper.findQuestionsByPaper(paperId));
        return paper;
    }

    // ==================== 用户考试 ====================

    public List<ExamPaper> userPapers(Long userId) {
        return examMapper.findUserPapers(userId);
    }

    public ExamPaper userPaperDetail(Long paperId, Long userId) {
        ExamPaper paper = loadPaper(paperId);
        boolean visible = "PUBLISHED".equals(paper.getStatus())
                && ("PUBLIC".equals(paper.getVisibility()) || (userId != null && userId.equals(paper.getCreatedBy())));
        if (!visible) throw new IllegalArgumentException("试卷不存在或未发布");
        // 作答前不下发参考答案
        paper.getQuestions().forEach(question -> question.setSolution(null));
        return paper;
    }

    public Map<String, Object> startExam(Long paperId, Long userId) {
        ExamPaper paper = userPaperDetail(paperId, userId);
        ExamRecord record = new ExamRecord();
        record.setPaperId(paperId);
        record.setUserId(userId);
        record.setTotalCount(paper.getQuestions().size());
        examMapper.insertRecord(record);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recordId", record.getId());
        result.put("paper", paper);
        return result;
    }

    public Map<String, Object> submitExam(Long recordId, Long userId, Map<String, Object> answers, int durationSeconds) {
        ExamRecord record = examMapper.findRecordById(recordId);
        if (record == null || !record.getUserId().equals(userId)) throw new IllegalArgumentException("考试记录不存在");
        if ("SUBMITTED".equals(record.getStatus())) throw new IllegalArgumentException("该场考试已提交");
        Map<String, Object> normalized = new LinkedHashMap<>();
        int answered = 0;
        if (answers != null) {
            // 只接受属于本试卷的题目作答，避免脏数据
            Set<String> validIds = examMapper.findQuestionsByPaper(record.getPaperId()).stream()
                    .map(q -> String.valueOf(q.getQuestionId())).collect(Collectors.toSet());
            for (Map.Entry<String, Object> entry : answers.entrySet()) {
                if (!validIds.contains(entry.getKey())) continue;
                String value = entry.getValue() == null ? "" : String.valueOf(entry.getValue()).trim();
                if (!value.isEmpty()) {
                    normalized.put(entry.getKey(), value.length() > 10000 ? value.substring(0, 10000) : value);
                    answered++;
                }
            }
        }
        try {
            record.setAnswersJson(objectMapper.writeValueAsString(normalized));
        } catch (Exception e) {
            record.setAnswersJson("{}");
        }
        record.setAnsweredCount(answered);
        record.setDurationSeconds(Math.max(durationSeconds, 0));
        examMapper.submitRecord(record);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recordId", recordId);
        result.put("answeredCount", answered);
        result.put("totalCount", record.getTotalCount());
        result.put("durationSeconds", record.getDurationSeconds());
        return result;
    }

    public Map<String, Object> myRecords(Long userId) {
        List<ExamRecord> records = examMapper.findUserRecords(userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("list", records);
        result.put("total", records.size());
        return result;
    }

    public Map<String, Object> recordDetail(Long recordId, Long userId, boolean admin) {
        ExamRecord record = examMapper.findRecordById(recordId);
        if (record == null) throw new IllegalArgumentException("考试记录不存在");
        if (!admin && !record.getUserId().equals(userId)) throw new IllegalArgumentException("无权查看该考试记录");
        ExamPaper paper = loadPaper(record.getPaperId());
        if (!admin && !"SUBMITTED".equals(record.getStatus())) {
            paper.getQuestions().forEach(question -> question.setSolution(null));
        }
        Map<String, Object> answers = new LinkedHashMap<>();
        if (record.getAnswersJson() != null && !record.getAnswersJson().isBlank()) {
            try {
                answers = objectMapper.readValue(record.getAnswersJson(), new TypeReference<Map<String, Object>>() {});
            } catch (Exception ignored) { /* 忽略损坏的答案数据 */ }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("record", record);
        result.put("paper", paper);
        result.put("answers", answers);
        return result;
    }

    public Map<String, Object> adminRecords(Long paperId, Long userId, String keyword, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 50);
        List<ExamRecord> list = examMapper.findRecords(paperId, userId, keyword,
                (safePage - 1) * safeSize, safeSize);
        int total = examMapper.countRecords(paperId, userId, keyword);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("page", safePage);
        result.put("pageSize", safeSize);
        return result;
    }

    // ==================== AI 调用 ====================

    private String callAi(ChatRequest request) {
        HttpURLConnection connection = null;
        try {
            connection = aiChatService.chat(request, false, AI_READ_TIMEOUT_MILLIS);
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
            String response = stream == null ? "" : new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .lines().collect(Collectors.joining());
            if (code < 200 || code >= 300) throw new IllegalStateException("AI 服务调用失败");
            JsonNode root = objectMapper.readTree(response);
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) throw new IllegalStateException("AI 未返回内容");
            return content;
        } catch (Exception e) {
            throw new IllegalStateException("AI 服务暂时不可用：" + e.getMessage());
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

    private int intValue(Object value, int defaultValue) {
        if (value == null) return defaultValue;
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private List<String> stringList(Object value) {
        List<String> result = new ArrayList<>();
        if (value == null) return result;
        if (value instanceof Collection) {
            for (Object item : (Collection<?>) value) {
                if (item == null) continue;
                String text = String.valueOf(item).trim();
                if (!text.isEmpty() && !result.contains(text)) result.add(text);
            }
        } else {
            for (String item : String.valueOf(value).split(",")) {
                String text = item.trim();
                if (!text.isEmpty() && !result.contains(text)) result.add(text);
            }
        }
        return result;
    }

    private List<Long> longList(Object value) {
        List<Long> result = new ArrayList<>();
        if (value == null) return result;
        if (value instanceof Collection) {
            for (Object item : (Collection<?>) value) {
                if (item == null) continue;
                try {
                    result.add(Long.valueOf(String.valueOf(item)));
                } catch (NumberFormatException ignored) { /* 跳过非法 ID */ }
            }
        }
        return result;
    }

    private String nullToDefault(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }
}
