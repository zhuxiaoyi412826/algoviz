package com.algoviz.controller;

import com.algoviz.config.AuthInterceptor;
import com.algoviz.entity.User;
import com.algoviz.service.LearningCenterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

@Slf4j
@RestController
@RequestMapping("/api")
@Tag(name = "学习中心", description = "学习计划、LeetBook 专栏、视频课程与模拟面试复盘")
public class LearningController {

    @Autowired
    private LearningCenterService learningCenterService;

    // ==================== 公开浏览 ====================

    @GetMapping("/public/learning/overview")
    @Operation(summary = "学习中心概览（公开）")
    public Map<String, Object> overview() {
        return action(() -> learningCenterService.overview());
    }

    @GetMapping("/public/learning/paths")
    @Operation(summary = "学习计划列表（公开）")
    public Map<String, Object> paths(@RequestParam(required = false) String level,
                                     @RequestParam(required = false) String keyword) {
        return action(() -> learningCenterService.listPaths(level, keyword));
    }

    @GetMapping("/public/learning/paths/{id}")
    @Operation(summary = "学习计划详情（公开）")
    public Map<String, Object> path(@PathVariable Long id, HttpSession session) {
        return action(() -> learningCenterService.pathDetail(id, currentUserId(session)));
    }

    @GetMapping("/public/learning/courses")
    @Operation(summary = "专栏课程列表（公开）")
    public Map<String, Object> courses(@RequestParam(required = false) String category,
                                       @RequestParam(required = false) String level,
                                       @RequestParam(required = false) String keyword) {
        return action(() -> learningCenterService.listCourses(category, level, keyword));
    }

    @GetMapping("/public/learning/courses/{id}")
    @Operation(summary = "专栏课程详情（公开，付费章节返回锁定状态）")
    public Map<String, Object> course(@PathVariable Long id, HttpSession session) {
        return action(() -> learningCenterService.courseDetail(id, currentUserId(session)));
    }

    @GetMapping("/public/learning/videos")
    @Operation(summary = "视频课程列表（公开）")
    public Map<String, Object> videos(@RequestParam(required = false) String category,
                                      @RequestParam(required = false) String level) {
        return action(() -> learningCenterService.listVideos(category, level));
    }

    @GetMapping("/public/learning/videos/{id}")
    @Operation(summary = "视频课程详情（公开）")
    public Map<String, Object> video(@PathVariable Long id) {
        return action(() -> learningCenterService.videoDetail(id));
    }

    // ==================== 登录用户 ====================

    @GetMapping("/learning/dashboard")
    @Operation(summary = "个人学习概览")
    public Map<String, Object> dashboard(HttpSession session) {
        return action(() -> learningCenterService.dashboard(userId(session)));
    }

    @PostMapping("/learning/paths/{id}/start")
    @Operation(summary = "开始学习计划（生成进度记录）")
    public Map<String, Object> startPath(@PathVariable Long id, HttpSession session) {
        return action(() -> learningCenterService.startPath(userId(session), id));
    }

    @GetMapping("/learning/paths/{id}/progress")
    @Operation(summary = "学习计划进度")
    public Map<String, Object> pathProgress(@PathVariable Long id, HttpSession session) {
        return action(() -> learningCenterService.pathDetail(id, userId(session)));
    }

    @PostMapping("/learning/courses/{id}/subscribe")
    @Operation(summary = "订阅专栏（付费专栏扣除金币）")
    public Map<String, Object> subscribe(@PathVariable Long id, HttpSession session) {
        return action(() -> learningCenterService.subscribeCourse(userId(session), id));
    }

    @GetMapping("/public/learning/courses/{courseId}/chapters/{chapterId}")
    @Operation(summary = "阅读专栏章节（公开，付费内容仍校验解锁状态）")
    public Map<String, Object> chapter(@PathVariable Long courseId, @PathVariable Long chapterId,
                                       HttpSession session) {
        return action(() -> learningCenterService.chapterContent(currentUserId(session), courseId, chapterId));
    }

    @PostMapping("/learning/mock-interview/review")
    @Operation(summary = "模拟面试 AI 复盘", description = "根据算法考试记录的作答与提交情况生成点评")
    public Map<String, Object> mockInterviewReview(@RequestBody Map<String, Object> body, HttpSession session) {
        return action(() -> {
            Object recordId = body.get("recordId");
            if (recordId == null) throw new IllegalArgumentException("请选择要复盘的模拟面试记录");
            return learningCenterService.reviewMockInterview(userId(session), Long.valueOf(recordId.toString()));
        });
    }

    // ==================== 工具 ====================

    private Long userId(HttpSession session) {
        User user = (User) session.getAttribute(AuthInterceptor.SESSION_USER);
        if (user == null || user.getId() == null) throw new IllegalArgumentException("请先登录");
        return user.getId().longValue();
    }

    private Long currentUserId(HttpSession session) {
        User user = (User) session.getAttribute(AuthInterceptor.SESSION_USER);
        return user == null || user.getId() == null ? null : user.getId().longValue();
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
