package com.algoviz.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.algoviz.service.GrowthPlanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

@RestController
@RequestMapping("/api/admin/daily-problems")
public class AdminGrowthController {

    @Autowired
    private GrowthPlanService growthPlanService;

    @GetMapping
    public Map<String, Object> list(@RequestParam(required = false) LocalDate startDate,
                                    @RequestParam(required = false) LocalDate endDate) {
        return action(() -> growthPlanService.getDailyEntries(startDate, endDate));
    }

    @PutMapping
    public Map<String, Object> save(@RequestBody Map<String, Object> body) {
        return action(() -> {
            if (body.get("date") == null || body.get("problemId") == null) {
                throw new IllegalArgumentException("日期和题目 ID 不能为空");
            }
            LocalDate date = LocalDate.parse(body.get("date").toString());
            Long problemId = Long.valueOf(body.get("problemId").toString());
            return growthPlanService.setDailyProblem(date, problemId, StpUtil.getLoginIdAsString());
        });
    }

    @DeleteMapping("/{date}")
    public Map<String, Object> delete(@PathVariable LocalDate date) {
        return action(() -> {
            growthPlanService.deleteDailyProblem(date);
            return Map.of("deleted", true);
        });
    }

    private Map<String, Object> action(Supplier<Object> supplier) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            result.put("success", true);
            result.put("data", supplier.get());
        } catch (IllegalArgumentException | IllegalStateException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "操作失败，请稍后重试");
        }
        return result;
    }
}
