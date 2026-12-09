package com.algoviz.task;

import com.algoviz.service.GrowthPlanService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class GrowthReminderTask {

    @Autowired
    private GrowthPlanService growthPlanService;

    @Scheduled(cron = "0 * * * * *")
    public void sendLearningReminders() {
        try {
            int processed = growthPlanService.sendDueReminders();
            if (processed > 0) log.info("学习提醒处理完成，人数={}", processed);
        } catch (Exception e) {
            log.warn("学习提醒任务失败，下分钟重试: {}", e.getMessage());
        }
    }
}
