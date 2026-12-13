package com.algoviz.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.dto.ApiResponse;
import com.algoviz.dto.interview.InterviewResponse;
import com.algoviz.dto.interview.PageResult;
import com.algoviz.entity.OJSolution;
import com.algoviz.entity.OJSolutionComment;
import com.algoviz.entity.OJSolutionReport;
import com.algoviz.service.OJSolutionCommentService;
import com.algoviz.service.OJSolutionService;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * OJ 题解后台审核接口
 */
@RestController
@RequestMapping("/api/admin/solutions")
@RequiredArgsConstructor
@Tag(name = "OJ题解审核", description = "后台题解/评论审核管理")
public class OJSolutionAdminController {

    private final OJSolutionService solutionService;
    private final OJSolutionCommentService commentService;

    // ==================== 题解审核 ====================

    @Operation(summary = "题解列表（含审核中）")
    @SaCheckPermission("oj:solution:audit")
    @GetMapping
    public InterviewResponse<PageResult<OJSolution>> list(@RequestParam(required = false) String keyword,
            @RequestParam(required = false) String auditStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        PageResult<OJSolution> r = solutionService.adminList(keyword, auditStatus, page, pageSize);
        return InterviewResponse.ok(r);
    }

    @Operation(summary = "审核通过")
    @SaCheckPermission("oj:solution:audit")
    @PutMapping("/{id}/pass")
    public InterviewResponse<String> pass(@PathVariable Long id) {
        solutionService.adminPassAudit(id);
        return InterviewResponse.ok("已通过审核");
    }

    @Operation(summary = "一键审核通过（全部待审核题解）")
    @SaCheckPermission("oj:solution:audit")
    @PutMapping("/pass-all")
    public InterviewResponse<Integer> passAll(@RequestParam(required = false) String keyword) {
        return InterviewResponse.ok(solutionService.adminPassAllPending(keyword));
    }

    @Operation(summary = "退回待审核（已通过/已驳回的题解）")
    @SaCheckPermission("oj:solution:audit")
    @PutMapping("/{id}/pending")
    public InterviewResponse<String> resetToPending(@PathVariable Long id) {
        return solutionService.adminResetToPending(id)
                ? InterviewResponse.ok("已退回待审核")
                : InterviewResponse.fail(404, "题解不存在");
    }

    @Operation(summary = "审核驳回（下架）")
    @SaCheckPermission("oj:solution:audit")
    @PutMapping("/{id}/reject")
    public InterviewResponse<String> reject(@PathVariable Long id) {
        solutionService.adminRejectAudit(id);
        return InterviewResponse.ok("已驳回并下架");
    }

    @Operation(summary = "上架/下架题解")
    @SaCheckPermission("oj:solution:audit")
    @PutMapping("/{id}/status")
    public InterviewResponse<String> updateStatus(@PathVariable Long id, @RequestParam String status) {
        solutionService.adminUpdateStatus(id, status);
        return InterviewResponse.ok("状态已更新");
    }

    @Operation(summary = "题解详情（管理员编辑用，返回原文）")
    @SaCheckPermission("oj:solution:audit")
    @GetMapping("/{id}")
    public InterviewResponse<OJSolution> getDetail(@PathVariable Long id) {
        OJSolution s = solutionService.adminGetDetail(id);
        if (s == null) {
            return InterviewResponse.fail(404, "题解不存在");
        }
        return InterviewResponse.ok(s);
    }

    @Operation(summary = "管理员编辑题解内容")
    @SaCheckPermission("oj:solution:audit")
    @PutMapping("/{id}")
    public InterviewResponse<String> update(@PathVariable Long id, @RequestBody OJSolution input) {
        boolean ok = solutionService.adminUpdate(id, input);
        return ok ? InterviewResponse.ok("保存成功") : InterviewResponse.fail("保存失败，题解不存在");
    }

    // ==================== 举报与精选激励 ====================

    @Operation(summary = "题解举报列表")
    @SaCheckPermission("oj:solution:audit")
    @GetMapping("/reports")
    public ApiResponse<Map<String, Object>> reports(@RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.success(solutionService.adminReports(status, keyword, page, pageSize));
    }

    @Operation(summary = "处理题解举报")
    @SaCheckPermission("oj:solution:audit")
    @PutMapping("/reports/{id}")
    public ApiResponse<OJSolutionReport> handleReport(@PathVariable Long id,
            @RequestBody Map<String, String> body) {
        OJSolutionReport report = solutionService.handleReport(id, body.get("action"),
                body.get("adminReply"), StpUtil.getLoginIdAsString());
        return ApiResponse.success(report);
    }

    @Operation(summary = "设置题解精选并发放首次激励")
    @SaCheckPermission("oj:solution:audit")
    @PutMapping("/{id}/featured")
    public ApiResponse<Map<String, Object>> featured(@PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        if (!(body.get("featured") instanceof Boolean featured)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "featured 必须为 boolean");
        }
        return ApiResponse.success(solutionService.updateFeatured(id, featured));
    }

    // ==================== 评论审核 ====================

    @Operation(summary = "评论列表（含审核中）")
    @SaCheckPermission("oj:solution:comment:audit")
    @GetMapping("/comments")
    public InterviewResponse<PageResult<OJSolutionComment>> commentList(@RequestParam(required = false) String keyword,
            @RequestParam(required = false) String auditStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        PageResult<OJSolutionComment> r = commentService.adminList(keyword, auditStatus, page, pageSize);
        return InterviewResponse.ok(r);
    }

    @Operation(summary = "评论审核通过")
    @SaCheckPermission("oj:solution:comment:audit")
    @PutMapping("/comments/{id}/pass")
    public InterviewResponse<String> commentPass(@PathVariable Long id) {
        commentService.adminPassAudit(id);
        return InterviewResponse.ok("评论已通过审核");
    }

    @Operation(summary = "一键审核通过（全部待审核评论）")
    @SaCheckPermission("oj:solution:comment:audit")
    @PutMapping("/comments/pass-all")
    public InterviewResponse<Integer> commentPassAll(@RequestParam(required = false) String keyword) {
        return InterviewResponse.ok(commentService.adminPassAllPending(keyword));
    }

    @Operation(summary = "退回待审核（已通过/已驳回的评论）")
    @SaCheckPermission("oj:solution:comment:audit")
    @PutMapping("/comments/{id}/pending")
    public InterviewResponse<String> commentResetToPending(@PathVariable Long id) {
        return commentService.adminResetToPending(id)
                ? InterviewResponse.ok("已退回待审核")
                : InterviewResponse.fail(404, "评论不存在");
    }

    @Operation(summary = "评论审核驳回（隐藏）")
    @SaCheckPermission("oj:solution:comment:audit")
    @PutMapping("/comments/{id}/reject")
    public InterviewResponse<String> commentReject(@PathVariable Long id) {
        commentService.adminRejectAudit(id);
        return InterviewResponse.ok("评论已驳回并隐藏");
    }
}
