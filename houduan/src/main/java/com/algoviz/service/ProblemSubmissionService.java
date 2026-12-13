package com.algoviz.service;

import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.dto.interview.PageResult;
import com.algoviz.entity.InterviewProblem;
import com.algoviz.entity.OJProblem;
import com.algoviz.entity.ProblemSubmission;
import com.algoviz.mapper.InterviewProblemMapper;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.ProblemSubmissionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 用户题目投稿与后台审核。
 * 审核通过后把题面写入对应题库（下线草稿状态），并给投稿用户发送站内信。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProblemSubmissionService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ProblemSubmissionMapper submissionMapper;
    private final OJProblemMapper ojProblemMapper;
    private final InterviewProblemMapper interviewProblemMapper;
    private final OJProblemService ojProblemService;
    private final UserMessageService userMessageService;

    public ProblemSubmission submit(ProblemSubmission submission, Long userId, String username) {
        if (submission == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "投稿内容不能为空");
        }
        String type = normalizeType(submission.getType());
        String title = trim(submission.getTitle());
        if (title.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请填写题目标题");
        }
        if (title.length() > 200) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "题目标题不能超过 200 个字符");
        }
        String description = trim(submission.getDescription());
        if (description.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请填写题目描述");
        }

        submission.setType(type);
        submission.setTitle(title);
        submission.setDifficulty(normalizeDifficulty(submission.getDifficulty()));
        submission.setTags(trimToNull(submission.getTags()));
        submission.setCategory("INTERVIEW".equals(type) ? trimToNull(submission.getCategory()) : null);
        submission.setDescription(description);
        submission.setInputFormat(trimToNull(submission.getInputFormat()));
        submission.setOutputFormat(trimToNull(submission.getOutputFormat()));
        submission.setCodeTemplate("OJ".equals(type) ? trimToNull(submission.getCodeTemplate()) : null);
        submission.setSolution("INTERVIEW".equals(type) ? trimToNull(submission.getSolution()) : null);
        submission.setUserId(userId);
        submission.setUsername(username);
        submission.setStatus("PENDING");
        submissionMapper.insert(submission);
        return submission;
    }

    public PageResult<ProblemSubmission> adminList(String type, String status, String keyword, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 20 : Math.min(pageSize, 100);
        String normalizedType = normalizeTypeOrNull(type);
        String normalizedStatus = normalizeStatusOrNull(status);
        String safeKeyword = trimToNull(keyword);
        int offset = (safePage - 1) * safeSize;
        List<ProblemSubmission> list = submissionMapper.selectPage(normalizedType, normalizedStatus, safeKeyword, offset, safeSize);
        int total = submissionMapper.countPage(normalizedType, normalizedStatus, safeKeyword);
        return PageResult.of(list, total, safePage, safeSize);
    }

    @Transactional
    public ProblemSubmission pass(Long id, String adminId) {
        ProblemSubmission submission = requirePending(id);
        Long targetId = "OJ".equals(submission.getType())
                ? createOjProblem(submission, adminId)
                : createInterviewProblem(submission, adminId);
        submissionMapper.updateReview(id, "PASSED", null, adminId, targetId);
        submission.setStatus("PASSED");
        submission.setReviewedBy(adminId);
        submission.setTargetId(targetId);

        String typeLabel = "OJ".equals(submission.getType()) ? "OJ 题目" : "面试题目";
        userMessageService.push(submission.getUserId(), "SYSTEM", "题目投稿审核通过",
                "你投稿的" + typeLabel + "「" + submission.getTitle() + "」已通过审核，已加入题库草稿，管理员校对并补充测试用例后将上线。",
                "/pages/profile.html");
        return submission;
    }

    public ProblemSubmission reject(Long id, String adminId, String comment) {
        ProblemSubmission submission = requirePending(id);
        String safeComment = trimToNull(comment);
        if (safeComment != null && safeComment.length() > 1000) {
            safeComment = safeComment.substring(0, 1000);
        }
        submissionMapper.updateReview(id, "REJECTED", safeComment, adminId, null);
        submission.setStatus("REJECTED");
        submission.setReviewedBy(adminId);
        submission.setReviewComment(safeComment);

        String typeLabel = "OJ".equals(submission.getType()) ? "OJ 题目" : "面试题目";
        String reason = safeComment == null ? "未填写具体原因" : safeComment;
        userMessageService.push(submission.getUserId(), "SYSTEM", "题目投稿未通过",
                "你投稿的" + typeLabel + "「" + submission.getTitle() + "」未通过审核。\n审核意见：" + reason,
                "/pages/profile.html");
        return submission;
    }

    private ProblemSubmission requirePending(Long id) {
        ProblemSubmission submission = submissionMapper.selectById(id);
        if (submission == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "投稿记录不存在");
        }
        if (!"PENDING".equals(submission.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "该投稿已审核，不能重复处理");
        }
        return submission;
    }

    private Long createOjProblem(ProblemSubmission submission, String adminId) {
        OJProblem problem = new OJProblem();
        problem.setProblemNo(ojProblemService.generateNextProblemNo());
        problem.setTitle(submission.getTitle());
        problem.setDifficulty(submission.getDifficulty());
        problem.setTags(submission.getTags());
        problem.setCompanies("");
        problem.setDescription(submission.getDescription());
        problem.setTemplate(submission.getCodeTemplate());
        problem.setStatus("INACTIVE");
        problem.setIsVip(0);
        problem.setPriceCash(0);
        problem.setPriceCoin(0);
        problem.setSubmissionCount(0);
        problem.setAcceptedCount(0);
        problem.setAcRate(0.0);
        String now = LocalDateTime.now().format(DATE_TIME);
        problem.setCreatedAt(now);
        problem.setUpdatedAt(now);
        ojProblemMapper.insertProblem(problem);
        log.info("[problem-submission] 投稿通过并生成 OJ 题目草稿: submissionId={}, problemId={}, admin={}",
                submission.getId(), problem.getId(), adminId);
        return problem.getId();
    }

    private Long createInterviewProblem(ProblemSubmission submission, String adminId) {
        InterviewProblem problem = new InterviewProblem();
        long maxNo = interviewProblemMapper.getMaxNumericProblemNo();
        problem.setProblemNo(String.format("MS%04d", maxNo + 1));
        problem.setTitle(submission.getTitle());
        problem.setDifficulty(submission.getDifficulty());
        problem.setTags(submission.getTags());
        problem.setCategory(submission.getCategory());
        problem.setDescription(submission.getDescription());
        problem.setInputFormat(submission.getInputFormat());
        problem.setOutputFormat(submission.getOutputFormat());
        problem.setSolution(submission.getSolution() == null ? "" : submission.getSolution());
        problem.setStatus("INACTIVE");
        problem.setIsFrequent(0);
        problem.setCreatedBy("USER_SUBMISSION:" + (submission.getUsername() == null ? submission.getUserId() : submission.getUsername()));
        problem.setUpdatedBy(adminId);
        interviewProblemMapper.insert(problem);
        log.info("[problem-submission] 投稿通过并生成面试题目草稿: submissionId={}, problemId={}, admin={}",
                submission.getId(), problem.getId(), adminId);
        return problem.getId();
    }

    private String normalizeType(String type) {
        String value = type == null ? "" : type.trim().toUpperCase();
        if (!"OJ".equals(value) && !"INTERVIEW".equals(value)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "投稿类型仅支持 OJ 或 INTERVIEW");
        }
        return value;
    }

    private String normalizeTypeOrNull(String type) {
        String value = type == null ? "" : type.trim().toUpperCase();
        if ("OJ".equals(value) || "INTERVIEW".equals(value)) return value;
        return null;
    }

    private String normalizeDifficulty(String difficulty) {
        String value = difficulty == null ? "" : difficulty.trim().toLowerCase();
        if ("easy".equals(value) || "medium".equals(value) || "hard".equals(value)) return value;
        return "medium";
    }

    private String normalizeStatusOrNull(String status) {
        String value = status == null ? "" : status.trim().toUpperCase();
        if ("PENDING".equals(value) || "PASSED".equals(value) || "REJECTED".equals(value)) return value;
        return null;
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
