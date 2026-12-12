package com.algoviz.service;

import com.algoviz.commerce.service.CoinAccountService;
import com.algoviz.entity.OJProblem;
import com.algoviz.entity.Submission;
import com.algoviz.entity.TestCase;
import com.algoviz.mapper.AlgorithmExamMapper;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.SubmissionMapper;
import com.algoviz.mapper.TestCaseMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class SubmissionJudgeService {

    private static final Logger logger = LoggerFactory.getLogger(SubmissionJudgeService.class);
    private static final int TIME_LIMIT_MS = 5000;
    private static final int MEMORY_LIMIT_MB = 256;

    @Autowired
    private SubmissionMapper submissionMapper;
    @Autowired
    private OJProblemMapper problemMapper;
    @Autowired
    private TestCaseMapper testCaseMapper;
    @Autowired
    private ProblemVersionService problemVersionService;
    @Autowired
    private GrowthPlanService growthPlanService;
    @Autowired
    private LearningCenterService learningCenterService;
    @Autowired
    private UserMessageService userMessageService;
    @Autowired
    private UserExpService userExpService;
    @Autowired
    private AlgorithmExamMapper algorithmExamMapper;
    @Autowired
    private UserFeedService userFeedService;
    @Autowired
    private CoinAccountService coinAccountService;

    public Submission createPendingSubmission(OJProblem problem, Long userId, String username,
                                               String code, String language) {
        Submission submission = new Submission();
        submission.setSubmissionId("SUB" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 8));
        submission.setProblemId(problem.getId());
        submission.setProblemVersionId(problemVersionService.ensureCurrentVersion(problem.getId()).getId());
        submission.setProblemTitle(problem.getTitle());
        submission.setUserId(userId);
        submission.setUsername(username);
        submission.setCode(code);
        submission.setLanguage(language);
        submission.setStatus("PENDING");
        submission.setSubmitTime(LocalDateTime.now());
        submissionMapper.insertSubmission(submission);
        return submission;
    }

    public void judgeAsync(String submissionId, OJProblem problem, String code, Long userId) {
        new Thread(() -> {
            try {
                Long problemId = problem.getId();
                List<TestCase> testCases = testCaseMapper.findByProblemId(String.valueOf(problemId));

                if (testCases.isEmpty()) {
                    logger.warn("题目 {} 没有测试用例，使用默认判题", problemId);
                    submissionMapper.updateSubmissionStatus(submissionId, "AC", 100, 5000, null, "无测试用例，默认通过");
                    recordAcceptedIfNeeded(submissionId, userId, problemId, "AC");
                    return;
                }

                int passedCount = 0;
                long totalRuntime = 0;
                long maxMemory = 0;
                StringBuilder judgeLog = new StringBuilder();
                String finalStatus = "AC";

                for (int i = 0; i < testCases.size(); i++) {
                    TestCase tc = testCases.get(i);
                    String input = tc.getInput();
                    String expectedOutput = tc.getOutput();
                    Map<String, Object> runResult = executeJavaCode(code, input, problemId);

                    String tcStatus = (String) runResult.get("status");
                    String actualOutput = (String) runResult.get("output");
                    String error = (String) runResult.get("error");
                    long runtime = runResult.get("runtime") != null ? ((Number) runResult.get("runtime")).longValue() : 0;
                    long memory = runResult.get("memory") != null ? ((Number) runResult.get("memory")).longValue() : 0;
                    totalRuntime += runtime;
                    maxMemory = Math.max(maxMemory, memory);

                    if ("CE".equals(tcStatus)) {
                        finalStatus = "CE";
                        judgeLog.append("测试用例 #").append(i + 1).append(": 编译错误\n");
                        break;
                    }
                    if ("RE".equals(tcStatus)) {
                        finalStatus = "RE";
                        judgeLog.append("测试用例 #").append(i + 1).append(": 运行时错误 - ").append(error).append("\n");
                        break;
                    }
                    if ("TLE".equals(tcStatus)) {
                        finalStatus = "TLE";
                        judgeLog.append("测试用例 #").append(i + 1).append(": 超时\n");
                        break;
                    }

                    if (actualOutput != null && expectedOutput != null) {
                        String normalizedActual = actualOutput.trim().replaceAll("\\s+", " ");
                        String normalizedExpected = expectedOutput.trim().replaceAll("\\s+", " ");
                        if (normalizedActual.equals(normalizedExpected)) {
                            passedCount++;
                            judgeLog.append("测试用例 #").append(i + 1).append(": 通过\n");
                        } else {
                            finalStatus = "WA";
                            judgeLog.append("测试用例 #").append(i + 1).append(": 答案错误\n");
                            judgeLog.append("  期望: ").append(normalizedExpected).append("\n");
                            judgeLog.append("  实际: ").append(normalizedActual).append("\n");
                        }
                    } else {
                        finalStatus = "WA";
                        judgeLog.append("测试用例 #").append(i + 1).append(": 输出为空\n");
                    }
                }

                int avgRuntime = testCases.size() > 0 ? (int) (totalRuntime / testCases.size()) : 0;
                int usedMemory = (int) maxMemory;
                String errorMessage = "AC".equals(finalStatus) ? null : judgeLog.toString();
                submissionMapper.updateSubmissionStatus(submissionId, finalStatus, avgRuntime, usedMemory,
                        errorMessage, judgeLog.toString());
                recordAcceptedIfNeeded(submissionId, userId, problem.getId(), finalStatus);
                userMessageService.notifyRepeatedFailures(userId, problem.getId(), problem.getTitle(), finalStatus);
                logger.info("判题完成 - {}: {}, 通过 {}/{}", submissionId, finalStatus, passedCount, testCases.size());
            } catch (Exception e) {
                logger.error("判题失败", e);
                submissionMapper.updateSubmissionStatus(submissionId, "RE", 0, 0, e.getMessage(), "判题系统错误: " + e.getMessage());
            } finally {
                try {
                    algorithmExamMapper.recalculateBySubmissionId(submissionId);
                } catch (Exception examError) {
                    logger.error("算法考试成绩回写失败 - submissionId={}", submissionId, examError);
                }
                try {
                    problemMapper.refreshStatistics(problem.getId());
                } catch (Exception statsError) {
                    logger.error("题目统计回写失败 - problemId={}", problem.getId(), statsError);
                }
            }
        }).start();
    }

    private void recordAcceptedIfNeeded(String submissionId, Long userId, Long problemId, String finalStatus) {
        if (userId == null || (!"AC".equals(finalStatus) && !"Accepted".equals(finalStatus))) {
            return;
        }
        try {
            growthPlanService.recordAccepted(userId, problemId);
        } catch (Exception growthError) {
            logger.error("AC成长回写失败 - submissionId={}, userId={}, problemId={}",
                    submissionId, userId, problemId, growthError);
        }
        try {
            userExpService.grantSubmitAccepted(userId, problemId);
        } catch (Exception expError) {
            logger.error("AC经验发放失败 - submissionId={}, userId={}, problemId={}",
                    submissionId, userId, problemId, expError);
        }
        try {
            coinAccountService.grantFirstAc(userId, problemId);
        } catch (Exception coinError) {
            logger.error("首次AC金币发放失败 - submissionId={}, userId={}, problemId={}",
                    submissionId, userId, problemId, coinError);
        }
        try {
            userFeedService.recordFirstAc(submissionId, userId, problemId);
        } catch (Exception feedError) {
            logger.error("首次AC动态生成失败 - submissionId={}, userId={}, problemId={}",
                    submissionId, userId, problemId, feedError);
        }
        try {
            learningCenterService.markAccepted(userId, problemId);
        } catch (Exception learningError) {
            logger.error("学习计划进度回写失败 - submissionId={}, userId={}, problemId={}",
                    submissionId, userId, problemId, learningError);
        }
    }

    public Map<String, Object> executeJavaCode(String userCode, String input, Long problemId) {
        Map<String, Object> result = new HashMap<>();
        Path tempDir = null;

        try {
            tempDir = Files.createTempDirectory("oj_judge_");
            Path javaFile = tempDir.resolve("Main.java");
            Files.writeString(javaFile, userCode);

            ProcessBuilder compilePB = new ProcessBuilder("javac", "-encoding", "UTF-8", "Main.java");
            compilePB.directory(tempDir.toFile());
            compilePB.redirectErrorStream(true);
            Process compileProcess = compilePB.start();
            boolean compileDone = compileProcess.waitFor(TIME_LIMIT_MS / 2, TimeUnit.MILLISECONDS);

            if (!compileDone) {
                compileProcess.destroy();
                result.put("status", "CE");
                result.put("compileError", "编译超时");
                result.put("error", "编译超时");
                result.put("output", "");
                result.put("runtime", 0);
                result.put("memory", 0);
                return result;
            }

            int compileExitCode = compileProcess.exitValue();
            String compileOutput = new String(compileProcess.getInputStream().readAllBytes());
            if (compileExitCode != 0) {
                result.put("status", "CE");
                result.put("compileError", compileOutput);
                result.put("error", "编译错误");
                result.put("output", "");
                result.put("runtime", 0);
                result.put("memory", 0);
                return result;
            }

            long runStart = System.currentTimeMillis();
            String inputStr = input != null ? input : "";
            List<String> cmd = new ArrayList<>();
            cmd.add("java");
            cmd.add("-Xmx" + MEMORY_LIMIT_MB + "m");
            cmd.add("-Xss1m");
            cmd.add("-Djava.security.manager=allow");
            cmd.add("Main");
            if (!inputStr.isEmpty()) {
                cmd.add(inputStr);
            }

            ProcessBuilder runPB = new ProcessBuilder(cmd);
            runPB.directory(tempDir.toFile());
            runPB.redirectErrorStream(false);
            Process runProcess = runPB.start();
            // 同时兼容现有命令行参数输入和 Scanner/System.in 标准输入。
            try (OutputStream stdin = runProcess.getOutputStream()) {
                if (!inputStr.isEmpty()) {
                    stdin.write(inputStr.getBytes(StandardCharsets.UTF_8));
                    stdin.flush();
                }
            } catch (IOException e) {
                logger.debug("程序已退出或未读取标准输入 - problemId={}", problemId);
            }
            boolean runDone = runProcess.waitFor(TIME_LIMIT_MS, TimeUnit.MILLISECONDS);
            long runTime = System.currentTimeMillis() - runStart;

            if (!runDone) {
                runProcess.destroyForcibly();
                result.put("status", "TLE");
                result.put("error", "运行超时");
                result.put("output", "");
                result.put("runtime", TIME_LIMIT_MS);
                result.put("memory", 0);
                return result;
            }

            int runExitCode = runProcess.exitValue();
            String runOutput = new String(runProcess.getInputStream().readAllBytes());
            String runError = new String(runProcess.getErrorStream().readAllBytes());
            if (runExitCode != 0) {
                result.put("status", "RE");
                result.put("error", runError);
                result.put("output", runOutput);
                result.put("runtime", (int) runTime);
                result.put("memory", 0);
                return result;
            }

            result.put("status", "SUCCESS");
            result.put("output", runOutput);
            result.put("error", null);
            result.put("runtime", (int) runTime);
            result.put("memory", 0);
        } catch (Exception e) {
            logger.error("执行代码失败", e);
            result.put("status", "RE");
            result.put("error", e.getMessage());
            result.put("output", "");
            result.put("runtime", 0);
            result.put("memory", 0);
        } finally {
            if (tempDir != null) {
                try {
                    Files.walk(tempDir)
                            .sorted(Comparator.reverseOrder())
                            .map(Path::toFile)
                            .forEach(File::delete);
                } catch (IOException e) {
                    logger.warn("清理临时目录失败", e);
                }
            }
        }
        return result;
    }
}
