package com.algoviz.controller;

import com.algoviz.commerce.CommerceSession;
import com.algoviz.commerce.service.EntitlementService;
import com.algoviz.config.AuthInterceptor;
import com.algoviz.entity.OJProblem;
import com.algoviz.entity.Submission;
import com.algoviz.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import com.algoviz.entity.TestCase;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.SubmissionMapper;
import com.algoviz.mapper.TestCaseMapper;
import com.algoviz.service.SubmissionJudgeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/submissions")
@Tag(name = "提交管理", description = "OJ题目提交相关接口")
public class SubmissionController {

    private static final Logger logger = LoggerFactory.getLogger(SubmissionController.class);

    @Autowired
    private SubmissionMapper submissionMapper;

    @Autowired
    private OJProblemMapper problemMapper;

    @Autowired
    private TestCaseMapper testCaseMapper;

    @Autowired
    private SubmissionJudgeService submissionJudgeService;

    @Autowired
    private EntitlementService entitlementService;

    @GetMapping
    @Operation(summary = "获取提交列表", description = "获取所有提交记录（管理后台使用）")
    public Map<String, Object> getAllSubmissions(
            @RequestParam(required = false) Long problemId,
            @RequestParam(required = false) String status) {

        logger.info("获取提交列表 - 题目ID: {}, 状态: {}", problemId, status);

        Map<String, Object> result = new HashMap<>();
        List<Submission> submissions;

        if (problemId != null) {
            submissions = submissionMapper.getSubmissionsByProblemId(problemId);
        } else if (status != null && !status.isEmpty()) {
            submissions = submissionMapper.getSubmissionsByStatus(status);
        } else {
            submissions = submissionMapper.getAllSubmissions();
        }

        result.put("success", true);
        result.put("submissions", submissions);
        result.put("count", submissions.size());

        return result;
    }

    @GetMapping("/user/{userId}")
    @Operation(summary = "获取用户提交", description = "根据用户ID获取提交记录")
    public Map<String, Object> getSubmissionsByUserId(@PathVariable Long userId) {
        logger.info("获取用户提交：{}", userId);

        Map<String, Object> result = new HashMap<>();
        List<Submission> submissions = submissionMapper.getSubmissionsByUserId(userId);

        result.put("success", true);
        result.put("submissions", submissions);

        return result;
    }

    @GetMapping("/{submissionId}")
    @Operation(summary = "获取提交详情", description = "根据提交ID获取提交详情")
    public Map<String, Object> getSubmissionById(@PathVariable String submissionId) {
        logger.info("获取提交详情：{}", submissionId);

        Map<String, Object> result = new HashMap<>();
        Submission submission = submissionMapper.getSubmissionById(submissionId);

        if (submission != null) {
            result.put("success", true);
            result.put("submission", submission);
        } else {
            result.put("success", false);
            result.put("message", "提交记录不存在");
        }

        return result;
    }

    @GetMapping("/testcases/{problemId}")
    @Operation(summary = "获取题目测试用例", description = "根据题目ID获取测试用例")
    public Map<String, Object> getTestCases(@PathVariable Long problemId, HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        if (!entitlementService.hasProblemAccess(CommerceSession.userId(request), problemId)) {
            result.put("success", false);
            result.put("locked", true);
            result.put("message", "该题测试用例仅对会员或已解锁用户开放");
            return result;
        }
        List<TestCase> testCases = testCaseMapper.findByProblemId(String.valueOf(problemId));
        result.put("success", true);
        result.put("testCases", testCases);
        result.put("count", testCases.size());
        return result;
    }

    @PostMapping("/run")
    @Operation(summary = "运行代码（测试）", description = "前端运行代码测试，使用第一个测试用例")
    public Map<String, Object> runCode(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();

        try {
            Long problemId = ((Number) body.get("problemId")).longValue();
            String code = (String) body.get("code");
            String language = (String) body.get("language");
            String input = (String) body.get("input");

            OJProblem problem = problemMapper.getProblemById(problemId);
            if (problem == null) {
                result.put("success", false);
                result.put("message", "题目不存在");
                return result;
            }
            entitlementService.requireProblemAccess(CommerceSession.userId(request), problemId);

            if (input == null || input.isEmpty()) {
                List<TestCase> testCases = testCaseMapper.findByProblemId(String.valueOf(problemId));
                if (!testCases.isEmpty()) {
                    input = testCases.get(0).getInput();
                }
            }

            Map<String, Object> runResult = submissionJudgeService.executeJavaCode(code, input, problemId);
            result.put("success", true);
            result.put("output", runResult.get("output"));
            result.put("error", runResult.get("error"));
            result.put("status", runResult.get("status"));
            result.put("runtime", runResult.get("runtime"));
            result.put("compileError", runResult.get("compileError"));
        } catch (Exception e) {
            logger.error("运行代码失败", e);
            result.put("success", false);
            result.put("message", "运行失败：" + e.getMessage());
        }

        return result;
    }

    @PostMapping
    @Operation(summary = "提交代码", description = "用户提交代码进行判题")
    public Map<String, Object> submitCode(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        logger.info("用户提交代码");

        Map<String, Object> result = new HashMap<>();
        try {
            Long problemId = ((Number) body.get("problemId")).longValue();
            Long userId = CommerceSession.requireUserId(request);
            User user = (User) request.getSession(false).getAttribute(AuthInterceptor.SESSION_USER);
            String code = (String) body.get("code");
            String language = (String) body.get("language");
            String username = user.getUsername();

            OJProblem problem = problemMapper.getProblemById(problemId);
            if (problem == null) {
                result.put("success", false);
                result.put("message", "题目不存在");
                return result;
            }
            entitlementService.requireProblemAccess(userId, problemId);

            Submission submission = submissionJudgeService.createPendingSubmission(
                    problem, userId, username, code, language);
            submissionJudgeService.judgeAsync(submission.getSubmissionId(), problem, code, userId);

            result.put("success", true);
            result.put("message", "提交成功");
            result.put("submissionId", submission.getSubmissionId());
        } catch (Exception e) {
            logger.error("提交代码失败", e);
            result.put("success", false);
            result.put("message", "提交失败：" + e.getMessage());
        }

        return result;
    }

    @DeleteMapping("/{submissionId}")
    @Operation(summary = "删除提交", description = "管理员删除提交记录")
    public Map<String, Object> deleteSubmission(@PathVariable String submissionId) {
        logger.info("删除提交：{}", submissionId);

        Map<String, Object> result = new HashMap<>();
        try {
            Submission submission = submissionMapper.getSubmissionById(submissionId);
            if (submission == null) {
                result.put("success", false);
                result.put("message", "提交记录不存在");
                return result;
            }

            submissionMapper.deleteSubmission(submissionId);
            result.put("success", true);
            result.put("message", "删除成功");
        } catch (Exception e) {
            logger.error("删除提交失败", e);
            result.put("success", false);
            result.put("message", "删除失败：" + e.getMessage());
        }

        return result;
    }

    @GetMapping("/stats/user/{userId}")
    @Operation(summary = "用户提交统计", description = "获取用户提交统计信息")
    public Map<String, Object> getUserStats(@PathVariable Long userId) {
        logger.info("获取用户提交统计：{}", userId);

        Map<String, Object> result = new HashMap<>();
        int total = submissionMapper.countByUserId(userId);
        int ac = submissionMapper.countACByUserId(userId);

        result.put("success", true);
        result.put("totalSubmissions", total);
        result.put("acCount", ac);
        result.put("acRate", total > 0 ? String.format("%.2f%%", (double) ac / total * 100) : "0%");

        return result;
    }

    @GetMapping("/stats/problem/{problemId}")
    @Operation(summary = "题目提交统计", description = "获取题目提交统计信息")
    public Map<String, Object> getProblemStats(@PathVariable Long problemId) {
        logger.info("获取题目提交统计：{}", problemId);

        Map<String, Object> result = new HashMap<>();
        int total = submissionMapper.countByProblemId(problemId);
        result.put("success", true);
        result.put("totalSubmissions", total);
        return result;
    }
}
