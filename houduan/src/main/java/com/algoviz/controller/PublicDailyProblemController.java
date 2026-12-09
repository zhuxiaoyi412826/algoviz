package com.algoviz.controller;

import com.algoviz.service.GrowthPlanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/problems")
public class PublicDailyProblemController {

    @Autowired
    private GrowthPlanService growthPlanService;

    @GetMapping("/daily-problem")
    public Map<String, Object> dailyProblem(@RequestParam(required = false) LocalDate date) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            result.put("success", true);
            result.put("data", growthPlanService.getPublicDailyProblem(date == null ? LocalDate.now() : date));
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "每日一题加载失败");
        }
        return result;
    }
}
