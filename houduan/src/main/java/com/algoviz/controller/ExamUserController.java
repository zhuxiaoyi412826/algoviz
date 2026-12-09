package com.algoviz.controller;

import com.algoviz.config.AuthInterceptor;
import com.algoviz.entity.User;
import com.algoviz.service.ExamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 模拟考试前台接口
 * 路径前缀：/api/exam
 */
@Slf4j
@RestController
@RequestMapping("/api/exam")
@Tag(name = "模拟考试-前台", description = "AI 组卷、开始考试、提交试卷、考试记录")
public class ExamUserController {

    @Autowired
    private ExamService examService;

    @GetMapping("/papers")
    @Operation(summary = "可参加的试卷列表")
    public Map<String, Object> papers(HttpSession session) {
        Long userId = userId(session);
        return action(() -> examService.userPapers(userId));
    }

    @PostMapping("/ai/generate")
    @Operation(summary = "AI 组卷（仅从现有题库抽题，按知识点分组）")
    public Map<String, Object> generate(@RequestBody Map<String, Object> body, HttpSession session) {
        User user = sessionUser(session);
        return action(() -> examService.createAiPaper(body, user.getId().longValue(), user.getUsername(),
                "PRIVATE", "PUBLISHED"));
    }

    @GetMapping("/papers/{id}")
    @Operation(summary = "试卷详情（作答前不下发参考答案）")
    public Map<String, Object> paper(@PathVariable Long id, HttpSession session) {
        Long userId = userId(session);
        return action(() -> examService.userPaperDetail(id, userId));
    }

    @PostMapping("/papers/{id}/start")
    @Operation(summary = "开始考试，生成考试记录")
    public Map<String, Object> start(@PathVariable Long id, HttpSession session) {
        Long userId = userId(session);
        return action(() -> examService.startExam(id, userId));
    }

    @PostMapping("/records/{id}/submit")
    @Operation(summary = "提交试卷")
    public Map<String, Object> submit(@PathVariable Long id, @RequestBody Map<String, Object> body,
                                      HttpSession session) {
        Long userId = userId(session);
        return action(() -> {
            @SuppressWarnings("unchecked")
            Map<String, Object> answers = body.get("answers") instanceof Map
                    ? (Map<String, Object>) body.get("answers") : Map.of();
            int duration = body.get("durationSeconds") instanceof Number
                    ? ((Number) body.get("durationSeconds")).intValue() : 0;
            return examService.submitExam(id, userId, answers, duration);
        });
    }

    @GetMapping("/records/mine")
    @Operation(summary = "我的考试记录")
    public Map<String, Object> myRecords(HttpSession session) {
        Long userId = userId(session);
        return action(() -> examService.myRecords(userId));
    }

    @GetMapping("/records/{id}")
    @Operation(summary = "考试记录详情（已提交才下发参考答案）")
    public Map<String, Object> record(@PathVariable Long id, HttpSession session) {
        Long userId = userId(session);
        return action(() -> examService.recordDetail(id, userId, false));
    }

    private Long userId(HttpSession session) {
        return sessionUser(session).getId().longValue();
    }

    private User sessionUser(HttpSession session) {
        User user = (User) session.getAttribute(AuthInterceptor.SESSION_USER);
        if (user == null || user.getId() == null) throw new IllegalArgumentException("请先登录");
        return user;
    }

    @FunctionalInterface
    private interface Action {
        Object run() throws Exception;
    }

    private Map<String, Object> action(Action supplier) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            result.put("success", true);
            result.put("data", supplier.run());
        } catch (IllegalArgumentException | IllegalStateException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        } catch (Exception e) {
            log.error("模拟考试接口异常", e);
            result.put("success", false);
            result.put("message", "操作失败，请稍后重试");
        }
        return result;
    }
}
