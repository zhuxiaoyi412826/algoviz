package com.algoviz.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.algoviz.dto.interview.InterviewResponse;
import com.algoviz.dto.interview.PageResult;
import com.algoviz.entity.ProblemSubmission;
import com.algoviz.service.ProblemSubmissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 后台题目审核：用户上传的 OJ / 面试题目。
 */
@RestController
@RequestMapping("/api/admin/problem-submissions")
@RequiredArgsConstructor
@Tag(name = "题目审核", description = "后台审核用户上传的 OJ / 面试题目")
public class AdminProblemSubmissionController {

    private final ProblemSubmissionService submissionService;

    @Operation(summary = "投稿列表")
    @SaCheckPermission("oj:problem:submission:audit")
    @GetMapping
    public InterviewResponse<PageResult<ProblemSubmission>> list(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return InterviewResponse.ok(submissionService.adminList(type, status, keyword, page, pageSize));
    }

    @Operation(summary = "审核通过并写入题库草稿")
    @SaCheckPermission("oj:problem:submission:audit")
    @PutMapping("/{id}/pass")
    public InterviewResponse<ProblemSubmission> pass(@PathVariable Long id) {
        return InterviewResponse.ok("已通过审核，题目已加入题库草稿", submissionService.pass(id, adminId()));
    }

    @Operation(summary = "审核驳回")
    @SaCheckPermission("oj:problem:submission:audit")
    @PutMapping("/{id}/reject")
    public InterviewResponse<ProblemSubmission> reject(@PathVariable Long id,
                                                       @RequestBody(required = false) Map<String, String> body) {
        String comment = body == null ? null : body.get("comment");
        return InterviewResponse.ok("已驳回", submissionService.reject(id, adminId(), comment));
    }

    private String adminId() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "admin";
        }
    }
}
