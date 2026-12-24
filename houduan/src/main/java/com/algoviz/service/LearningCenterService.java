package com.algoviz.service;

import com.algoviz.commerce.service.CoinAccountService;
import com.algoviz.commerce.service.EntitlementService;
import com.algoviz.dto.ChatRequest;
import com.algoviz.entity.AlgorithmExamQuestion;
import com.algoviz.entity.AlgorithmExamRecord;
import com.algoviz.entity.LearningCourse;
import com.algoviz.entity.LearningCourseChapter;
import com.algoviz.entity.LearningPath;
import com.algoviz.entity.LearningPathProblem;
import com.algoviz.entity.LearningVideo;
import com.algoviz.entity.Submission;
import com.algoviz.mapper.AlgorithmExamMapper;
import com.algoviz.mapper.LearningCourseMapper;
import com.algoviz.mapper.LearningPathMapper;
import com.algoviz.mapper.LearningVideoMapper;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 学习中心：系统化学习计划、LeetBook 式专栏、视频课程、模拟面试复盘。
 */
@Slf4j
@Service
public class LearningCenterService {

    private static final int AI_READ_TIMEOUT_MILLIS = 120_000;
    private static final int MAX_CODE_LENGTH = 4000;

    @Autowired
    private LearningPathMapper pathMapper;
    @Autowired
    private LearningCourseMapper courseMapper;
    @Autowired
    private LearningVideoMapper videoMapper;
    @Autowired
    private GrowthPlanService growthPlanService;
    @Autowired
    private UserExpService userExpService;
    @Autowired
    private AlgorithmExamMapper algorithmExamMapper;
    @Autowired
    private AIChatService aiChatService;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private EntitlementService entitlementService;
    @Autowired
    private CoinAccountService coinAccountService;

    // ==================== 学习概览 ====================

    public Map<String, Object> overview() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pathCount", pathMapper.countPublishedPaths());
        result.put("courseCount", courseMapper.countPublishedCourses());
        result.put("videoCount", videoMapper.countPublishedVideos());
        result.put("paths", limit(pathMapper.findPublishedPaths(null, null), 6));
        result.put("courses", limit(courseMapper.findPublishedCourses(null, null, null), 6));
        result.put("videos", limit(videoMapper.findPublishedVideos(null, null), 6));
        return result;
    }

    public Map<String, Object> dashboard(Long userId) {
        entitlementService.requireVip(userId, "会员学习仪表盘");
        Map<String, Object> growth = growthPlanService.getDashboard(userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("paths", pathMapper.findUserPathSummaries(userId));
        result.put("courses", courseMapper.findUserSubscriptions(userId));
        result.put("dailyProblem", growth.get("dailyProblem"));
        result.put("activePlan", growth.get("activePlan"));
        result.put("checkin", growth.get("stats"));
        try {
            result.put("exp", userExpService.profile(userId));
        } catch (Exception e) {
            log.warn("学习中心读取经验等级失败: userId={}, message={}", userId, e.getMessage());
            result.put("exp", null);
        }
        result.put("recommendedVideos", limit(videoMapper.findPublishedVideos(null, null), 3));
        result.put("recommendedCourses", limit(courseMapper.findPublishedCourses(null, null, null), 3));
        return result;
    }

    // ==================== 学习计划 ====================

    public List<Map<String, Object>> listPaths(String level, String keyword) {
        return pathMapper.findPublishedPaths(level, keyword);
    }

    public Map<String, Object> pathDetail(Long pathId, Long userId) {
        Map<String, Object> path = pathMapper.findPublishedPath(pathId);
        if (path == null) throw new IllegalArgumentException("学习计划不存在或已下线");
        if (!entitlementService.hasPathAccess(userId, pathId)) {
            Map<String, Object> locked = new LinkedHashMap<>();
            locked.put("path", path);
            locked.put("problems", Collections.emptyList());
            locked.put("locked", true);
            locked.put("enrolled", false);
            locked.put("solvedCount", 0);
            locked.put("totalCount", path.get("problemCount"));
            return locked;
        }
        List<Map<String, Object>> problems = pathMapper.findPathProblems(pathId);
        Map<Long, String> progress = new LinkedHashMap<>();
        if (userId != null) {
            for (Map<String, Object> row : pathMapper.findUserProgress(userId, pathId)) {
                progress.put(toLong(row.get("problemId")), Objects.toString(row.get("status"), "PENDING"));
            }
        }
        for (Map<String, Object> problem : problems) {
            problem.put("status", progress.getOrDefault(toLong(problem.get("problemId")), "PENDING"));
        }
        int solved = (int) problems.stream().filter(p -> "AC".equals(p.get("status"))).count();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("path", path);
        result.put("problems", problems);
        result.put("enrolled", userId != null && pathMapper.countUserEnrollment(userId, pathId) > 0);
        result.put("solvedCount", solved);
        result.put("totalCount", problems.size());
        return result;
    }

    @Transactional
    public Map<String, Object> startPath(Long userId, Long pathId) {
        if (pathMapper.findPublishedPath(pathId) == null) {
            throw new IllegalArgumentException("学习计划不存在或已下线");
        }
        entitlementService.requirePathAccess(userId, pathId);
        pathMapper.enrollPath(userId, pathId);
        pathMapper.refreshSubscriberCount(pathId);
        return pathDetail(pathId, userId);
    }

    /** 用户 AC 后同步学习计划进度（由提交判题链路调用） */
    public void markAccepted(Long userId, Long problemId) {
        if (userId == null || problemId == null) return;
        try {
            pathMapper.markAccepted(userId, problemId);
        } catch (Exception e) {
            log.warn("学习计划进度更新失败: userId={}, problemId={}, message={}", userId, problemId, e.getMessage());
        }
    }

    // ==================== LeetBook 专栏 ====================

    public List<Map<String, Object>> listCourses(String category, String level, String keyword) {
        return courseMapper.findPublishedCourses(category, level, keyword);
    }

    public Map<String, Object> courseDetail(Long courseId, Long userId) {
        Map<String, Object> course = courseMapper.findPublishedCourse(courseId);
        if (course == null) throw new IllegalArgumentException("专栏不存在或已下线");
        boolean subscribed = userId != null && courseMapper.findSubscription(courseId, userId) != null;
        boolean courseFree = toInt(course.get("isFree")) == 1;
        List<Map<String, Object>> chapters = courseMapper.findChapters(courseId);
        for (Map<String, Object> chapter : chapters) {
            boolean unlocked = courseFree || subscribed || toInt(chapter.get("isFree")) == 1;
            chapter.put("locked", !unlocked);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("course", course);
        result.put("chapters", chapters);
        result.put("subscribed", subscribed);
        return result;
    }

    @Transactional
    public Map<String, Object> subscribeCourse(Long userId, Long courseId) {
        Map<String, Object> course = courseMapper.findPublishedCourse(courseId);
        if (course == null) throw new IllegalArgumentException("专栏不存在或已下线");
        if (courseMapper.findSubscription(courseId, userId) != null) {
            return courseDetail(courseId, userId);
        }
        int price = toInt(course.get("priceCoin"));
        boolean free = toInt(course.get("isFree")) == 1;
        if (!free && price > 0) {
            coinAccountService.deduct(userId, "COURSE_SUBSCRIBE", String.valueOf(courseId), price,
                    "订阅专栏#" + courseId);
        }
        courseMapper.insertSubscription(courseId, userId);
        courseMapper.incrementSubscriber(courseId);
        return courseDetail(courseId, userId);
    }

    public Map<String, Object> chapterContent(Long userId, Long courseId, Long chapterId) {
        Map<String, Object> course = courseMapper.findPublishedCourse(courseId);
        if (course == null) throw new IllegalArgumentException("专栏不存在或已下线");
        LearningCourseChapter chapter = courseMapper.findChapterById(chapterId);
        if (chapter == null || !Objects.equals(chapter.getCourseId(), courseId)) {
            throw new IllegalArgumentException("章节不存在");
        }
        boolean subscribed = userId != null && courseMapper.findSubscription(courseId, userId) != null;
        boolean unlocked = toInt(course.get("isFree")) == 1 || subscribed || toInt(chapter.getIsFree()) == 1;
        if (!unlocked) throw new IllegalStateException("订阅专栏后可阅读该章节");
        if (userId != null) courseMapper.updateLastChapter(courseId, userId, chapterId);
        courseMapper.incrementCourseView(courseId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", chapter.getId());
        result.put("courseId", chapter.getCourseId());
        result.put("chapterNo", chapter.getChapterNo());
        result.put("title", chapter.getTitle());
        result.put("content", chapter.getContent());
        result.put("isFree", chapter.getIsFree());
        return result;
    }

    // ==================== 视频课程 ====================

    public List<Map<String, Object>> listVideos(String category, String level) {
        return videoMapper.findPublishedVideos(category, level);
    }

    public Map<String, Object> videoDetail(Long id) {
        for (Map<String, Object> video : videoMapper.findPublishedVideos(null, null)) {
            if (Objects.equals(toLong(video.get("id")), id)) {
                videoMapper.incrementView(id);
                return video;
            }
        }
        throw new IllegalArgumentException("视频不存在或已下线");
    }

    // ==================== 模拟面试复盘 ====================

    public Map<String, Object> reviewMockInterview(Long userId, Long recordId) {
        entitlementService.requireVip(userId, "AI 模拟面试复盘");
        AlgorithmExamRecord record = algorithmExamMapper.findRecordById(recordId);
        if (record == null) throw new IllegalArgumentException("考试记录不存在");
        if (!Objects.equals(record.getUserId(), userId)) throw new IllegalStateException("无权查看该考试记录");
        if (!"SUBMITTED".equals(record.getStatus())) throw new IllegalStateException("请先交卷后再生成面试复盘");

        List<AlgorithmExamQuestion> questions = algorithmExamMapper.findQuestionsByPaper(record.getPaperId());
        List<Submission> submissions = algorithmExamMapper.findSubmissionsByRecord(recordId);
        Map<Long, List<Submission>> byProblem = submissions.stream()
                .collect(Collectors.groupingBy(Submission::getProblemId));

        StringBuilder facts = new StringBuilder();
        facts.append("试卷：").append(Objects.toString(record.getPaperTitle(), "模拟面试")).append('\n');
        facts.append("总题数：").append(record.getTotalCount()).append("，通过题数：").append(record.getAcceptedCount())
                .append("，得分：").append(record.getScore()).append('\n');
        if (record.getDurationSeconds() != null) {
            facts.append("用时：").append(record.getDurationSeconds() / 60).append(" 分钟\n");
        }
        for (AlgorithmExamQuestion question : questions) {
            List<Submission> list = byProblem.getOrDefault(question.getProblemId(), Collections.emptyList());
            String best = list.stream().anyMatch(s -> "AC".equals(s.getStatus())) ? "通过"
                    : (list.isEmpty() ? "未提交" : "未通过");
            facts.append("- ").append(Objects.toString(question.getTitle(), "题目" + question.getProblemId()))
                    .append("（").append(Objects.toString(question.getDifficulty(), "medium")).append("）")
                    .append("：").append(best).append("，提交 ").append(list.size()).append(" 次\n");
            list.stream().filter(s -> s.getCode() != null && !s.getCode().isBlank())
                    .reduce((a, b) -> b)
                    .ifPresent(s -> facts.append("  最后提交代码：\n```").append(Objects.toString(s.getLanguage(), "java"))
                            .append('\n').append(truncate(s.getCode(), MAX_CODE_LENGTH)).append("\n```\n"));
        }

        String content;
        try {
            content = callAi(new ChatRequest(Arrays.asList(
                    new ChatRequest.Message("system",
                            "你是资深算法面试官。请根据候选人的模拟面试作答记录给出复盘点评："
                                    + "先用一句话给出整体评价，再按题目指出思路与实现问题，最后给出 3 条可执行的提升建议。"
                                    + "只做点评与引导，不要输出完整可提交的答案代码。使用简体中文。"),
                    new ChatRequest.Message("user", facts.toString()))));
        } catch (Exception e) {
            log.warn("模拟面试复盘 AI 生成失败: recordId={}, message={}", recordId, e.getMessage());
            content = "本次模拟面试共 " + record.getTotalCount() + " 题，通过 " + record.getAcceptedCount()
                    + " 题，得分 " + record.getScore() + "。建议先复盘未通过的题目，再做一次同类难度的模拟面试。";
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recordId", recordId);
        result.put("content", content);
        result.put("score", record.getScore());
        result.put("acceptedCount", record.getAcceptedCount());
        result.put("totalCount", record.getTotalCount());
        return result;
    }

    // ==================== 后台：学习计划 ====================

    public List<Map<String, Object>> adminPaths(String status, String keyword) {
        return pathMapper.findAdminPaths(status, keyword);
    }

    public List<Map<String, Object>> adminPathProblems(Long pathId) {
        return pathMapper.findAdminPathProblems(pathId);
    }

    @Transactional
    public LearningPath savePath(LearningPath path, boolean create) {
        if (path.getTitle() == null || path.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("计划名称不能为空");
        }
        path.setTitle(path.getTitle().trim());
        if (path.getLevel() == null || path.getLevel().isBlank()) path.setLevel("BEGINNER");
        if (path.getStatus() == null || path.getStatus().isBlank()) path.setStatus("PUBLISHED");
        if (path.getEstimatedDays() == null || path.getEstimatedDays() <= 0) path.setEstimatedDays(30);
        if (path.getSortOrder() == null) path.setSortOrder(0);
        if (create) {
            if (path.getProblemCount() == null) path.setProblemCount(0);
            pathMapper.insertPath(path);
        } else {
            pathMapper.updatePath(path);
        }
        return path;
    }

    @Transactional
    public void deletePath(Long pathId) {
        pathMapper.deletePath(pathId);
        pathMapper.deletePathProblems(pathId);
        pathMapper.deletePathProgress(pathId);
    }

    @Transactional
    public Map<String, Object> savePathProblems(Long pathId, List<Map<String, Object>> problems) {
        pathMapper.deletePathProblems(pathId);
        int index = 0;
        for (Map<String, Object> item : problems == null ? Collections.<Map<String, Object>>emptyList() : problems) {
            Long problemId = toLong(item.get("problemId"));
            if (problemId == null) continue;
            LearningPathProblem row = new LearningPathProblem();
            row.setPathId(pathId);
            row.setProblemId(problemId);
            row.setStage(item.get("stage") == null ? null : Objects.toString(item.get("stage")).trim());
            row.setSortOrder(item.get("sortOrder") == null ? ++index : toInt(item.get("sortOrder")));
            pathMapper.insertPathProblem(row);
            if (item.get("sortOrder") != null) index = Math.max(index, row.getSortOrder());
        }
        pathMapper.refreshProblemCount(pathId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("problems", pathMapper.findAdminPathProblems(pathId));
        return result;
    }

    // ==================== 后台：专栏课程 ====================

    public List<Map<String, Object>> adminCourses(String status, String keyword) {
        return courseMapper.findAdminCourses(status, keyword);
    }

    public List<Map<String, Object>> adminChapters(Long courseId) {
        return courseMapper.findChapters(courseId);
    }

    public LearningCourseChapter adminChapter(Long chapterId) {
        LearningCourseChapter chapter = courseMapper.findChapterById(chapterId);
        if (chapter == null) throw new IllegalArgumentException("章节不存在");
        return chapter;
    }

    @Transactional
    public LearningCourse saveCourse(LearningCourse course, boolean create) {
        if (course.getTitle() == null || course.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("专栏名称不能为空");
        }
        course.setTitle(course.getTitle().trim());
        if (course.getLevel() == null || course.getLevel().isBlank()) course.setLevel("BEGINNER");
        if (course.getStatus() == null || course.getStatus().isBlank()) course.setStatus("PUBLISHED");
        if (course.getIsFree() == null) course.setIsFree(1);
        if (course.getPriceCoin() == null) course.setPriceCoin(0);
        if (course.getSortOrder() == null) course.setSortOrder(0);
        if (create) {
            if (course.getChapterCount() == null) course.setChapterCount(0);
            courseMapper.insertCourse(course);
        } else {
            courseMapper.updateCourse(course);
        }
        return course;
    }

    @Transactional
    public void deleteCourse(Long courseId) {
        courseMapper.deleteCourse(courseId);
        courseMapper.deleteChapters(courseId);
        courseMapper.deleteSubscriptions(courseId);
    }

    @Transactional
    public LearningCourseChapter saveChapter(Long courseId, LearningCourseChapter chapter, boolean create) {
        if (chapter.getTitle() == null || chapter.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("章节标题不能为空");
        }
        chapter.setCourseId(courseId);
        chapter.setTitle(chapter.getTitle().trim());
        if (chapter.getChapterNo() == null || chapter.getChapterNo() <= 0) {
            chapter.setChapterNo(courseMapper.findChapters(courseId).size() + 1);
        }
        if (chapter.getIsFree() == null) chapter.setIsFree(0);
        if (chapter.getSortOrder() == null) chapter.setSortOrder(chapter.getChapterNo());
        if (create) {
            courseMapper.insertChapter(chapter);
        } else {
            courseMapper.updateChapter(chapter);
        }
        courseMapper.refreshChapterCount(courseId);
        return chapter;
    }

    @Transactional
    public void deleteChapter(Long courseId, Long chapterId) {
        courseMapper.deleteChapter(chapterId);
        courseMapper.refreshChapterCount(courseId);
    }

    // ==================== 后台：视频课程 ====================

    public List<Map<String, Object>> adminVideos(String status, String keyword) {
        return videoMapper.findAdminVideos(status, keyword);
    }

    @Transactional
    public LearningVideo saveVideo(LearningVideo video, boolean create) {
        if (video.getTitle() == null || video.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("视频标题不能为空");
        }
        if (video.getVideoUrl() == null || video.getVideoUrl().trim().isEmpty()) {
            throw new IllegalArgumentException("视频地址不能为空");
        }
        video.setTitle(video.getTitle().trim());
        video.setVideoUrl(video.getVideoUrl().trim());
        if (video.getLevel() == null || video.getLevel().isBlank()) video.setLevel("BEGINNER");
        if (video.getStatus() == null || video.getStatus().isBlank()) video.setStatus("PUBLISHED");
        if (video.getDurationMinutes() == null) video.setDurationMinutes(0);
        if (video.getSortOrder() == null) video.setSortOrder(0);
        if (create) {
            videoMapper.insertVideo(video);
        } else {
            videoMapper.updateVideo(video);
        }
        return video;
    }

    @Transactional
    public void deleteVideo(Long id) {
        videoMapper.deleteVideo(id);
    }

    // ==================== 工具 ====================

    private <T> List<T> limit(List<T> list, int size) {
        if (list == null) return Collections.emptyList();
        return list.size() <= size ? list : new ArrayList<>(list.subList(0, size));
    }

    private Long toLong(Object value) {
        if (value == null) return null;
        if (value instanceof Number number) return number.longValue();
        try {
            return Long.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private int toInt(Object value) {
        if (value == null) return 0;
        if (value instanceof Number number) return number.intValue();
        if (value instanceof Boolean bool) return bool ? 1 : 0;
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String truncate(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max) + "\n...(已截断)";
    }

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
}
