package com.algoviz.controller;

import com.algoviz.config.AuthInterceptor;
import com.algoviz.entity.User;
import com.algoviz.service.StudyCenterService;
import com.algoviz.service.UserMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Slf4j
@RestController
@RequestMapping("/api/study")
@Tag(name = "学习中心", description = "错题本、提交历史、排行榜、公开主页、消息中心、AI 导师")
public class StudyCenterController {

    @Autowired
    private StudyCenterService studyCenterService;
    @Autowired
    private UserMessageService userMessageService;
    @Autowired
    private com.algoviz.service.UserExpService userExpService;

    @GetMapping("/wrong-book")
    @Operation(summary = "错题本")
    public Map<String, Object> wrongBook(HttpSession session) {
        return action(() -> studyCenterService.wrongBook(userId(session)));
    }

    @GetMapping("/problems/{problemId}/submissions")
    @Operation(summary = "单题提交历史")
    public Map<String, Object> problemSubmissions(@PathVariable Long problemId, HttpSession session) {
        return action(() -> studyCenterService.problemSubmissions(userId(session), problemId));
    }

    @GetMapping("/leaderboard")
    @Operation(summary = "排行榜")
    public Map<String, Object> leaderboard(@RequestParam(required = false) String type,
                                           @RequestParam(required = false) String range,
                                           HttpSession session) {
        return action(() -> studyCenterService.leaderboard(currentUserId(session), type, range));
    }

    @GetMapping("/profile/{userId}")
    @Operation(summary = "公开个人主页")
    public Map<String, Object> publicProfile(@PathVariable Long userId, HttpSession session) {
        return action(() -> studyCenterService.publicProfile(userId, currentUserId(session)));
    }

    @GetMapping("/exp")
    @Operation(summary = "经验值与等级", description = "累计经验、当前等级、今日获得经验与最近经验明细")
    public Map<String, Object> exp(HttpSession session) {
        return action(() -> userExpService.profile(userId(session)));
    }

    @GetMapping("/messages")
    @Operation(summary = "站内消息列表")
    public Map<String, Object> messages(@RequestParam(required = false) String type,
                                        @RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "20") int size,
                                        HttpSession session) {
        return action(() -> userMessageService.list(userId(session), type, page, size));
    }

    @GetMapping("/messages/unread-count")
    @Operation(summary = "未读消息数")
    public Map<String, Object> unreadCount(HttpSession session) {
        return action(() -> Map.of("count", userMessageService.unreadCount(userId(session))));
    }

    @PostMapping("/messages/{id}/read")
    public Map<String, Object> readMessage(@PathVariable Long id, HttpSession session) {
        return action(() -> Map.of("updated", userMessageService.markRead(userId(session), id)));
    }

    @PostMapping("/messages/read-all")
    public Map<String, Object> readAll(HttpSession session) {
        return action(() -> Map.of("updated", userMessageService.markAllRead(userId(session))));
    }

    @PostMapping("/ai/tutor")
    @Operation(summary = "AI 导师：错误定位与思路提示")
    public Map<String, Object> aiTutor(@RequestBody Map<String, Object> body) {
        return action(() -> studyCenterService.aiTutor(body));
    }

    @PostMapping("/ai/complexity")
    @Operation(summary = "复杂度分析")
    public Map<String, Object> complexity(@RequestBody Map<String, Object> body) {
        return action(() -> studyCenterService.analyzeComplexity(body));
    }

    @PostMapping(value = "/ai/tutor/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "AI 导师：流式代码评判")
    public SseEmitter aiTutorStream(@RequestBody Map<String, Object> body, HttpServletResponse response) {
        prepareSse(response);
        return studyCenterService.aiTutorStream(body);
    }

    @PostMapping(value = "/ai/complexity/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "复杂度分析（流式）")
    public SseEmitter complexityStream(@RequestBody Map<String, Object> body, HttpServletResponse response) {
        prepareSse(response);
        return studyCenterService.analyzeComplexityStream(body);
    }

    @PostMapping("/ai/weekly-report")
    @Operation(summary = "生成本周学习复盘")
    public Map<String, Object> weeklyReport(HttpSession session) {
        return action(() -> {
            User user = sessionUser(session);
            return studyCenterService.generateWeeklyReport(user.getId().longValue(),
                    user.getUsername(), false, user.getEmail());
        });
    }

    private void prepareSse(HttpServletResponse response) {
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Cache-Control", "no-cache");
    }

    private Long userId(HttpSession session) {
        return sessionUser(session).getId().longValue();
    }

    private Long currentUserId(HttpSession session) {
        User user = (User) session.getAttribute(AuthInterceptor.SESSION_USER);
        return user == null || user.getId() == null ? null : user.getId().longValue();
    }

    private User sessionUser(HttpSession session) {
        User user = (User) session.getAttribute(AuthInterceptor.SESSION_USER);
        if (user == null || user.getId() == null) throw new IllegalArgumentException("请先登录");
        return user;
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
            log.error("学习中心接口异常", e);
            result.put("success", false);
            result.put("message", "操作失败，请稍后重试");
        }
        return result;
    }
}
