package com.algoviz.service;

import com.algoviz.entity.UserMessage;
import com.algoviz.mapper.StudyCenterMapper;
import com.algoviz.mapper.UserMessageMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 站内消息中心：举报结果、计划提醒、题解回复、连续错误提醒、周报统一写入。
 */
@Slf4j
@Service
public class UserMessageService {

    @Autowired
    private UserMessageMapper messageMapper;
    @Autowired
    private StudyCenterMapper studyCenterMapper;

    public void push(Long userId, String type, String title, String content, String link) {
        if (userId == null) return;
        try {
            UserMessage message = new UserMessage();
            message.setUserId(userId);
            message.setType(type);
            message.setTitle(truncate(title, 200));
            message.setContent(content);
            message.setLink(truncate(link, 500));
            messageMapper.insert(message);
        } catch (Exception e) {
            log.warn("站内消息写入失败，不影响主流程: userId={}, title={}, message={}", userId, title, e.getMessage());
        }
    }

    public Map<String, Object> list(Long userId, String type, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = size <= 0 ? 20 : Math.min(size, 50);
        String normalizedType = type == null || type.isBlank() ? null : type.trim().toUpperCase();
        List<UserMessage> list = messageMapper.findPage(userId, normalizedType, (safePage - 1) * safeSize, safeSize);
        int total = messageMapper.count(userId, normalizedType);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("page", safePage);
        result.put("pageSize", safeSize);
        result.put("unread", messageMapper.countUnread(userId));
        return result;
    }

    public int unreadCount(Long userId) {
        return messageMapper.countUnread(userId);
    }

    public boolean markRead(Long userId, Long id) {
        return messageMapper.markRead(id, userId) > 0;
    }

    public int markAllRead(Long userId) {
        return messageMapper.markAllRead(userId);
    }

    public int broadcast(String title, String content, String link, String type) {
        String normalizedTitle = title == null ? "" : title.trim();
        if (normalizedTitle.isEmpty()) throw new IllegalArgumentException("公告标题不能为空");
        if (content == null || content.trim().isEmpty()) throw new IllegalArgumentException("公告内容不能为空");
        String normalizedType = type == null || type.isBlank() ? "ANNOUNCEMENT" : type.trim().toUpperCase();
        return messageMapper.broadcast(normalizedType, truncate(normalizedTitle, 200),
                truncate(content.trim(), 5000), truncate(link, 500));
    }

    /** 举报处理结果通知 */
    public void notifyReportHandled(Long userId, Long problemId, String problemTitle, String status, String reply) {
        String label = "RESOLVED".equals(status) ? "已处理" : "未采纳";
        String title = "举报处理结果：" + nullToEmpty(problemTitle);
        String content = "你对题目「" + nullToEmpty(problemTitle) + "」的举报" + label + "。"
                + (reply == null || reply.isBlank() ? "" : "\n处理说明：" + reply);
        push(userId, "REPORT", title, content, problemId == null ? null : "/pages/oj.html?id=" + problemId);
    }

    /** 题解评论被回复通知 */
    public void notifyCommentReply(Long targetUserId, Long operatorUserId, String operatorName,
                                   Long problemId, String content) {
        if (targetUserId == null || targetUserId.equals(operatorUserId)) return;
        String snippet = content == null ? "" : content.trim();
        if (snippet.length() > 80) snippet = snippet.substring(0, 80) + "...";
        push(targetUserId, "COMMENT", "你的评论收到新回复",
                nullToEmpty(operatorName) + " 回复了你：" + snippet,
                problemId == null ? null : "/pages/oj.html?id=" + problemId);
    }

    /** 同一道题连续 3 次未通过提醒，一天最多提醒一次 */
    public void notifyRepeatedFailures(Long userId, Long problemId, String problemTitle, String finalStatus) {
        if (userId == null || problemId == null || "AC".equals(finalStatus)) return;
        try {
            List<String> recent = studyCenterMapper.findRecentProblemStatuses(userId, problemId);
            if (recent.size() < 3) return;
            boolean allFailed = recent.stream().allMatch(s -> s != null && !"AC".equals(s));
            if (!allFailed) return;
            String title = "连续未通过提醒：" + nullToEmpty(problemTitle);
            int exists = messageMapper.countByTitleSince(userId, "SYSTEM", title,
                    LocalDate.now().atStartOfDay());
            if (exists > 0) return;
            push(userId, "SYSTEM", title,
                    "你已连续 3 次未通过「" + nullToEmpty(problemTitle) + "」。建议查看题解、对照错题本复盘后再提交。",
                    "/pages/oj.html?id=" + problemId);
        } catch (Exception e) {
            log.warn("连续未通过提醒写入失败: userId={}, problemId={}, message={}", userId, problemId, e.getMessage());
        }
    }

    /** 计划提醒（站内信 + 邮件通道并行） */
    public void notifyPlanReminder(Long userId, String planTitle, String dailyProblemText) {
        push(userId, "PLAN", "今日学习任务提醒",
                "你的「" + nullToEmpty(planTitle) + "」今日学习任务还未完成。" + nullToEmpty(dailyProblemText),
                "/pages/profile.html#growth");
    }

    private String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() > max ? value.substring(0, max) : value;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
