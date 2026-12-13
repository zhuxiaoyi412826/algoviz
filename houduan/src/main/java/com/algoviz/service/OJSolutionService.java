package com.algoviz.service;

import com.algoviz.commerce.service.CoinAccountService;
import com.algoviz.audit.AuditDetectService;
import com.algoviz.audit.AuditLogEntry;
import com.algoviz.audit.AuditLogService;
import com.algoviz.audit.DfaTrie;
import com.algoviz.audit.DetectResult;
import com.algoviz.audit.SensitiveWordService;
import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.dto.interview.PageResult;
import com.algoviz.entity.OJProblem;
import com.algoviz.entity.OJSolution;
import com.algoviz.entity.OJSolutionIncentive;
import com.algoviz.entity.OJSolutionLike;
import com.algoviz.entity.OJSolutionReport;
import com.algoviz.entity.Submission;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.OJSolutionIncentiveMapper;
import com.algoviz.mapper.OJSolutionLikeMapper;
import com.algoviz.mapper.OJSolutionMapper;
import com.algoviz.mapper.OJSolutionReportMapper;
import com.algoviz.mapper.SubmissionMapper;
import com.algoviz.mapper.UserFollowMapper;
import com.algoviz.common.util.DebugLogger;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * OJ 题解服务：
 * - 发布题解：先检测（BLOCK 拒绝 / MEDIUM pending / LOW 放行），再入库 + 审计日志
 * - 查询题解：返回屏蔽版（敏感词 *** 替换），原文只在用户编辑自己的题解时返回
 * - 点赞：去重表，toggle 模式
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OJSolutionService {

    private final OJSolutionMapper solutionMapper;
    private final OJSolutionLikeMapper likeMapper;
    private final SubmissionMapper submissionMapper;
    private final AuditDetectService auditDetectService;
    private final AuditLogService auditLogService;
    private final SensitiveWordService wordService;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final UserExpService userExpService;
    private final OJProblemMapper problemMapper;
    private final OJSolutionReportMapper reportMapper;
    private final OJSolutionIncentiveMapper incentiveMapper;
    private final UserFollowMapper followMapper;
    private final UserMessageService userMessageService;
    private final UserFeedService userFeedService;
    private final CoinAccountService coinAccountService;

    // ==================== 后台审核列表 Redis 缓存（TTL=2h，与 Sa-Token 同步过期） ====================
    private static final String SOL_CACHE_PREFIX = "algovize:admin:sol:list";
    private static final long SOL_CACHE_TTL_HOURS = 2;

    private String buildSolCacheKey(String keyword, String auditStatus, int page, int pageSize) {
        String kw  = (keyword == null || keyword.isEmpty()) ? "_" : keyword;
        String as  = (auditStatus == null || auditStatus.isEmpty()) ? "_" : auditStatus;
        return SOL_CACHE_PREFIX + ":" + kw + ":" + as + ":" + page + ":" + pageSize;
    }

    /** 清除所有题解列表缓存（审核通过/驳回后调用） */
    private void evictSolListCache() {
        try {
            Set<String> keys = redis.keys(SOL_CACHE_PREFIX + ":*");
            if (keys != null && !keys.isEmpty()) {
                redis.delete(keys);
            }
        } catch (Exception e) {
            log.warn("题解列表缓存清除失败", e);
        }
    }

    // ==================== 发布题解 ====================

    @Transactional
    public PublishResult publish(OJSolution s) {
        // 调试日志
        DebugLogger.log("OJSolutionService.publish", "userId=" + s.getUserId() + 
            ", username=" + s.getUsername() + ", avatar=" + s.getAvatar());
        
        // 检测内容：标题 + 思路 + 解题过程做敏感词检测，代码单独做危险代码规则检测
        String proseText = safe(s.getIdea()) + "\n" + safe(s.getProcess());
        DetectResult d = auditDetectService.detect("OJ_SOL", safe(s.getCodeLang()),
                s.getTitle(), proseText, safe(s.getCode()));

        // BLOCK（高危）：拒绝发布，不入库
        if ("BLOCK".equals(d.getPreCheck())) {
            logAudit(s, d, "blocked");
            return new PublishResult(false, "内容包含违规信息，请修改后重新发布",
                    d.getRiskLevel(), d.getAuditStatus(), null);
        }

        // 查是否已 AC 该题
        boolean passed = checkUserPassed(s.getProblemId(), s.getUserId());
        s.setIsPassed(passed ? 1 : 0);

        // 查是否已有题解（同一用户同一题只允许一篇，更新而非新增）
        OJSolution existing = solutionMapper.selectByUserAndProblem(s.getUserId(), s.getProblemId());
        if (existing != null) {
            s.setId(existing.getId());
            s.setAuditStatus(d.getAuditStatus());
            s.setRiskLevel(d.getRiskLevel());
            s.setDetectSummary(buildSummary(d));
            solutionMapper.updateById(s);
            solutionMapper.updateAuditStatus(s.getId(), s.getAuditStatus(),
                    s.getRiskLevel(), s.getDetectSummary());
            userFeedService.publishSolution(existing.getId());
            logAudit(s, d, d.getAuditStatus());
            return new PublishResult(true, "题解已更新",
                    d.getRiskLevel(), d.getAuditStatus(), existing.getId());
        }

        // 新增
        s.setLikeCount(0);
        s.setViewCount(0);
        s.setCommentCount(0);
        s.setIsFeatured(0);
        s.setAuditStatus(d.getAuditStatus());
        s.setRiskLevel(d.getRiskLevel());
        s.setDetectSummary(buildSummary(d));
        s.setStatus("PUBLISHED");
        
        // 调试日志 - 插入前
        DebugLogger.log("OJSolutionService.publish", "insert前: userId=" + s.getUserId() + 
            ", username=" + s.getUsername() + ", avatar=" + s.getAvatar() +
            ", problemId=" + s.getProblemId());
        
        solutionMapper.insert(s);
        userFeedService.publishSolution(s.getId());
        
        // 调试日志 - 插入后
        DebugLogger.log("OJSolutionService.publish", "insert后: id=" + s.getId());

        // 发布题解经验：同一篇题解只加一次
        try {
            userExpService.grantSolution(s.getUserId(), s.getId());
        } catch (Exception e) {
            log.warn("题解经验发放失败: userId={}, solutionId={}, message={}",
                    s.getUserId(), s.getId(), e.getMessage());
        }
        coinAccountService.grantSolution(s.getUserId(), s.getId());

        logAudit(s, d, d.getAuditStatus());
        return new PublishResult(true, "题解发布成功",
                d.getRiskLevel(), d.getAuditStatus(), s.getId());
    }

    /** 查用户是否已 AC 该题 */
    private boolean checkUserPassed(Long problemId, Long userId) {
        try {
            List<Submission> subs = submissionMapper.findByUserIdAndProblemId(userId, problemId);
            if (subs == null) return false;
            return subs.stream().anyMatch(s -> "AC".equalsIgnoreCase(s.getStatus()));
        } catch (Exception e) {
            return false;
        }
    }

    // ==================== 查询（屏蔽版） ====================

    /** 用户侧：题解列表（精简版，无需DFA屏蔽，不查询大字段） */
    public PageResult<OJSolution> listPublished(Long problemId, String sort, String tag, String language,
                                                int page, int pageSize, Long currentUserId) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 50);
        String normalizedSort = normalizeSort(sort);
        String normalizedTag = trimToNull(tag);
        String normalizedLanguage = trimToNull(language);
        int total = solutionMapper.countPublished(problemId, normalizedTag, normalizedLanguage,
                normalizedSort, currentUserId);
        List<OJSolution> list = solutionMapper.selectPublishedBrief(problemId, normalizedTag,
                normalizedLanguage, normalizedSort, currentUserId,
                (safePage - 1) * safeSize, safeSize);
        return PageResult.of(list, total, safePage, safeSize);
    }

    public Map<String, Object> filters(Long problemId) {
        OJProblem problem = problemMapper.getProblemByNo(String.valueOf(problemId));
        if (problem == null) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("tags", parseTags(problem.getTags()));
        data.put("languages", solutionMapper.selectPublishedLanguages(problemId));
        return data;
    }

    /** 题解详情（屏蔽版） */
    public OJSolution getDetail(Long id, Long currentUserId) {
        OJSolution s = solutionMapper.selectById(id);
        if (!isPublicVisible(s) && !isOwnPending(s, currentUserId)) return null;
        solutionMapper.incrementViewCount(id);
        s.setViewCount((s.getViewCount() != null ? s.getViewCount() : 0) + 1);
        applyMask(s);
        s.setDislikeCount(likeMapper.countByTarget("SOLUTION_DISLIKE", id));
        s.setFollowerCount(followMapper.countFollowers(s.getUserId()));
        s.setFollowing(currentUserId != null
                && followMapper.find(currentUserId, s.getUserId()) != null);
        if (currentUserId != null) {
            String vote = likeMapper.selectVote(currentUserId, id);
            s.setVote(vote);
            s.setLiked("LIKE".equals(vote));
        } else {
            s.setLiked(false);
        }
        return s;
    }

    /** 用户编辑页：返回原文（仅本人） */
    public OJSolution getMySolution(Long userId, Long problemId) {
        OJSolution s = solutionMapper.selectByUserAndProblem(userId, problemId);
        return s; // 原文，不做屏蔽
    }

    // ==================== 点赞 / 点踩 ====================

    @Transactional
    public Map<String, Object> vote(Long userId, Long solutionId, String requestedVote) {
        if (userId == null) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        String requested = requestedVote == null ? "" : requestedVote.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("LIKE", "DISLIKE", "NONE").contains(requested)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "vote 仅支持 LIKE、DISLIKE、NONE");
        }
        OJSolution solution = solutionMapper.selectByIdForUpdate(solutionId);
        if (!isPublicVisible(solution)) {
            throw new BusinessException(ErrorCode.SOLUTION_NOT_FOUND);
        }

        OJSolutionLike like = likeMapper.selectByUserAndTarget(userId, "SOLUTION", solutionId);
        OJSolutionLike dislike = likeMapper.selectByUserAndTarget(userId, "SOLUTION_DISLIKE", solutionId);
        int likeDelta = 0;
        String resultVote = "NONE";

        if ("LIKE".equals(requested)) {
            if (like != null) {
                likeMapper.deleteByUserAndTarget(userId, "SOLUTION", solutionId);
                likeDelta = -1;
            } else {
                if (dislike != null) {
                    likeMapper.deleteByUserAndTarget(userId, "SOLUTION_DISLIKE", solutionId);
                }
                insertVote(userId, "SOLUTION", solutionId);
                likeDelta = 1;
                resultVote = "LIKE";
            }
        } else if ("DISLIKE".equals(requested)) {
            if (dislike != null) {
                likeMapper.deleteByUserAndTarget(userId, "SOLUTION_DISLIKE", solutionId);
            } else {
                if (like != null) {
                    likeMapper.deleteByUserAndTarget(userId, "SOLUTION", solutionId);
                    likeDelta = -1;
                }
                insertVote(userId, "SOLUTION_DISLIKE", solutionId);
                resultVote = "DISLIKE";
            }
        } else {
            if (like != null) {
                likeMapper.deleteByUserAndTarget(userId, "SOLUTION", solutionId);
                likeDelta = -1;
            }
            if (dislike != null) {
                likeMapper.deleteByUserAndTarget(userId, "SOLUTION_DISLIKE", solutionId);
            }
        }

        if (likeDelta != 0) solutionMapper.incrementLikeCount(solutionId, likeDelta);
        int likeCount = Math.max(0, (solution.getLikeCount() == null ? 0 : solution.getLikeCount()) + likeDelta);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("vote", resultVote);
        data.put("likeCount", likeCount);
        data.put("dislikeCount", likeMapper.countByTarget("SOLUTION_DISLIKE", solutionId));
        return data;
    }

    private void insertVote(Long userId, String targetType, Long targetId) {
        OJSolutionLike vote = new OJSolutionLike();
        vote.setUserId(userId);
        vote.setTargetType(targetType);
        vote.setTargetId(targetId);
        likeMapper.insert(vote);
    }

    /** 原点赞接口继续采用重复点击取消的语义。 */
    @Transactional
    public boolean toggleLike(Long userId, String targetType, Long targetId) {
        if ("SOLUTION".equals(targetType)) {
            return "LIKE".equals(vote(userId, targetId, "LIKE").get("vote"));
        }
        OJSolutionLike existing = likeMapper.selectByUserAndTarget(userId, targetType, targetId);
        if (existing != null) {
            likeMapper.deleteByUserAndTarget(userId, targetType, targetId);
            return false;
        }
        insertVote(userId, targetType, targetId);
        return true;
    }

    // ==================== 后台审核 ====================

    public PageResult<OJSolution> adminList(String keyword, String auditStatus, int page, int pageSize) {
        // ① 先查 Redis 缓存
        String key = buildSolCacheKey(keyword, auditStatus, page, pageSize);
        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) {
                return objectMapper.readValue(cached, new TypeReference<PageResult<OJSolution>>() {});
            }
        } catch (Exception e) {
            log.warn("题解列表缓存读取失败，降级查DB", e);
        }

        // ② 缓存未命中 → 查 DB
        int total = solutionMapper.countByPage(keyword, auditStatus);
        List<OJSolution> list = solutionMapper.selectByPage(keyword, auditStatus,
                (page - 1) * pageSize, pageSize);
        PageResult<OJSolution> result = PageResult.of(list, total, page, pageSize);

        // ③ 写入缓存（TTL=2h）
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(result),
                    SOL_CACHE_TTL_HOURS, TimeUnit.HOURS);
        } catch (Exception e) {
            log.warn("题解列表缓存写入失败", e);
        }
        // 后台返回原文，不做屏蔽
        return result;
    }

    @Transactional
    public boolean adminUpdateStatus(Long id, String status) {
        boolean ok = solutionMapper.updateStatus(id, status) > 0;
        if (ok) {
            evictSolListCache();
            if ("PUBLISHED".equals(status)) userFeedService.publishSolution(id);
        }
        return ok;
    }

    @Transactional
    public boolean adminPassAudit(Long id) {
        solutionMapper.updateAuditStatus(id, "passed", "NONE", null);
        solutionMapper.updateStatus(id, "PUBLISHED");
        userFeedService.publishSolution(id);
        evictSolListCache();
        return true;
    }

    /** 后台：把已通过/已驳回的题解退回待审核 */
    @Transactional
    public boolean adminResetToPending(Long id) {
        int n = solutionMapper.resetToPending(id);
        evictSolListCache();
        return n > 0;
    }

    /** 后台：一键通过所有待审核题解（可按关键词过滤），返回处理条数 */
    @Transactional
    public int adminPassAllPending(String keyword) {
        int affected = solutionMapper.passAllPending(trimToNull(keyword));
        evictSolListCache();
        return affected;
    }

    @Transactional
    public boolean adminRejectAudit(Long id) {
        solutionMapper.updateAuditStatus(id, "rejected", "NONE", null);
        solutionMapper.updateStatus(id, "HIDDEN");
        evictSolListCache();
        return true;
    }

    // ==================== 后台：题解详情 + 编辑 ====================

    /** 后台获取题解详情（原文，不屏蔽，不增加浏览数） */
    public OJSolution adminGetDetail(Long id) {
        return solutionMapper.selectById(id);
    }

    /** 后台管理员编辑题解内容 —— 重新走审核检测，更新可写字段 */
    @Transactional
    public boolean adminUpdate(Long id, OJSolution input) {
        OJSolution existing = solutionMapper.selectById(id);
        if (existing == null) return false;

        // 覆盖可写字段（管理员允许修改的业务字段）
        existing.setTitle(input.getTitle());
        existing.setFormat(input.getFormat());
        existing.setIdea(input.getIdea());
        existing.setProcess(input.getProcess());
        existing.setComplexity(input.getComplexity());
        existing.setCodeLang(input.getCodeLang());
        existing.setCode(input.getCode());

        // 重新做审核检测（标题 + 思路 + 过程做敏感词检测，代码单独做危险代码规则检测）
        String proseText = safe(existing.getIdea()) + "\n" + safe(existing.getProcess());
        DetectResult d = auditDetectService.detect("OJ_SOL", safe(existing.getCodeLang()),
                existing.getTitle(), proseText, safe(existing.getCode()));

        // BLOCK 级也允许保存，但写入 blocked 状态，前台不显示
        existing.setAuditStatus(d.getAuditStatus());
        existing.setRiskLevel(d.getRiskLevel());
        existing.setDetectSummary(buildSummary(d));
        if ("BLOCK".equals(d.getPreCheck())) {
            existing.setStatus("HIDDEN");
        }

        solutionMapper.updateById(existing);
        solutionMapper.updateAuditStatus(id, existing.getAuditStatus(),
                existing.getRiskLevel(), existing.getDetectSummary());
        if ("BLOCK".equals(d.getPreCheck())) {
            solutionMapper.updateStatus(id, "HIDDEN");
        } else {
            userFeedService.publishSolution(id);
        }
        logAudit(existing, d, d.getAuditStatus());
        evictSolListCache();
        return true;
    }

    // ==================== 用户举报 ====================

    public OJSolutionReport report(Long userId, Long solutionId, String type, String description) {
        if (userId == null) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        OJSolution solution = solutionMapper.selectById(solutionId);
        if (!isPublicVisible(solution)) {
            throw new BusinessException(ErrorCode.SOLUTION_NOT_FOUND);
        }
        String normalizedType = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("PLAGIARISM", "AD", "ILLEGAL", "ERROR", "OTHER").contains(normalizedType)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不支持的举报类型");
        }
        String normalizedDescription = description == null ? "" : description.trim();
        if (normalizedDescription.length() < 5 || normalizedDescription.length() > 2000) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "举报描述长度必须为 5–2000 字");
        }
        if (reportMapper.findByUserAndSolution(userId, solutionId) != null) {
            throw new BusinessException(ErrorCode.CONFLICT, "你已举报过该题解");
        }
        OJSolutionReport report = new OJSolutionReport();
        report.setSolutionId(solutionId);
        report.setUserId(userId);
        report.setType(normalizedType);
        report.setDescription(normalizedDescription);
        report.setStatus("PENDING");
        try {
            reportMapper.insert(report);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.CONFLICT, "你已举报过该题解");
        }
        return reportMapper.findById(report.getId());
    }

    public Map<String, Object> adminReports(String status, String keyword, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 20 : Math.min(pageSize, 100);
        String normalizedStatus = trimToNull(status);
        if (normalizedStatus != null) normalizedStatus = normalizedStatus.toUpperCase(Locale.ROOT);
        String normalizedKeyword = trimToNull(keyword);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("list", reportMapper.findByPage(normalizedStatus, normalizedKeyword,
                (safePage - 1) * safeSize, safeSize));
        data.put("total", reportMapper.countByConditions(normalizedStatus, normalizedKeyword));
        return data;
    }

    @Transactional
    public OJSolutionReport handleReport(Long id, String action, String adminReply, String handledBy) {
        String normalizedAction = action == null ? "" : action.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("HIDE", "REJECT").contains(normalizedAction)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "action 仅支持 HIDE、REJECT");
        }
        OJSolutionReport report = reportMapper.findById(id);
        if (report == null) throw new BusinessException(ErrorCode.NOT_FOUND, "举报记录不存在");
        OJSolution solution = solutionMapper.selectByIdForUpdate(report.getSolutionId());
        if (solution == null) throw new BusinessException(ErrorCode.SOLUTION_NOT_FOUND);
        String reportStatus = "HIDE".equals(normalizedAction) ? "RESOLVED" : "REJECTED";
        if (reportMapper.handle(id, reportStatus, trimToNull(adminReply), handledBy) == 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "该举报已处理");
        }
        if ("HIDE".equals(normalizedAction)) {
            solutionMapper.updateStatus(solution.getId(), "HIDDEN");
            evictSolListCache();
        }

        String link = solution.getProblemId() == null ? null : "/pages/oj.html?id=" + solution.getProblemId();
        String solutionTitle = safe(solution.getTitle());
        String replyText = adminReply == null || adminReply.isBlank() ? "" : "\n处理说明：" + adminReply.trim();
        String reporterResult = "HIDE".equals(normalizedAction) ? "已采纳，题解已隐藏" : "未采纳，已驳回";
        userMessageService.push(report.getUserId(), "REPORT", "题解举报处理结果",
                "你对题解「" + solutionTitle + "」的举报" + reporterResult + "。" + replyText, link);
        String authorResult = "HIDE".equals(normalizedAction)
                ? "因举报审核成立，已被隐藏" : "相关举报已被驳回";
        userMessageService.push(solution.getUserId(), "REPORT", "题解举报处理通知",
                "你的题解「" + solutionTitle + "」" + authorResult + "。" + replyText, link);
        return reportMapper.findById(id);
    }

    // ==================== 精选激励 ====================

    @Transactional
    public Map<String, Object> updateFeatured(Long id, boolean featured) {
        OJSolution solution = solutionMapper.selectByIdForUpdate(id);
        if (solution == null || "DELETED".equals(solution.getStatus())) {
            throw new BusinessException(ErrorCode.SOLUTION_NOT_FOUND);
        }
        if (featured && (!"PUBLISHED".equals(solution.getStatus())
                || !"passed".equalsIgnoreCase(solution.getAuditStatus()))) {
            throw new BusinessException(ErrorCode.CONFLICT, "只有公开且审核通过的题解可设为精选");
        }

        solutionMapper.updateFeatured(id, featured);
        boolean rewarded = false;
        int coinAmount = 0;
        if (featured && incentiveMapper.findBySolutionId(id) == null) {
            OJSolutionIncentive incentive = new OJSolutionIncentive();
            incentive.setSolutionId(id);
            incentive.setUserId(solution.getUserId());
            incentive.setCoinAmount(100);
            if (incentiveMapper.insertIgnore(incentive) > 0) {
                coinAmount = coinAccountService.grantFeatured(solution.getUserId(), id);
                rewarded = coinAmount > 0;
                if (rewarded) {
                    userMessageService.push(solution.getUserId(), "SYSTEM", "题解精选奖励",
                            "你的题解「" + safe(solution.getTitle()) + "」首次入选精选，已获得 100 金币奖励。",
                            solution.getProblemId() == null ? null : "/pages/oj.html?id=" + solution.getProblemId());
                }
            }
        }
        evictSolListCache();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        data.put("isFeatured", featured);
        data.put("rewarded", rewarded);
        data.put("coinAmount", coinAmount);
        return data;
    }

    // ==================== 屏蔽工具 ====================

    /** 思路与过程做敏感词屏蔽；代码保留原文，由前端转义展示并保证可运行。 */
    private void applyMask(OJSolution s) {
        if (s == null) return;
        s.setMaskIdea(maskContent(s.getIdea()));
        s.setMaskProcess(maskContent(s.getProcess()));
        s.setMaskCode(s.getCode());
    }

    /** 用 DFA 命中位置做 *** 替换（等长，保留原始字符数） */
    private String maskContent(String text) {
        if (text == null || text.isEmpty()) return text;
        List<DfaTrie.Hit> hits = wordService.getTrie().matchAll(text);
        if (hits.isEmpty()) return text;
        char[] arr = text.toCharArray();
        for (DfaTrie.Hit h : hits) {
            int len = h.word().length();
            for (int i = h.start(); i < h.start() + len && i < arr.length; i++) {
                arr[i] = '*';
            }
        }
        return new String(arr);
    }

    private String buildSummary(DetectResult d) {
        if (d.getHits() == null || d.getHits().isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        for (DetectResult.HitDetail h : d.getHits()) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(h.getRuleName()).append("(").append(h.getHitContent()).append(")");
        }
        return sb.length() > 1000 ? sb.substring(0, 1000) : sb.toString();
    }

    private void logAudit(OJSolution s, DetectResult d, String status) {
        try {
            AuditLogEntry e = new AuditLogEntry();
            e.setSubmitId(AuditLogService.nextSubmitId("sol"));
            e.setUserId(s.getUserId());
            e.setProblemId(s.getProblemId());
            e.setContentType("OJ_SOL");
            e.setLanguage(s.getCodeLang());
            e.setTitle(s.getTitle());
            e.setContent(truncate(safe(s.getIdea()) + " " + safe(s.getCode()), 500));
            e.setRiskLevel(d.getRiskLevel());
            e.setTotalScore(d.getTotalScore());
            e.setHitDetails(d.getHits());
            e.setPreCheck(d.getPreCheck());
            e.setAuditStatus(status);
            e.setSubmitTime(java.time.LocalDateTime.now()
                    .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            auditLogService.log(e);
        } catch (Exception ex) {
            log.warn("[oj-solution] 审计日志写入失败: {}", ex.getMessage());
        }
    }

    private static boolean isPublicVisible(OJSolution solution) {
        if (solution == null || !"PUBLISHED".equals(solution.getStatus())) return false;
        String auditStatus = solution.getAuditStatus() == null ? "none"
                : solution.getAuditStatus().toLowerCase(Locale.ROOT);
        return Set.of("none", "logonly", "passed").contains(auditStatus);
    }

    /** 作者本人可以看到自己待审核的题解，其他人不可见 */
    private static boolean isOwnPending(OJSolution solution, Long currentUserId) {
        if (solution == null || currentUserId == null) return false;
        if (!"PUBLISHED".equals(solution.getStatus())) return false;
        if (!currentUserId.equals(solution.getUserId())) return false;
        String auditStatus = solution.getAuditStatus() == null ? "" : solution.getAuditStatus();
        return "pending".equalsIgnoreCase(auditStatus);
    }

    private String normalizeSort(String sort) {
        String value = sort == null ? "hot" : sort.trim().toLowerCase(Locale.ROOT);
        return Set.of("hot", "new", "featured").contains(value) ? value : "hot";
    }

    private List<String> parseTags(String tags) {
        Set<String> result = new LinkedHashSet<>();
        if (tags == null || tags.isBlank()) return new ArrayList<>(result);
        String value = tags.trim();
        if (value.startsWith("[") && value.endsWith("]")) {
            try {
                List<String> parsed = objectMapper.readValue(value, new TypeReference<List<String>>() {});
                for (String tag : parsed) {
                    if (tag != null && !tag.trim().isEmpty()) result.add(tag.trim());
                }
                return new ArrayList<>(result);
            } catch (Exception ignored) {
                // 兼容历史非 JSON 标签字符串，继续按逗号拆分。
            }
        }
        value = value.replace("[", "").replace("]", "").replace("\"", "");
        for (String tag : value.split("[,，]")) {
            if (!tag.trim().isEmpty()) result.add(tag.trim());
        }
        return new ArrayList<>(result);
    }

    private static String trimToNull(String value) {
        if (value == null || value.trim().isEmpty()) return null;
        return value.trim();
    }

    private static String safe(String s) { return s == null ? "" : s; }

    private static String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) : s;
    }

    // ==================== 结果 DTO ====================

    @lombok.Data
    @lombok.AllArgsConstructor
    public static class PublishResult {
        private boolean success;
        private String message;
        private String riskLevel;
        private String auditStatus;
        private Long solutionId;
    }
}
