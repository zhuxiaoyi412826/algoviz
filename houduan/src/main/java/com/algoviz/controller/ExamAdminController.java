package com.algoviz.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.algoviz.dto.ApiResponse;
import com.algoviz.entity.ExamPaper;
import com.algoviz.service.ExamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 模拟考试后台管理接口
 * 路径前缀：/api/admin/exam
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/exam")
@Tag(name = "模拟考试-后台管理", description = "试卷自定义、AI 组卷、全部用户考试记录")
public class ExamAdminController {

    @Autowired
    private ExamService examService;

    @GetMapping("/papers")
    @Operation(summary = "试卷分页列表")
    public ApiResponse<Object> papers(@RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) String source,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(required = false) String visibility,
                                      @RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "10") int pageSize) {
        StpUtil.checkLogin();
        return call(() -> examService.adminPapers(keyword, source, status, visibility, page, pageSize));
    }

    @PostMapping("/papers")
    @Operation(summary = "自定义组卷（手动选题）")
    public ApiResponse<Object> create(@RequestBody Map<String, Object> body) {
        StpUtil.checkLogin();
        return call(() -> examService.createManualPaper(body, adminId(), adminName()));
    }

    @PostMapping("/ai")
    @Operation(summary = "AI 组卷（从现有题库抽题并按知识点分组）")
    public ApiResponse<Object> ai(@RequestBody Map<String, Object> body) {
        StpUtil.checkLogin();
        String visibility = body.get("visibility") == null ? "PUBLIC" : String.valueOf(body.get("visibility"));
        String status = body.get("status") == null ? "PUBLISHED" : String.valueOf(body.get("status"));
        return call(() -> examService.createAiPaper(body, adminId(), adminName(), visibility, status));
    }

    @GetMapping("/papers/{id}")
    @Operation(summary = "试卷详情")
    public ApiResponse<Object> detail(@PathVariable Long id) {
        StpUtil.checkLogin();
        return call(() -> examService.loadPaper(id));
    }

    @PutMapping("/papers/{id}")
    @Operation(summary = "修改试卷及题目")
    public ApiResponse<Object> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        StpUtil.checkLogin();
        return call(() -> examService.updatePaper(id, body, adminId(), adminName()));
    }

    @PostMapping("/papers/{id}/status")
    @Operation(summary = "发布 / 下线 / 归档试卷")
    public ApiResponse<Object> status(@PathVariable Long id, @RequestBody Map<String, String> body) {
        StpUtil.checkLogin();
        return call(() -> {
            examService.updateStatus(id, body == null ? null : body.get("status"));
            return "状态更新成功";
        });
    }

    @DeleteMapping("/papers/{id}")
    @Operation(summary = "删除试卷及其考试记录")
    public ApiResponse<Object> delete(@PathVariable Long id) {
        StpUtil.checkLogin();
        return call(() -> {
            examService.deletePaper(id);
            return "删除成功";
        });
    }

    @GetMapping("/records")
    @Operation(summary = "全部用户考试记录")
    public ApiResponse<Object> records(@RequestParam(required = false) Long paperId,
                                       @RequestParam(required = false) Long userId,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") int pageSize) {
        StpUtil.checkLogin();
        return call(() -> examService.adminRecords(paperId, userId, keyword, page, pageSize));
    }

    @GetMapping("/records/{id}")
    @Operation(summary = "考试记录详情（含用户作答内容与参考答案）")
    public ApiResponse<Object> record(@PathVariable Long id) {
        StpUtil.checkLogin();
        return call(() -> examService.recordDetail(id, null, true));
    }

    private Long adminId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
    }

    private String adminName() {
        return "管理员";
    }

    @FunctionalInterface
    private interface Call {
        Object run() throws Exception;
    }

    private ApiResponse<Object> call(Call supplier) {
        try {
            return ApiResponse.success(supplier.run());
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResponse.error(e.getMessage());
        } catch (Exception e) {
            log.error("模拟考试后台接口异常", e);
            return ApiResponse.error("操作失败，请稍后重试");
        }
    }
}
