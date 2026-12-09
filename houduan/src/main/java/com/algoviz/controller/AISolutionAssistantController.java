package com.algoviz.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.algoviz.service.AISolutionAssistantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 后台 AI 题解辅助：生成题解草稿、校对题解
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/ai-solution")
@Tag(name = "AI题解辅助", description = "后台 AI 生成与校对题解")
public class AISolutionAssistantController {

    @Autowired
    private AISolutionAssistantService aiSolutionAssistantService;

    @PostMapping("/generate")
    @Operation(summary = "AI 生成题解", description = "根据题目内容生成题解草稿")
    @SaCheckPermission("oj:solution:audit")
    public Map<String, Object> generate(@RequestBody Map<String, Object> body) {
        return action(() -> aiSolutionAssistantService.generate(body));
    }

    @PostMapping("/review")
    @Operation(summary = "AI 校对题解", description = "检查题解中的错误并给出润色版本")
    @SaCheckPermission("oj:solution:audit")
    public Map<String, Object> review(@RequestBody Map<String, Object> body) {
        return action(() -> aiSolutionAssistantService.review(body));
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
            log.error("AI 题解辅助接口异常", e);
            result.put("success", false);
            result.put("message", "操作失败，请稍后重试");
        }
        return result;
    }
}
