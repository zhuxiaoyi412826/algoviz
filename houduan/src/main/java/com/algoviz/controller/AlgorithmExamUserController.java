package com.algoviz.controller;

import com.algoviz.config.AuthInterceptor;
import com.algoviz.entity.User;
import com.algoviz.service.AlgorithmExamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/algorithm-exam")
@Tag(name = "独立算法考试-前台", description = "算法组卷、Java 作答、交卷与成绩查询")
public class AlgorithmExamUserController {

    @Autowired
    private AlgorithmExamService algorithmExamService;

    @GetMapping("/papers")
    @Operation(summary = "可参加的算法试卷")
    public Map<String, Object> papers(HttpSession session) {
        Long userId = userId(session);
        return action(() -> algorithmExamService.userPapers(userId));
    }

    @GetMapping("/tags")
    @Operation(summary = "可用于组卷的算法题标签")
    public Map<String, Object> tags(HttpSession session) {
        sessionUser(session);
        return action(algorithmExamService::tags);
    }

    @PostMapping("/generate/random")
    @Operation(summary = "随机算法组卷")
    public Map<String, Object> random(@RequestBody Map<String, Object> body, HttpSession session) {
        User user = sessionUser(session);
        return action(() -> algorithmExamService.createRandomPaper(body, user.getId().longValue(),
                user.getUsername(), "PRIVATE", "PUBLISHED"));
    }

    @PostMapping("/generate/ai")
    @Operation(summary = "AI 重排与分组算法试卷")
    public Map<String, Object> ai(@RequestBody Map<String, Object> body, HttpSession session) {
        User user = sessionUser(session);
        return action(() -> algorithmExamService.createAiPaper(body, user.getId().longValue(),
                user.getUsername(), "PRIVATE", "PUBLISHED"));
    }

    @GetMapping("/papers/{id}")
    @Operation(summary = "算法试卷详情")
    public Map<String, Object> paper(@PathVariable Long id, HttpSession session) {
        Long userId = userId(session);
        return action(() -> algorithmExamService.userPaperDetail(id, userId));
    }

    @PostMapping("/papers/{id}/start")
    @Operation(summary = "开始或继续算法考试")
    public Map<String, Object> start(@PathVariable Long id, HttpSession session) {
        Long userId = userId(session);
        return action(() -> algorithmExamService.startExam(id, userId));
    }

    @GetMapping("/records/mine")
    @Operation(summary = "我的算法考试记录")
    public Map<String, Object> myRecords(HttpSession session) {
        Long userId = userId(session);
        return action(() -> algorithmExamService.myRecords(userId));
    }

    @GetMapping("/records/{id}")
    @Operation(summary = "算法考试记录详情")
    public Map<String, Object> record(@PathVariable Long id, HttpSession session) {
        Long userId = userId(session);
        return action(() -> algorithmExamService.recordDetail(id, userId, false));
    }

    @PostMapping("/records/{id}/run")
    @Operation(summary = "考试内运行 Java 代码")
    public Map<String, Object> run(@PathVariable Long id, @RequestBody Map<String, Object> body,
                                   HttpSession session) {
        Long userId = userId(session);
        return action(() -> algorithmExamService.runCode(id, userId, body));
    }

    @PostMapping("/records/{id}/submissions")
    @Operation(summary = "考试内提交 Java 代码")
    public Map<String, Object> submitCode(@PathVariable Long id, @RequestBody Map<String, Object> body,
                                          HttpSession session) {
        User user = sessionUser(session);
        return action(() -> algorithmExamService.createSubmission(id, user.getId().longValue(),
                user.getUsername(), body));
    }

    @GetMapping("/records/{id}/submissions/{submissionId}")
    @Operation(summary = "轮询考试提交状态")
    public Map<String, Object> submission(@PathVariable Long id, @PathVariable String submissionId,
                                          HttpSession session) {
        Long userId = userId(session);
        return action(() -> algorithmExamService.submissionDetail(id, submissionId, userId));
    }

    @PostMapping("/records/{id}/submit")
    @Operation(summary = "交卷并结算算法考试成绩")
    public Map<String, Object> submit(@PathVariable Long id, HttpSession session) {
        Long userId = userId(session);
        return action(() -> algorithmExamService.submitExam(id, userId));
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
            log.error("独立算法考试接口异常", e);
            result.put("success", false);
            result.put("message", "操作失败，请稍后重试");
        }
        return result;
    }
}
