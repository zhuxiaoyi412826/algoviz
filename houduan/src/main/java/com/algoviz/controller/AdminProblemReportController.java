package com.algoviz.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.algoviz.dto.ApiResponse;
import com.algoviz.entity.PageResult;
import com.algoviz.entity.ProblemReport;
import com.algoviz.service.ProblemReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/problem-reports")
@RequiredArgsConstructor
@Tag(name = "后台题目举报", description = "举报纠错筛选查询与处理回复")
public class AdminProblemReportController {
    private final ProblemReportService problemReportService;

    @GetMapping
    @Operation(summary = "分页查询举报", description = "支持状态、题目ID、关键词筛选")
    public ApiResponse<PageResult<ProblemReport>> page(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long problemId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(problemReportService.page(status, problemId, keyword, page, size));
    }

    @PutMapping("/{id}")
    @Operation(summary = "处理举报并回复", description = "status 仅支持 RESOLVED 或 REJECTED")
    public ApiResponse<ProblemReport> handle(@PathVariable Long id,
                                             @RequestBody Map<String, String> body) {
        String reply = body.get("adminReply") != null ? body.get("adminReply") : body.get("reply");
        ProblemReport report = problemReportService.handle(
                id, body.get("status"), reply, StpUtil.getLoginIdAsString());
        return ApiResponse.success("处理成功", report);
    }
}
