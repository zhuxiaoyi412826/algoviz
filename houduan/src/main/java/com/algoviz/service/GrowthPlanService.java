package com.algoviz.service;

import com.algoviz.commerce.service.CoinAccountService;
import com.algoviz.dto.ChatRequest;
import com.algoviz.dto.GrowthPlanRequest;
import com.algoviz.entity.*;
import com.algoviz.mapper.DailyProblemMapper;
import com.algoviz.mapper.GrowthCheckinMakeupMapper;
import com.algoviz.mapper.GrowthPlanMapper;
import com.algoviz.mapper.OJProblemMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class GrowthPlanService {

    private static final int MAX_DURATION_DAYS = 90;
    private static final int MAX_DAILY_PROBLEMS = 5;
    /** AI 生成多日计划时的读取超时：模型需要输出阶段与题目顺序，耗时明显高于普通问答 */
    private static final int AI_DRAFT_READ_TIMEOUT_MILLIS = 180_000;

    @Autowired
    private GrowthPlanMapper growthPlanMapper;
    @Autowired
    private DailyProblemMapper dailyProblemMapper;
    @Autowired
    private GrowthCheckinMakeupMapper makeupMapper;
    @Autowired
    private UserMessageService userMessageService;
    @Autowired
    private OJProblemMapper problemMapper;
    @Autowired
    private AIChatService aiChatService;
    @Autowired
    private EmailService emailService;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private TransactionTemplate transactionTemplate;
    @Autowired
    private UserExpService userExpService;
    @Autowired
    private CoinAccountService coinAccountService;

    @Transactional
    public GrowthPlan createCustomDraft(Long userId, GrowthPlanRequest request) {
        GrowthPlan plan = preparePlan(userId, request, false);
        saveDraft(plan);
        return loadPlan(plan.getId(), userId);
    }

    public GrowthPlan createAiDraft(Long userId, GrowthPlanRequest request) throws Exception {
        if (request == null || request.getGoal() == null || request.getGoal().isBlank()) {
            throw new IllegalArgumentException("请先填写学习目标，或通过 AI 问答明确目标");
        }
        List<OJProblem> activeProblems = problemMapper.getProblemsByStatus("ACTIVE");
        if (activeProblems.isEmpty()) {
            throw new IllegalArgumentException("题库中暂无已上线题目，无法生成成长计划");
        }
        int duration = valueOrDefault(request.getDurationDays(), 7);
        int dailyCount = valueOrDefault(request.getDailyProblemCount(), 1);
        int dailyMinutes = valueOrDefault(request.getDailyLearningMinutes(), 30);
        validateBasic(request.getTitle(), request.getGoal(), duration, dailyCount, dailyMinutes);

        List<Map<String, Object>> candidates = activeProblems.stream().limit(150).map(p -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", p.getId());
            item.put("problemNo", p.getProblemNo());
            item.put("title", p.getTitle());
            item.put("difficulty", p.getDifficulty());
            item.put("tags", p.getTags());
            return item;
        }).collect(Collectors.toList());

        StringBuilder prompt = new StringBuilder();
        prompt.append("请根据用户目标设计算法学习成长计划，只输出一个 JSON 对象，不要输出 Markdown。\n")
                .append("JSON 格式：{\"title\":\"计划标题\",\"phases\":[{\"startDay\":1,\"endDay\":7,\"title\":\"阶段标题\",\"learningContent\":\"每日学习内容\"}],\"problemIds\":[1,2]}。\n")
                .append("要求：phases 覆盖全部 ").append(duration).append(" 天；problemIds 恰好按学习顺序给出 ")
                .append(duration * dailyCount).append(" 个题目 ID，题目只能来自候选列表，不得编造 ID。\n")
                .append("用户目标：").append(nullToEmpty(request.getGoal())).append('\n')
                .append("周期：").append(duration).append(" 天；每日题量：").append(dailyCount)
                .append("；每日学习分钟：").append(dailyMinutes).append("。\n");
        if (request.getMessages() != null && !request.getMessages().isEmpty()) {
            prompt.append("用户与助手的补充问答：\n");
            request.getMessages().stream().skip(Math.max(0, request.getMessages().size() - 12)).forEach(m ->
                    prompt.append(m.getRole()).append("：").append(m.getContent()).append('\n'));
        }
        prompt.append("候选题目：").append(objectMapper.writeValueAsString(candidates));

        ChatRequest aiRequest = new ChatRequest(Arrays.asList(
                new ChatRequest.Message("system", "你是算法学习规划师。必须遵守用户给出的 JSON 结构和题库 ID 约束。"),
                new ChatRequest.Message("user", prompt.toString())));
        HttpURLConnection connection = null;
        try {
            // 多日计划属于长文本生成，需要比常规问答更长的等待时间，否则会触发 Read timed out
            connection = aiChatService.chat(aiRequest, false, AI_DRAFT_READ_TIMEOUT_MILLIS);
            String response = readResponse(connection);
            if (connection.getResponseCode() < 200 || connection.getResponseCode() >= 300) {
                throw new IllegalStateException("AI 服务调用失败，请稍后重试或改用自定义计划");
            }
            JsonNode root = objectMapper.readTree(response);
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) {
                throw new IllegalStateException("AI 未返回计划内容，请重试");
            }
            GrowthPlanRequest generated = objectMapper.readValue(extractJson(content), GrowthPlanRequest.class);
            generated.setGoal(request.getGoal());
            generated.setStartDate(request.getStartDate());
            generated.setDurationDays(duration);
            generated.setDailyProblemCount(dailyCount);
            generated.setDailyLearningMinutes(dailyMinutes);
            generated.setDays(null);
            generated.setSource("AI");
            if (generated.getTitle() == null || generated.getTitle().isBlank()) {
                generated.setTitle(request.getTitle());
            }
            GrowthPlan plan = preparePlan(userId, generated, true);
            return transactionTemplate.execute(status -> {
                saveDraft(plan);
                return loadPlan(plan.getId(), plan.getUserId());
            });
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    @Transactional
    public GrowthPlan updateDraft(Long userId, Long planId, GrowthPlanRequest request) {
        GrowthPlan existing = growthPlanMapper.findPlanById(planId);
        if (existing == null || !userId.equals(existing.getUserId())) {
            throw new IllegalArgumentException("计划不存在");
        }
        if (!"DRAFT".equals(existing.getStatus())) {
            throw new IllegalArgumentException("仅草稿计划可以编辑，已启用计划请先生成调整草稿");
        }
        request.setSource(existing.getSource());
        GrowthPlan plan = preparePlan(userId, request, "AI".equals(existing.getSource()));
        plan.setId(planId);
        growthPlanMapper.deleteDayProblems(planId);
        growthPlanMapper.deleteDays(planId);
        if (growthPlanMapper.updateDraft(plan) != 1) {
            throw new IllegalArgumentException("计划保存失败，请刷新后重试");
        }
        insertDays(plan);
        return loadPlan(planId, userId);
    }

    @Transactional
    public GrowthPlan activate(Long userId, Long planId) {
        GrowthPlan plan = loadPlan(planId, userId);
        if (!"DRAFT".equals(plan.getStatus())) {
            throw new IllegalArgumentException("只有草稿计划可以启用");
        }
        if (plan.getDays().isEmpty()) {
            throw new IllegalArgumentException("计划没有每日任务，无法启用");
        }
        growthPlanMapper.archiveActivePlans(userId);
        if (growthPlanMapper.activateDraft(planId, userId) != 1) {
            throw new IllegalArgumentException("计划启用失败，请刷新后重试");
        }
        return loadPlan(planId, userId);
    }

    public void archive(Long userId, Long planId) {
        if (growthPlanMapper.archivePlan(planId, userId) != 1) {
            throw new IllegalArgumentException("计划不存在或已归档");
        }
    }

    public GrowthPlan getPlan(Long userId, Long planId) {
        return loadPlan(planId, userId);
    }

    public List<GrowthPlan> getPlans(Long userId, String status) {
        if (status != null && !status.isBlank() &&
                !Set.of("DRAFT", "ACTIVE", "COMPLETED", "ARCHIVED").contains(status.toUpperCase())) {
            throw new IllegalArgumentException("计划状态无效");
        }
        return growthPlanMapper.findPlans(userId, status == null ? null : status.toUpperCase()).stream()
                .map(p -> loadPlan(p.getId(), userId)).collect(Collectors.toList());
    }

    public Map<String, Object> getDashboard(Long userId) {
        GrowthPlan active = growthPlanMapper.findActivePlan(userId);
        GrowthPlan draft = growthPlanMapper.findLatestDraft(userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("activePlan", active == null ? null : loadPlan(active.getId(), userId));
        result.put("draftPlan", draft == null ? null : loadPlan(draft.getId(), userId));
        result.put("dailyProblem", getDailyProblem(userId, LocalDate.now()));
        result.put("settings", getSettings(userId));
        result.put("stats", getCheckinStats(userId));
        result.put("reminders", getReminders(userId));
        return result;
    }

    public Map<String, Object> getDailyProblem(Long userId, LocalDate date) {
        DailySelection selection = selectDailyProblem(userId, date);
        return dailySelectionToMap(selection, userId, date);
    }

    public Map<String, Object> getPublicDailyProblem(LocalDate date) {
        DailySelection selection = selectPlatformProblem(date);
        return dailySelectionToMap(selection, null, date);
    }

    @Transactional
    public void recordAccepted(Long userId, Long problemId) {
        if (userId == null || problemId == null) return;
        LocalDate today = LocalDate.now();
        DailySelection daily = selectDailyProblem(userId, today);
        List<Long> affectedDays = growthPlanMapper.findPendingDayIds(userId, problemId);
        growthPlanMapper.markAccepted(userId, problemId);
        for (Long dayId : affectedDays) {
            growthPlanMapper.completeDayIfFinished(dayId);
        }
        growthPlanMapper.completePlanIfFinished(userId);

        if (daily.problem != null && problemId.equals(daily.problem.getId())) {
            if (dailyProblemMapper.checkin(userId, today, problemId) > 0) {
                grantCheckinExp(userId, today, false);
            }
        }
    }

    /** 打卡经验：基础经验 + 连续打卡里程碑奖励，失败不影响打卡本身 */
    private void grantCheckinExp(Long userId, LocalDate date, boolean makeup) {
        try {
            Map<String, Object> stats = getCheckinStats(userId);
            int streak = stats.get("currentStreak") == null ? 0 : ((Number) stats.get("currentStreak")).intValue();
            userExpService.grantCheckinReward(userId, date, streak, makeup);
        } catch (Exception e) {
            log.warn("打卡经验发放失败: userId={}, date={}, message={}", userId, date, e.getMessage());
        }
        try {
            coinAccountService.grantCheckin(userId, date, makeup);
        } catch (Exception e) {
            log.warn("打卡金币发放失败: userId={}, date={}, message={}", userId, date, e.getMessage());
        }
    }

    public Map<String, Object> getCheckinStats(Long userId) {
        List<LocalDate> dates = new ArrayList<>(new LinkedHashSet<>(dailyProblemMapper.findCheckinDates(userId)));
        dates.addAll(makeupMapper.findDates(userId));
        dates = dates.stream().distinct().sorted(Comparator.reverseOrder()).collect(Collectors.toList());
        Set<LocalDate> dateSet = new HashSet<>(dates);
        LocalDate cursor = dateSet.contains(LocalDate.now()) ? LocalDate.now() : LocalDate.now().minusDays(1);
        int streak = 0;
        while (dateSet.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalCheckins", dates.size());
        stats.put("currentStreak", streak);
        stats.put("checkedInToday", dateSet.contains(LocalDate.now()));
        stats.put("makeupCount", makeupMapper.findDates(userId).size());
        stats.put("dates", dates);
        return stats;
    }

    /** 计划补卡：最近 7 天内漏打卡的日期可补，不打断连续打卡；每 30 天最多 3 次 */
    public Map<String, Object> makeupCheckin(Long userId, LocalDate date, String reason) {
        if (date == null) throw new IllegalArgumentException("请选择要补卡的日期");
        LocalDate today = LocalDate.now();
        if (date.isAfter(today.minusDays(1))) throw new IllegalArgumentException("只能补过去日期的打卡");
        if (date.isBefore(today.minusDays(7))) throw new IllegalArgumentException("仅支持补最近 7 天内的打卡");
        if (dailyProblemMapper.isCheckedIn(userId, date) > 0) throw new IllegalArgumentException("该日期已打卡，无需补卡");
        if (makeupMapper.exists(userId, date) > 0) throw new IllegalArgumentException("该日期已补卡");
        if (makeupMapper.countSince(userId, today.minusDays(30).atStartOfDay()) >= 3) {
            throw new IllegalArgumentException("每 30 天最多补卡 3 次");
        }
        String normalizedReason = reason == null || reason.isBlank() ? "计划补卡" : reason.trim();
        if (normalizedReason.length() > 200) throw new IllegalArgumentException("补卡原因不能超过 200 个字符");
        makeupMapper.insert(userId, date, normalizedReason);
        grantCheckinExp(userId, date, true);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", date);
        result.put("reason", normalizedReason);
        result.put("checkins", getCheckinStats(userId));
        return result;
    }

    public LearningSetting getSettings(Long userId) {
        growthPlanMapper.ensureSetting(userId);
        return growthPlanMapper.findSetting(userId);
    }

    public LearningSetting updateSettings(Long userId, LearningSetting input) {
        LearningSetting current = getSettings(userId);
        LocalTime reminderTime = input.getReminderTime() == null ? LocalTime.of(20, 0) : input.getReminderTime();
        current.setEmailEnabled(input.getEmailEnabled() != null && input.getEmailEnabled());
        current.setReminderTime(reminderTime);
        growthPlanMapper.updateSetting(current);
        return getSettings(userId);
    }

    public List<Map<String, Object>> getReminders(Long userId) {
        List<Map<String, Object>> reminders = new ArrayList<>();
        LocalDate today = LocalDate.now();
        GrowthPlan active = growthPlanMapper.findActivePlan(userId);
        if (active != null) {
            GrowthPlan plan = loadPlan(active.getId(), userId);
            plan.getDays().stream().filter(d -> today.equals(d.getTaskDate())).findFirst().ifPresent(day -> {
                if (!"COMPLETED".equals(day.getStatus())) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("type", "PLAN_TASK");
                    item.put("title", "今日学习任务待完成");
                    item.put("content", day.getTitle() + "，还有 " +
                            day.getProblems().stream().filter(p -> !"AC".equals(p.getStatus())).count() + " 道题待通过");
                    item.put("actionUrl", "/pages/oj-list.html");
                    reminders.add(item);
                }
            });
        }
        DailySelection daily = selectDailyProblem(userId, today);
        if (daily.problem != null && dailyProblemMapper.isCheckedIn(userId, today) == 0) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("type", "DAILY_PROBLEM");
            item.put("title", "每日一题提醒");
            item.put("content", "今日题目：" + daily.problem.getTitle() + "，真实 AC 后将自动打卡");
            item.put("problemId", daily.problem.getId());
            reminders.add(item);
        }
        return reminders;
    }

    public List<DailyProblemEntry> getDailyEntries(LocalDate startDate, LocalDate endDate) {
        return dailyProblemMapper.findEntries(startDate, endDate);
    }

    public DailyProblemEntry setDailyProblem(LocalDate date, Long problemId, String createdBy) {
        if (date == null || problemId == null) throw new IllegalArgumentException("日期和题目 ID 不能为空");
        OJProblem problem = problemMapper.getProblemById(problemId);
        if (problem == null || !"ACTIVE".equals(problem.getStatus())) {
            throw new IllegalArgumentException("题目不存在或未上线，不能设为每日一题");
        }
        DailyProblemEntry entry = new DailyProblemEntry();
        entry.setProblemDate(date);
        entry.setProblemId(problemId);
        entry.setCreatedBy(createdBy == null || createdBy.isBlank() ? "ADMIN" : createdBy);
        dailyProblemMapper.upsert(entry);
        return dailyProblemMapper.findEntry(date);
    }

    public void deleteDailyProblem(LocalDate date) {
        dailyProblemMapper.delete(date);
    }

    public int sendDueReminders() {
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> candidates = growthPlanMapper.findReminderCandidates(LocalTime.now(), today);
        int sent = 0;
        for (Map<String, Object> candidate : candidates) {
            Long userId = ((Number) candidate.get("userId")).longValue();
            try {
                DailySelection daily = selectDailyProblem(userId, today);
                String title = Objects.toString(candidate.get("planTitle"), "成长计划");
                StringBuilder content = new StringBuilder("你好，").append(Objects.toString(candidate.get("username"), "同学"))
                        .append("：\n\n你的「").append(title).append("」今日学习任务还未完成。");
                if (daily.problem != null) {
                    content.append("\n今日核心题：").append(daily.problem.getProblemNo()).append(" ")
                            .append(daily.problem.getTitle());
                }
                content.append("\n\n登录 AlgoViz 用户中心即可查看逐日任务。真实 AC 后会自动更新任务并完成打卡。");
                // 站内消息中心同步收口，避免只依赖邮件
                userMessageService.notifyPlanReminder(userId, title,
                        daily.problem == null ? "" : "今日核心题：" + daily.problem.getProblemNo() + " " + daily.problem.getTitle());
                boolean delivered = emailService.sendNotificationEmail(Objects.toString(candidate.get("email")), "今日学习提醒", content.toString());
                if (delivered) sent++;
            } catch (Exception e) {
                log.warn("学习提醒处理失败，不影响学习功能: userId={}, message={}", userId, e.getMessage());
            } finally {
                growthPlanMapper.markReminderSent(userId, today);
            }
        }
        return sent;
    }

    private GrowthPlan preparePlan(Long userId, GrowthPlanRequest request, boolean aiGenerated) {
        if (request == null) throw new IllegalArgumentException("计划内容不能为空");
        int duration = valueOrDefault(request.getDurationDays(), 7);
        int dailyCount = valueOrDefault(request.getDailyProblemCount(), 1);
        int dailyMinutes = valueOrDefault(request.getDailyLearningMinutes(), 30);
        String title = request.getTitle() == null || request.getTitle().isBlank() ? "我的成长计划" : request.getTitle().trim();
        String goal = request.getGoal() == null ? "" : request.getGoal().trim();
        validateBasic(title, goal, duration, dailyCount, dailyMinutes);

        List<OJProblem> activeProblems = problemMapper.getProblemsByStatus("ACTIVE");
        Map<Long, OJProblem> activeById = activeProblems.stream().collect(Collectors.toMap(OJProblem::getId, Function.identity()));
        int required = duration * dailyCount;
        if (activeProblems.size() < dailyCount) {
            throw new IllegalArgumentException("已上线题目数量不足，无法安排每日任务");
        }

        GrowthPlan plan = new GrowthPlan();
        plan.setUserId(userId);
        plan.setTitle(title);
        plan.setGoal(goal);
        plan.setStatus("DRAFT");
        plan.setSource(aiGenerated ? "AI" : "CUSTOM");
        LocalDate startDate = request.getStartDate() == null ? LocalDate.now() : request.getStartDate();
        plan.setStartDate(startDate);
        plan.setEndDate(startDate.plusDays(duration - 1L));
        plan.setDurationDays(duration);
        plan.setDailyProblemCount(dailyCount);
        plan.setDailyLearningMinutes(dailyMinutes);

        if (request.getDays() != null && !request.getDays().isEmpty()) {
            if (request.getDays().size() != duration) {
                throw new IllegalArgumentException("逐日任务数量必须与计划周期一致");
            }
            for (int i = 0; i < duration; i++) {
                GrowthPlanRequest.Day source = request.getDays().get(i);
                if (source == null) throw new IllegalArgumentException("第 " + (i + 1) + " 天任务不能为空");
                List<Long> ids = source.getProblemIds() == null ? Collections.emptyList() : source.getProblemIds();
                validateDayProblemIds(ids, dailyCount, activeById);
                plan.getDays().add(buildDay(i + 1, startDate, source.getTitle(), source.getLearningContent(), ids));
            }
        } else {
            LinkedHashSet<Long> orderedIds = new LinkedHashSet<>();
            if (request.getProblemIds() != null) {
                for (Long id : request.getProblemIds()) {
                    if (id == null) continue;
                    if (!activeById.containsKey(id)) {
                        if (!aiGenerated) throw new IllegalArgumentException("题目 ID " + id + " 不存在或未上线");
                        continue;
                    }
                    orderedIds.add(id);
                }
            }
            if (orderedIds.size() > required) {
                if (!aiGenerated) throw new IllegalArgumentException("题目总数超过计划所需数量");
                orderedIds = orderedIds.stream().limit(required).collect(Collectors.toCollection(LinkedHashSet::new));
            }
            for (OJProblem problem : activeProblems) {
                if (orderedIds.size() >= required) break;
                orderedIds.add(problem.getId());
            }
            if (orderedIds.size() < required) {
                throw new IllegalArgumentException("有效题目不足：计划需要 " + required + " 道不同题目，当前仅有 " + activeProblems.size() + " 道");
            }
            List<Long> ids = new ArrayList<>(orderedIds);
            for (int i = 0; i < duration; i++) {
                int dayNumber = i + 1;
                GrowthPlanRequest.Phase phase = findPhase(request.getPhases(), dayNumber);
                String dayTitle = phase == null ? "第 " + dayNumber + " 天学习训练" : phase.getTitle();
                String content = phase == null ? "复习相关知识点并完成今日题目。" : phase.getLearningContent();
                plan.getDays().add(buildDay(dayNumber, startDate, dayTitle, content,
                        ids.subList(i * dailyCount, (i + 1) * dailyCount)));
            }
        }
        return plan;
    }

    private GrowthPlanDay buildDay(int dayNumber, LocalDate startDate, String title, String content, List<Long> ids) {
        GrowthPlanDay day = new GrowthPlanDay();
        day.setDayNumber(dayNumber);
        day.setTaskDate(startDate.plusDays(dayNumber - 1L));
        String dayTitle = title == null || title.isBlank() ? "第 " + dayNumber + " 天学习训练" : title.trim();
        String learningContent = content == null ? "" : content.trim();
        if (dayTitle.length() > 200) throw new IllegalArgumentException("每日标题不能超过 200 个字符");
        if (learningContent.length() > 10000) throw new IllegalArgumentException("每日学习内容不能超过 10000 个字符");
        day.setTitle(dayTitle);
        day.setLearningContent(learningContent);
        day.setStatus("PENDING");
        for (int j = 0; j < ids.size(); j++) {
            GrowthPlanDayProblem problem = new GrowthPlanDayProblem();
            problem.setProblemId(ids.get(j));
            problem.setSortOrder(j);
            problem.setIsCore(j == 0);
            problem.setStatus("PENDING");
            day.getProblems().add(problem);
        }
        return day;
    }

    private void validateDayProblemIds(List<Long> ids, int expected, Map<Long, OJProblem> activeById) {
        if (ids.size() != expected || new HashSet<>(ids).size() != expected) {
            throw new IllegalArgumentException("每天必须安排 " + expected + " 道不同题目");
        }
        for (Long id : ids) {
            if (id == null || !activeById.containsKey(id)) {
                throw new IllegalArgumentException("每日任务包含不存在或未上线的题目 ID " + id);
            }
        }
    }

    private void saveDraft(GrowthPlan plan) {
        growthPlanMapper.insertPlan(plan);
        insertDays(plan);
    }

    private void insertDays(GrowthPlan plan) {
        for (GrowthPlanDay day : plan.getDays()) {
            day.setPlanId(plan.getId());
            growthPlanMapper.insertDay(day);
            for (GrowthPlanDayProblem problem : day.getProblems()) {
                problem.setDayId(day.getId());
                growthPlanMapper.insertDayProblem(problem);
            }
        }
    }

    private GrowthPlan loadPlan(Long planId, Long userId) {
        GrowthPlan plan = growthPlanMapper.findPlanById(planId);
        if (plan == null || !userId.equals(plan.getUserId())) {
            throw new IllegalArgumentException("计划不存在");
        }
        List<GrowthPlanDay> days = growthPlanMapper.findDays(planId);
        Map<Long, GrowthPlanDay> byId = days.stream().collect(Collectors.toMap(GrowthPlanDay::getId, Function.identity()));
        for (GrowthPlanDayProblem problem : growthPlanMapper.findDayProblems(planId)) {
            GrowthPlanDay day = byId.get(problem.getDayId());
            if (day != null) day.getProblems().add(problem);
        }
        plan.setDays(days);
        int completedDays = (int) days.stream().filter(d -> "COMPLETED".equals(d.getStatus())).count();
        int completedProblems = days.stream().mapToInt(d -> (int) d.getProblems().stream().filter(p -> "AC".equals(p.getStatus())).count()).sum();
        int totalProblems = days.stream().mapToInt(d -> d.getProblems().size()).sum();
        plan.setCompletedDays(completedDays);
        plan.setCompletedProblems(completedProblems);
        plan.setTotalProblems(totalProblems);
        plan.setProgress(totalProblems == 0 ? 0D : Math.round(completedProblems * 1000D / totalProblems) / 10D);
        return plan;
    }

    private DailySelection selectDailyProblem(Long userId, LocalDate date) {
        GrowthPlan active = growthPlanMapper.findActivePlan(userId);
        if (active != null) {
            GrowthPlan plan = loadPlan(active.getId(), userId);
            Optional<GrowthPlanDay> today = plan.getDays().stream().filter(d -> date.equals(d.getTaskDate())).findFirst();
            if (today.isPresent()) {
                Optional<GrowthPlanDayProblem> core = today.get().getProblems().stream().filter(p -> Boolean.TRUE.equals(p.getIsCore())).findFirst();
                if (core.isEmpty() && !today.get().getProblems().isEmpty()) core = Optional.of(today.get().getProblems().get(0));
                if (core.isPresent()) {
                    OJProblem problem = problemMapper.getProblemById(core.get().getProblemId());
                    if (problem != null && "ACTIVE".equals(problem.getStatus())) {
                        return new DailySelection(problem, "PLAN", plan.getId(), today.get().getDayNumber());
                    }
                }
            }
        }
        return selectPlatformProblem(date);
    }

    private DailySelection selectPlatformProblem(LocalDate date) {
        OJProblem problem = dailyProblemMapper.findPlatformProblem(date);
        if (problem != null) return new DailySelection(problem, "PLATFORM", null, null);
        List<OJProblem> active = problemMapper.getProblemsByStatus("ACTIVE");
        if (active.isEmpty()) return new DailySelection(null, "NONE", null, null);
        int index = Math.floorMod(date.toEpochDay(), active.size());
        return new DailySelection(active.get(index), "AUTO", null, null);
    }

    private Map<String, Object> dailySelectionToMap(DailySelection selection, Long userId, LocalDate date) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", date);
        result.put("problem", selection.problem);
        result.put("source", selection.source);
        result.put("planId", selection.planId);
        result.put("dayNumber", selection.dayNumber);
        result.put("checkedIn", userId != null && dailyProblemMapper.isCheckedIn(userId, date) > 0);
        return result;
    }

    private GrowthPlanRequest.Phase findPhase(List<GrowthPlanRequest.Phase> phases, int day) {
        if (phases == null) return null;
        return phases.stream().filter(p -> p.getStartDay() != null && p.getEndDay() != null &&
                p.getStartDay() <= day && p.getEndDay() >= day).findFirst().orElse(null);
    }

    private void validateBasic(String title, String goal, int duration, int dailyCount, int dailyMinutes) {
        if (duration < 1 || duration > MAX_DURATION_DAYS) throw new IllegalArgumentException("计划周期需为 1 到 90 天");
        if (dailyCount < 1 || dailyCount > MAX_DAILY_PROBLEMS) throw new IllegalArgumentException("每日题量需为 1 到 5 道");
        if (dailyMinutes < 10 || dailyMinutes > 480) throw new IllegalArgumentException("每日学习时长需为 10 到 480 分钟");
        if (title != null && title.length() > 200) throw new IllegalArgumentException("计划标题不能超过 200 个字符");
        if (goal != null && goal.length() > 5000) throw new IllegalArgumentException("学习目标不能超过 5000 个字符");
    }

    private String extractJson(String content) {
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start < 0 || end <= start) throw new IllegalStateException("AI 返回内容不是有效计划 JSON");
        return content.substring(start, end + 1);
    }

    private String readResponse(HttpURLConnection connection) throws Exception {
        int code = connection.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
        if (stream == null) return "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return reader.lines().collect(Collectors.joining());
        }
    }

    private int valueOrDefault(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static class DailySelection {
        private final OJProblem problem;
        private final String source;
        private final Long planId;
        private final Integer dayNumber;

        private DailySelection(OJProblem problem, String source, Long planId, Integer dayNumber) {
            this.problem = problem;
            this.source = source;
            this.planId = planId;
            this.dayNumber = dayNumber;
        }
    }
}
