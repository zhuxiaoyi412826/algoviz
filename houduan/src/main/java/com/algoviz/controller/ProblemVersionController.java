package com.algoviz.controller;

import com.algoviz.entity.ProblemVersion;
import com.algoviz.service.ProblemVersionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/problems")
@RequiredArgsConstructor
@Tag(name = "题目版本", description = "公开只读的题目历史版本")
public class ProblemVersionController {
    private final ProblemVersionService problemVersionService;

    @GetMapping("/{problemId}/versions")
    @Operation(summary = "查询题目版本列表")
    public Map<String, Object> versions(@PathVariable Long problemId) {
        List<ProblemVersion> versions = problemVersionService.list(problemId);
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("data", versions);
        result.put("versions", versions);
        result.put("count", versions.size());
        return result;
    }

    @GetMapping("/{problemId}/versions/{versionId}")
    @Operation(summary = "查询题目版本完整快照")
    public Map<String, Object> version(@PathVariable Long problemId, @PathVariable Long versionId) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("data", problemVersionService.get(problemId, versionId));
        return result;
    }
}
