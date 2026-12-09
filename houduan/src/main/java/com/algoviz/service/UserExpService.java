package com.algoviz.service;

import com.algoviz.entity.OJProblem;
import com.algoviz.entity.UserExp;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.UserExpMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 经验值与等级体系：
 * 通过题目、每日一题打卡、连续打卡里程碑、发布题解都会获得经验；
 * 经验流水按 user + 来源类型 + 来源 ID 唯一，重复回写不会重复加分。
 */
@Slf4j
@Service
public class UserExpService {

    /** 等级上限，等级所需经验为 50 * L * (L - 1) 的累计值 */
    public static final int MAX_LEVEL = 20;

    private static final int EXP_SUBMIT_EASY = 10;
    private static final int EXP_SUBMIT_MEDIUM = 20;
    private static final int EXP_SUBMIT_HARD = 30;
    private static final int EXP_CHECKIN = 20;
    private static final int EXP_CHECKIN_MAKEUP = 10;
    private static final int EXP_SOLUTION = 30;

    @Autowired
    private UserExpMapper userExpMapper;
    @Autowired
    private OJProblemMapper problemMapper;
    @Autowired
    private UserMessageService userMessageService;

    private static final Map<Integer, Integer> STREAK_REWARDS = new LinkedHashMap<>();
    static {
        STREAK_REWARDS.put(7, 50);
        STREAK_REWARDS.put(14, 100);
        STREAK_REWARDS.put(30, 200);
        STREAK_REWARDS.put(60, 300);
        STREAK_REWARDS.put(100, 500);
    }

    /** 升到指定等级所需的累计经验 */
    public static int expForLevel(int level) {
        int safe = Math.max(1, level);
        return 50 * safe * (safe - 1);
    }

    public static int levelForExp(int totalExp) {
        int level = 1;
        while (level < MAX_LEVEL && totalExp >= expForLevel(level + 1)) {
            level++;
        }
        return level;
    }

    public static String levelTitle(int level) {
        if (level >= 20) return "传奇";
        if (level >= 15) return "大师";
        if (level >= 11) return "专家";
        if (level >= 9) return "高手";
        if (level >= 7) return "进阶";
        if (level >= 5) return "熟练";
        if (level >= 3) return "学徒";
        return "新手";
    }

    // ==================== 经验获取 ====================

    /** 首次通过某题：同一题只加一次经验 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int grantSubmitAccepted(Long userId, Long problemId) {
        if (userId == null || problemId == null) return 0;
        int exp = EXP_SUBMIT_EASY;
        String title = "";
        try {
            OJProblem problem = problemMapper.getProblemById(problemId);
            if (problem != null) {
                title = Objects.toString(problem.getTitle(), "");
                String difficulty = Objects.toString(problem.getDifficulty(), "").toLowerCase();
                if ("medium".equals(difficulty)) exp = EXP_SUBMIT_MEDIUM;
                else if ("hard".equals(difficulty)) exp = EXP_SUBMIT_HARD;
            }
        } catch (Exception e) {
            log.warn("读取题目难度失败，按简单题发放经验: problemId={}, message={}", problemId, e.getMessage());
        }
        return grant(userId, "SUBMIT_AC", String.valueOf(problemId), exp,
                "首次通过《" + title + "》");
    }

    /** 每日一题打卡 / 补卡，连续天数命中里程碑时额外发放奖励 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int grantCheckinReward(Long userId, LocalDate date, int streak, boolean makeup) {
        if (userId == null || date == null) return 0;
        int total = grant(userId, "CHECKIN", date.toString(),
                makeup ? EXP_CHECKIN_MAKEUP : EXP_CHECKIN,
                (makeup ? "补卡 " : "每日一题打卡 ") + date);
        Integer milestoneExp = STREAK_REWARDS.get(streak);
        if (milestoneExp != null) {
            total += grant(userId, "CHECKIN_STREAK", date.toString(), milestoneExp,
                    "连续打卡 " + streak + " 天奖励");
        }
        return total;
    }

    /** 发布题解（同一篇题解只加一次经验） */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int grantSolution(Long userId, Long solutionId) {
        if (userId == null || solutionId == null) return 0;
        return grant(userId, "SOLUTION", String.valueOf(solutionId), EXP_SOLUTION, "发布题解");
    }

    /**
     * 写入经验流水并累计总经验，返回本次实际获得的经验（重复来源返回 0）。
     */
    private int grant(Long userId, String sourceType, String sourceId, int exp, String remark) {
        if (userId == null || exp == 0) return 0;
        try {
            userExpMapper.ensureRow(userId);
            if (userExpMapper.insertLog(userId, exp, sourceType, sourceId, remark) == 0) {
                return 0;
            }
            userExpMapper.addExp(userId, exp);
            UserExp current = userExpMapper.find(userId);
            if (current == null) return exp;
            int oldLevel = current.getLevel() == null ? 1 : current.getLevel();
            int totalExp = current.getTotalExp() == null ? 0 : current.getTotalExp();
            int newLevel = levelForExp(totalExp);
            if (newLevel > oldLevel) {
                userExpMapper.updateLevel(userId, newLevel);
                try {
                    userMessageService.push(userId, "SYSTEM", "等级提升",
                            "恭喜升到 Lv." + newLevel + "「" + levelTitle(newLevel) + "」，累计经验 " + totalExp + "。",
                            "/pages/profile.html#growth");
                } catch (Exception e) {
                    log.warn("等级提升消息发送失败: userId={}, message={}", userId, e.getMessage());
                }
            }
            return exp;
        } catch (Exception e) {
            log.error("经验发放失败: userId={}, sourceType={}, sourceId={}", userId, sourceType, sourceId, e);
            return 0;
        }
    }

    // ==================== 展示 ====================

    public Map<String, Object> summary(Long userId) {
        UserExp exp = userId == null ? null : userExpMapper.find(userId);
        int totalExp = exp == null || exp.getTotalExp() == null ? 0 : exp.getTotalExp();
        int level = exp == null || exp.getLevel() == null ? levelForExp(totalExp) : exp.getLevel();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalExp", totalExp);
        result.put("level", level);
        result.put("levelTitle", levelTitle(level));
        return result;
    }

    public Map<String, Object> profile(Long userId) {
        userExpMapper.ensureRow(userId);
        UserExp exp = userExpMapper.find(userId);
        int totalExp = exp == null || exp.getTotalExp() == null ? 0 : exp.getTotalExp();
        int level = levelForExp(totalExp);
        if (exp != null && exp.getLevel() != null && exp.getLevel() != level) {
            userExpMapper.updateLevel(userId, level);
        }
        int currentLevelExp = expForLevel(level);
        int nextLevelExp = level >= MAX_LEVEL ? currentLevelExp : expForLevel(level + 1);
        int expInLevel = Math.max(0, totalExp - currentLevelExp);
        int expNeeded = Math.max(1, nextLevelExp - currentLevelExp);
        if (level >= MAX_LEVEL) {
            expInLevel = 1;
            expNeeded = 1;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("level", level);
        result.put("levelTitle", levelTitle(level));
        result.put("maxLevel", MAX_LEVEL);
        result.put("totalExp", totalExp);
        result.put("currentLevelExp", currentLevelExp);
        result.put("nextLevelExp", nextLevelExp);
        result.put("expInLevel", expInLevel);
        result.put("expNeeded", expNeeded);
        result.put("progressPercent", Math.min(100, Math.round(expInLevel * 1000D / expNeeded) / 10D));
        result.put("expToday", userExpMapper.sumTodayExp(userId));
        result.put("logs", userExpMapper.findRecentLogs(userId, 20));
        result.put("rules", rules());
        return result;
    }

    private List<Map<String, Object>> rules() {
        List<Map<String, Object>> rules = new ArrayList<>();
        rules.add(rule("SUBMIT_AC", "通过题目", "简单 10 / 中等 20 / 困难 30 经验，每题仅首次通过加分"));
        rules.add(rule("CHECKIN", "每日一题打卡", "每天 20 经验，补卡 10 经验"));
        rules.add(rule("CHECKIN_STREAK", "连续打卡奖励", "连续 7 / 14 / 30 / 60 / 100 天，额外 50 / 100 / 200 / 300 / 500 经验"));
        rules.add(rule("SOLUTION", "发布题解", "每篇题解 30 经验"));
        return rules;
    }

    private Map<String, Object> rule(String type, String label, String description) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("sourceType", type);
        item.put("label", label);
        item.put("description", description);
        return item;
    }
}
