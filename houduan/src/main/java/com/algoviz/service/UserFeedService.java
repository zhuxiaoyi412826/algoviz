package com.algoviz.service;

import com.algoviz.dto.interview.PageResult;
import com.algoviz.entity.OJProblem;
import com.algoviz.entity.OJSolution;
import com.algoviz.entity.User;
import com.algoviz.entity.UserFeed;
import com.algoviz.mapper.AlgorithmExamMapper;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.OJSolutionMapper;
import com.algoviz.mapper.SubmissionMapper;
import com.algoviz.mapper.UserFeedMapper;
import com.algoviz.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserFeedService {
    private static final Set<String> PUBLIC_AUDIT_STATUSES = Set.of("none", "logonly", "passed");

    private final UserFeedMapper feedMapper;
    private final OJSolutionMapper solutionMapper;
    private final OJProblemMapper problemMapper;
    private final SubmissionMapper submissionMapper;
    private final AlgorithmExamMapper algorithmExamMapper;
    private final UserMapper userMapper;

    public PageResult<UserFeed> feed(Long userId, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 20 : Math.min(pageSize, 50);
        List<UserFeed> list = feedMapper.findFeed(userId, (safePage - 1) * safeSize, safeSize);
        int total = feedMapper.countFeed(userId);
        return PageResult.of(list, total, safePage, safeSize);
    }

    public void publishSolution(Long solutionId) {
        if (solutionId == null) return;
        OJSolution solution = solutionMapper.selectById(solutionId);
        if (!isPublicSolution(solution)) return;

        UserFeed feed = new UserFeed();
        feed.setActorId(solution.getUserId());
        feed.setActorName(solution.getUsername());
        feed.setActorAvatar(solution.getAvatar());
        feed.setEventType("SOLUTION_PUBLISHED");
        feed.setTargetId(solution.getId());
        feed.setTitle(solution.getTitle());
        feed.setProblemId(solution.getProblemId());
        feedMapper.insertIgnore(feed);
    }

    public void recordFirstAc(String submissionId, Long userId, Long problemId) {
        if (submissionId == null || userId == null || problemId == null) return;
        if (algorithmExamMapper.findRecordIdBySubmissionId(submissionId) != null) return;
        if (submissionMapper.countNormalAcceptedExcept(userId, problemId, submissionId) > 0) return;

        OJProblem problem = problemMapper.getProblemById(problemId);
        User user = userMapper.findById(Math.toIntExact(userId));
        UserFeed feed = new UserFeed();
        feed.setActorId(userId);
        feed.setActorName(user == null ? "用户" + userId : user.getUsername());
        feed.setActorAvatar(user == null ? null : user.getAvatarUrl());
        feed.setEventType("PROBLEM_FIRST_AC");
        feed.setTargetId(problemId);
        feed.setTitle(problem == null ? "题目 " + problemId : problem.getTitle());
        feed.setProblemId(problemId);
        feedMapper.insertIgnore(feed);
    }

    private boolean isPublicSolution(OJSolution solution) {
        if (solution == null || !"PUBLISHED".equals(solution.getStatus())) return false;
        String auditStatus = solution.getAuditStatus() == null ? "none"
                : solution.getAuditStatus().toLowerCase(Locale.ROOT);
        return PUBLIC_AUDIT_STATUSES.contains(auditStatus);
    }
}
