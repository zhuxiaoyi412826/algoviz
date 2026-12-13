package com.algoviz.controller;

import com.algoviz.common.exception.UnauthorizedException;
import com.algoviz.config.AuthInterceptor;
import com.algoviz.dto.interview.InterviewResponse;
import com.algoviz.entity.ProblemSubmission;
import com.algoviz.entity.User;
import com.algoviz.mapper.UserMapper;
import com.algoviz.service.ProblemSubmissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户题目投稿接口：OJ / 面试题目共用。
 */
@RestController
@RequestMapping("/api/problem-submissions")
@RequiredArgsConstructor
@Tag(name = "题目投稿", description = "用户上传 OJ / 面试题目，等待后台审核")
public class ProblemSubmissionController {

    private final ProblemSubmissionService submissionService;
    private final UserMapper userMapper;

    @Operation(summary = "提交题目投稿")
    @PostMapping
    public InterviewResponse<ProblemSubmission> submit(@RequestBody ProblemSubmission submission,
                                                       HttpServletRequest request) {
        User user = requireUser(request);
        ProblemSubmission saved = submissionService.submit(submission, user.getId().longValue(), user.getUsername());
        return InterviewResponse.ok("投稿成功，等待后台审核", saved);
    }

    private User requireUser(HttpServletRequest request) {
        User user = resolveUser(request);
        if (user == null) throw new UnauthorizedException();
        return user;
    }

    /**
     * 与用户题解一致：优先 Session，其次 X-User-Id（前后端端口不同时 Cookie 可能丢失）。
     */
    private User resolveUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object value = session == null ? null : session.getAttribute(AuthInterceptor.SESSION_USER);
        if (value instanceof User user) return user;
        String headerUid = request.getHeader("X-User-Id");
        if (headerUid == null || headerUid.isEmpty()) return null;
        try {
            return userMapper.findById(Integer.parseInt(headerUid.trim()));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
