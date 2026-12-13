package com.algoviz.commerce.service;

import com.algoviz.commerce.entity.MembershipRecord;
import com.algoviz.commerce.mapper.EntitlementMapper;
import com.algoviz.commerce.mapper.MembershipMapper;
import com.algoviz.entity.LearningPath;
import com.algoviz.entity.OJProblem;
import com.algoviz.mapper.LearningPathMapper;
import com.algoviz.mapper.OJProblemMapper;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Map;

@Service
public class EntitlementService {
    private final MembershipMapper membershipMapper;
    private final EntitlementMapper entitlementMapper;
    private final OJProblemMapper problemMapper;
    private final LearningPathMapper pathMapper;

    public EntitlementService(MembershipMapper membershipMapper, EntitlementMapper entitlementMapper,
                              OJProblemMapper problemMapper, LearningPathMapper pathMapper) {
        this.membershipMapper = membershipMapper;
        this.entitlementMapper = entitlementMapper;
        this.problemMapper = problemMapper;
        this.pathMapper = pathMapper;
    }

    public boolean isVip(Long userId) {
        return userId != null && membershipMapper.findActive(userId) != null;
    }

    public MembershipRecord activeMembership(Long userId) {
        return userId == null ? null : membershipMapper.findActive(userId);
    }

    public boolean hasProblemAccess(Long userId, Long problemId) {
        OJProblem problem = problemMapper.getProblemById(problemId);
        if (problem == null) return false;
        if (problem.getIsVip() == null || problem.getIsVip() == 0) return true;
        return isVip(userId) || (userId != null && entitlementMapper.countActive(userId,"PROBLEM",problemId)>0);
    }

    public boolean hasPathAccess(Long userId, Long pathId) {
        Map<String,Object> path = pathMapper.findPublishedPath(pathId);
        if (path == null) return false;
        Object vip = path.get("isVip");
        boolean vipRequired = vip instanceof Boolean ? (Boolean) vip : vip != null && ((Number) vip).intValue() != 0;
        if (!vipRequired) return true;
        return isVip(userId) || (userId != null && entitlementMapper.countActive(userId,"PATH",pathId)>0);
    }

    public void requireProblemAccess(Long userId, Long problemId) {
        if (!hasProblemAccess(userId,problemId)) throw new IllegalStateException("该题为会员内容，请开通会员或单独解锁");
    }

    public void requirePathAccess(Long userId, Long pathId) {
        if (!hasPathAccess(userId,pathId)) throw new IllegalStateException("该题单为会员内容，请开通会员或单独解锁");
    }

    public void requireVip(Long userId, String feature) {
        if (!isVip(userId)) throw new IllegalStateException(feature+"为会员权益，请先开通会员");
    }

    public List<Map<String,Object>> userEntitlements(Long userId) {
        return entitlementMapper.findByUser(userId);
    }
}
