package com.algoviz.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.algoviz.dto.ApiResponse;
import com.algoviz.entity.ProblemVersion;
import com.algoviz.service.ProblemVersionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/problems/{problemId}/versions")
@RequiredArgsConstructor
@Tag(name = "后台题目版本", description = "题目版本回滚与字段级差异")
public class AdminProblemVersionController {
    private final ProblemVersionService problemVersionService;

    @PostMapping("/{versionId}/rollback")
    @Operation(summary = "回滚题目版本", description = "按历史快照更新题目，并生成一个新的回滚版本")
    public ApiResponse<ProblemVersion> rollback(@PathVariable Long problemId,
                                                @PathVariable Long versionId,
                                                @RequestBody(required = false) Map<String, String> body) {
        String changeNote = body == null ? null : body.get("changeNote");
        ProblemVersion version = problemVersionService.rollback(
                problemId, versionId, StpUtil.getLoginIdAsString(), changeNote);
        return ApiResponse.success("回滚成功", version);
    }

    @GetMapping("/diff")
    @Operation(summary = "比较题目版本", description = "from/to 支持版本ID或 v版本号，返回8个快照字段的字段级差异")
    public ApiResponse<Map<String, Object>> diff(@PathVariable Long problemId,
                                                 @RequestParam String from,
                                                 @RequestParam String to) {
        return ApiResponse.success(problemVersionService.diff(problemId, from, to));
    }
}
