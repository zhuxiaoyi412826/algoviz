package com.algoviz.task;

import com.algoviz.service.EmailService;
import com.algoviz.service.StudyCenterService;
import com.algoviz.mapper.StudyCenterMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 每周一 9:00 为上周有提交记录的用户生成 AI 复盘周报，写入站内信并发送邮件。
 */
@Slf4j
@Component
public class GrowthWeeklyReportTask {

    @Autowired
    private StudyCenterService studyCenterService;
    @Autowired
    private StudyCenterMapper studyCenterMapper;
    @Autowired
    private EmailService emailService;

    @Scheduled(cron = "0 0 9 * * MON")
    public void generateWeeklyReports() {
        LocalDateTime start = LocalDate.now().minusDays(7).atStartOfDay();
        try {
            List<Map<String, Object>> candidates = studyCenterMapper.findWeeklyReportCandidates(start);
            int sent = 0;
            for (Map<String, Object> candidate : candidates) {
                Long userId = ((Number) candidate.get("userId")).longValue();
                try {
                    Map<String, Object> report = studyCenterService.generateWeeklyReport(userId,
                            Objects.toString(candidate.get("username"), ""), false,
                            Objects.toString(candidate.get("email"), null));
                    String email = Objects.toString(candidate.get("email"), "");
                    if (!email.isBlank()) {
                        emailService.sendNotificationEmail(email, Objects.toString(report.get("title"), "学习周报"),
                                Objects.toString(report.get("content"), ""));
                    }
                    sent++;
                } catch (Exception e) {
                    log.warn("周报生成失败，跳过该用户: userId={}, message={}", userId, e.getMessage());
                }
            }
            log.info("AI 学习周报生成完成，人数={}", sent);
        } catch (Exception e) {
            log.warn("学习周报任务失败，下周一重试: {}", e.getMessage());
        }
    }
}
