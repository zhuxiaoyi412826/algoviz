package com.algoviz.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.algoviz.dto.ApiResponse;
import com.algoviz.service.AlgorithmExamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin/algorithm-exam")
@Tag(name = "独立算法考试-后台管理", description = "算法试卷、候选题与考试记录管理")
public class AlgorithmExamAdminController {

    @Autowired
    private AlgorithmExamService algorithmExamService;

    @GetMapping("/papers")
    public ApiResponse<Object> papers(@RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) String source,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(required = false) String visibility,
                                      @RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "10") int pageSize) {
        StpUtil.checkLogin();
        return call(() -> algorithmExamService.adminPapers(keyword, source, status, visibility, page, pageSize));
    }

    @GetMapping("/candidates")
    public ApiResponse<Object> candidates(@RequestParam(required = false) String keyword,
                                          @RequestParam(required = false) String difficulty,
                                          @RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "10") int pageSize) {
        StpUtil.checkLogin();
        return call(() -> algorithmExamService.candidates(keyword, difficulty, page, pageSize));
    }

    @PostMapping("/papers")
    @Operation(summary = "手工创建算法试卷")
    public ApiResponse<Object> create(@RequestBody Map<String, Object> body) {
        StpUtil.checkLogin();
        return call(() -> algorithmExamService.createManualPaper(body, adminId(), adminName()));
    }

    @PostMapping("/random")
    @Operation(summary = "随机创建算法试卷")
    public ApiResponse<Object> random(@RequestBody Map<String, Object> body) {
        StpUtil.checkLogin();
        String visibility = body.get("visibility") == null ? "PUBLIC" : String.valueOf(body.get("visibility"));
        String status = body.get("status") == null ? "PUBLISHED" : String.valueOf(body.get("status"));
        return call(() -> algorithmExamService.createRandomPaper(body, adminId(), adminName(), visibility, status));
    }

    @PostMapping("/ai")
    @Operation(summary = "AI 重排与分组创建算法试卷")
    public ApiResponse<Object> ai(@RequestBody Map<String, Object> body) {
        StpUtil.checkLogin();
        String visibility = body.get("visibility") == null ? "PUBLIC" : String.valueOf(body.get("visibility"));
        String status = body.get("status") == null ? "PUBLISHED" : String.valueOf(body.get("status"));
        return call(() -> algorithmExamService.createAiPaper(body, adminId(), adminName(), visibility, status));
    }

    @GetMapping("/papers/{id}")
    public ApiResponse<Object> detail(@PathVariable Long id) {
        StpUtil.checkLogin();
        return call(() -> algorithmExamService.loadPaper(id));
    }

    @PutMapping("/papers/{id}")
    public ApiResponse<Object> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        StpUtil.checkLogin();
        return call(() -> algorithmExamService.updatePaper(id, body));
    }

    @PostMapping("/papers/{id}/status")
    public ApiResponse<Object> status(@PathVariable Long id, @RequestBody Map<String, String> body) {
        StpUtil.checkLogin();
        return call(() -> {
            algorithmExamService.updateStatus(id, body == null ? null : body.get("status"));
            return "状态更新成功";
        });
    }

    @DeleteMapping("/papers/{id}")
    public ApiResponse<Object> delete(@PathVariable Long id) {
        StpUtil.checkLogin();
        return call(() -> {
            algorithmExamService.deletePaper(id);
            return "删除成功";
        });
    }

    @GetMapping("/records")
    public ApiResponse<Object> records(@RequestParam(required = false) Long paperId,
                                       @RequestParam(required = false) Long userId,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") int pageSize) {
        StpUtil.checkLogin();
        return call(() -> algorithmExamService.adminRecords(paperId, userId, keyword, page, pageSize));
    }

    @GetMapping("/records/{id}")
    public ApiResponse<Object> record(@PathVariable Long id) {
        StpUtil.checkLogin();
        return call(() -> algorithmExamService.recordDetail(id, null, true));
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
            log.error("独立算法考试后台接口异常", e);
            return ApiResponse.error("操作失败，请稍后重试");
        }
    }
}
