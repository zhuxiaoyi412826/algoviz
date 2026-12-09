package com.algoviz.controller;

import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.common.exception.UnauthorizedException;
import com.algoviz.common.vo.R;
import com.algoviz.config.AuthInterceptor;
import com.algoviz.entity.ProblemList;
import com.algoviz.entity.ProblemReport;
import com.algoviz.entity.User;
import com.algoviz.service.ProblemListService;
import com.algoviz.service.ProblemReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/growth")
@RequiredArgsConstructor
@Tag(name = "成长中心题单与纠错", description = "用户题单、收藏和题目举报纠错")
public class GrowthProblemController {
    private final ProblemListService problemListService;
    private final ProblemReportService problemReportService;

    @GetMapping("/problem-lists")
    @Operation(summary = "查询我的题单", description = "首次查询时自动创建默认收藏夹")
    public R<List<ProblemList>> lists(HttpSession session) {
        return R.ok(problemListService.list(currentUserId(session)));
    }

    @PostMapping("/problem-lists")
    @Operation(summary = "创建题单")
    public R<ProblemList> createList(@RequestBody(required = false) Map<String, String> body,
                                     HttpSession session) {
        Map<String, String> request = body == null ? Map.of() : body;
        return R.ok("创建成功", problemListService.create(
                currentUserId(session), request.get("name"), request.get("description")));
    }

    @PutMapping("/problem-lists/{id}")
    @Operation(summary = "修改题单", description = "默认收藏夹仅可修改描述，不可改名")
    public R<ProblemList> updateList(@PathVariable Long id,
                                     @RequestBody(required = false) Map<String, String> body,
                                     HttpSession session) {
        Map<String, String> request = body == null ? Map.of() : body;
        return R.ok("修改成功", problemListService.update(
                currentUserId(session), id, request.get("name"), request.get("description")));
    }

    @DeleteMapping("/problem-lists/{id}")
    @Operation(summary = "删除题单", description = "默认收藏夹不可删除")
    public R<Void> deleteList(@PathVariable Long id, HttpSession session) {
        problemListService.delete(currentUserId(session), id);
        return R.okMessage("删除成功");
    }

    @PostMapping("/problem-lists/{id}/problems/{problemId}")
    @Operation(summary = "添加题目到题单", description = "重复添加保持幂等")
    public R<ProblemList> addProblem(@PathVariable Long id, @PathVariable Long problemId,
                                     HttpSession session) {
        return R.ok("已加入题单", problemListService.addProblem(currentUserId(session), id, problemId));
    }

    @DeleteMapping("/problem-lists/{id}/problems/{problemId}")
    @Operation(summary = "从题单移除题目")
    public R<ProblemList> removeProblem(@PathVariable Long id, @PathVariable Long problemId,
                                        HttpSession session) {
        return R.ok("已移出题单", problemListService.removeProblem(currentUserId(session), id, problemId));
    }

    @PostMapping("/favorites/{problemId}")
    @Operation(summary = "收藏题目", description = "加入默认收藏夹，重复收藏保持幂等")
    public R<Map<String, Object>> favorite(@PathVariable Long problemId, HttpSession session) {
        ProblemList list = problemListService.favorite(currentUserId(session), problemId);
        return R.ok("收藏成功", favoriteData(list, problemId, true));
    }

    @DeleteMapping("/favorites/{problemId}")
    @Operation(summary = "取消收藏题目")
    public R<Map<String, Object>> unfavorite(@PathVariable Long problemId, HttpSession session) {
        ProblemList list = problemListService.unfavorite(currentUserId(session), problemId);
        return R.ok("已取消收藏", favoriteData(list, problemId, false));
    }

    @PostMapping("/problem-reports")
    @Operation(summary = "提交题目举报纠错")
    public R<ProblemReport> report(@RequestBody Map<String, Object> body, HttpSession session) {
        Long problemId = parseProblemId(body.get("problemId"));
        String type = body.get("type") == null ? null : String.valueOf(body.get("type"));
        String description = body.get("description") == null ? null : String.valueOf(body.get("description"));
        return R.ok("举报已提交", problemReportService.create(
                currentUserId(session), problemId, type, description));
    }

    private Long currentUserId(HttpSession session) {
        Object value = session == null ? null : session.getAttribute(AuthInterceptor.SESSION_USER);
        if (!(value instanceof User user) || user.getId() == null) {
            throw new UnauthorizedException();
        }
        return user.getId().longValue();
    }

    private Map<String, Object> favoriteData(ProblemList list, Long problemId, boolean favorited) {
        Map<String, Object> data = new HashMap<>();
        data.put("listId", list.getId());
        data.put("problemId", problemId);
        data.put("favorited", favorited);
        return data;
    }

    private Long parseProblemId(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "题目ID格式不正确");
        }
    }
}
