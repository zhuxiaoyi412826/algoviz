package com.algoviz.service;

import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.entity.PageResult;
import com.algoviz.entity.ProblemReport;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.ProblemReportMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ProblemReportService {
    private static final Set<String> TYPES = Set.of("DESCRIPTION", "TESTCASE", "SOLUTION", "OTHER");
    private static final Set<String> STATUSES = Set.of("PENDING", "RESOLVED", "REJECTED");

    private final ProblemReportMapper reportMapper;
    private final OJProblemMapper problemMapper;
    private final UserMessageService userMessageService;

    public ProblemReport create(Long userId, Long problemId, String type, String description) {
        if (problemId == null || problemMapper.getProblemById(problemId) == null) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }
        String normalizedType = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
        if (!TYPES.contains(normalizedType)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "举报类型仅支持 DESCRIPTION、TESTCASE、SOLUTION、OTHER");
        }
        String content = description == null ? "" : description.trim();
        if (content.length() < 5 || content.length() > 2000) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "问题描述长度应为5到2000个字符");
        }

        ProblemReport report = new ProblemReport();
        report.setProblemId(problemId);
        report.setUserId(userId);
        report.setType(normalizedType);
        report.setDescription(content);
        report.setStatus("PENDING");
        reportMapper.insert(report);
        return reportMapper.findById(report.getId());
    }

    public PageResult<ProblemReport> page(String status, Long problemId, String keyword, int page, int size) {
        String normalizedStatus = normalizeStatus(status, true);
        int safePage = Math.max(page, 1);
        int safeSize = size <= 0 ? 20 : Math.min(size, 100);
        String normalizedKeyword = keyword == null || keyword.trim().isEmpty() ? null : keyword.trim();
        int offset = (safePage - 1) * safeSize;
        List<ProblemReport> list = reportMapper.findByPage(
                normalizedStatus, problemId, normalizedKeyword, offset, safeSize);
        int total = reportMapper.countByConditions(normalizedStatus, problemId, normalizedKeyword);
        return new PageResult<>(list, total, safePage, safeSize);
    }

    public ProblemReport handle(Long id, String status, String adminReply, String handledBy) {
        ProblemReport report = reportMapper.findById(id);
        if (report == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "举报记录不存在");
        }
        String normalizedStatus = normalizeStatus(status, false);
        if ("PENDING".equals(normalizedStatus)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "处理状态仅支持 RESOLVED 或 REJECTED");
        }
        String reply = adminReply == null ? null : adminReply.trim();
        if (reply != null && reply.length() > 2000) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "处理回复不能超过2000个字符");
        }
        if (reply != null && reply.isEmpty()) {
            reply = null;
        }
        reportMapper.handle(id, normalizedStatus, reply, handledBy);
        com.algoviz.entity.OJProblem problem = problemMapper.getProblemById(report.getProblemId());
        userMessageService.notifyReportHandled(report.getUserId(), report.getProblemId(),
                problem == null ? "题目 " + report.getProblemId() : problem.getTitle(),
                normalizedStatus, reply);
        return reportMapper.findById(id);
    }

    private String normalizeStatus(String status, boolean allowEmpty) {
        String value = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (value.isEmpty() && allowEmpty) {
            return null;
        }
        if (!STATUSES.contains(value)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "举报状态仅支持 PENDING、RESOLVED、REJECTED");
        }
        return value;
    }
}
