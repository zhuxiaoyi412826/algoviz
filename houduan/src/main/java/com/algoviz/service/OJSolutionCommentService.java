package com.algoviz.service;

import com.algoviz.audit.AuditDetectService;
import com.algoviz.audit.AuditLogEntry;
import com.algoviz.audit.AuditLogService;
import com.algoviz.audit.DfaTrie;
import com.algoviz.audit.DetectResult;
import com.algoviz.audit.SensitiveWordService;
import com.algoviz.dto.interview.IdCount;
import com.algoviz.dto.interview.PageResult;
import com.algoviz.entity.OJSolutionComment;
import com.algoviz.entity.OJSolutionLike;
import com.algoviz.mapper.OJSolutionCommentMapper;
import com.algoviz.mapper.OJSolutionLikeMapper;
import com.algoviz.mapper.OJSolutionMapper;
import com.algoviz.common.util.DebugLogger;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * OJ 题解评论服务：
 * - 评论发布：敏感词检测 → BLOCK 拒绝 / MEDIUM pending / LOW 放行
 * - 多级评论：parent_id + root_id 结构
 * - 屏蔽返回：maskContent 字段 ***
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OJSolutionCommentService {

    private final OJSolutionCommentMapper commentMapper;
    private final OJSolutionLikeMapper likeMapper;
    private final OJSolutionMapper solutionMapper;
    private final AuditDetectService auditDetectService;
    private final AuditLogService auditLogService;
    private final SensitiveWordService wordService;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final UserMessageService userMessageService;

    // ==================== 后台审核列表 Redis 缓存（TTL=2h，与 Sa-Token 同步过期） ====================
    private static final String CMT_CACHE_PREFIX = "algovize:admin:cmt:list";
    private static final long CMT_CACHE_TTL_HOURS = 2;

    private String buildCmtCacheKey(String keyword, String auditStatus, int page, int pageSize) {
        String kw  = (keyword == null || keyword.isEmpty()) ? "_" : keyword;
        String as  = (auditStatus == null || auditStatus.isEmpty()) ? "_" : auditStatus;
        return CMT_CACHE_PREFIX + ":" + kw + ":" + as + ":" + page + ":" + pageSize;
    }

    /** 清除所有评论列表缓存（审核通过/驳回后调用） */
    private void evictCmtListCache() {
        try {
            Set<String> keys = redis.keys(CMT_CACHE_PREFIX + ":*");
            if (keys != null && !keys.isEmpty()) {
                redis.delete(keys);
            }
        } catch (Exception e) {
            log.warn("评论列表缓存清除失败", e);
        }
    }

    // ==================== DFA 屏蔽缓存（避免对相同评论内容反复扫描） ====================
    // LRU 风格：使用 ConcurrentHashMap，控制最多 2000 条；评论内容不会太长，几千条只占 MB 级别
    private static final int MASK_CACHE_MAX = 2000;
    private final Map<String, String> maskCache = new ConcurrentHashMap<>(256);
    private final Object maskCacheLock = new Object();

    private String cachedMaskContent(String text) {
        if (text == null || text.isEmpty()) return text;
        // 短文本直接用内容作 key；评论普遍很短，hash 无意义
        String hit = maskCache.get(text);
        if (hit != null) return hit;
        String masked = doMaskContent(text);
        // 放入缓存，超过阈值则清空一半（简单 LRU 替代方案）
        if (maskCache.size() >= MASK_CACHE_MAX) {
            synchronized (maskCacheLock) {
                if (maskCache.size() >= MASK_CACHE_MAX) {
                    Iterator<Map.Entry<String, String>> it = maskCache.entrySet().iterator();
                    int drop = MASK_CACHE_MAX >> 1;
                    while (it.hasNext() && drop-- > 0) {
                        it.next();
                        it.remove();
                    }
                }
            }
        }
        maskCache.put(text, masked);
        return masked;
    }

    // ==================== 发布评论 ====================

    @Transactional
    public PublishResult publish(OJSolutionComment c) {
        // 调试日志
        DebugLogger.log("OJSolutionCommentService.publish", "userId=" + c.getUserId() + 
            ", username=" + c.getUsername() + ", avatar=" + c.getAvatar() +
            ", problemId=" + c.getProblemId() + ", solutionId=" + c.getSolutionId());
        
        // 敏感词检测
        DetectResult d = auditDetectService.detect("OJ_COMMENT", "ALL",
                null, c.getContent());

        if ("BLOCK".equals(d.getPreCheck())) {
            logAudit(c, d, "blocked");
            return new PublishResult(false, "评论包含违规内容，请修改后重新发布",
                    d.getRiskLevel(), d.getAuditStatus(), null);
        }

        // 设置 root_id：顶层评论 root_id=自身（insert 后回填），子评论 root_id=父评论的 root_id
        if (c.getParentId() == null || c.getParentId() == 0) {
            c.setParentId(0L);
            c.setRootId(null);          // insert 后回填
            c.setReplyToUserId(null);
            c.setReplyToUsername(null);
        } else {
            // 回复任意层级评论（二级、三级、……N级）：
            //   - parent_id = 前端传的被回复评论 id（不要强制改成 root_id 的子）
            //   - root_id   = 父评论所属的顶层评论 id（根不变）
            //   - replyToUserId / replyToUsername = 被回复评论的作者（以数据库为准，避免前端伪造）
            OJSolutionComment parent = commentMapper.selectById(c.getParentId());
            if (parent == null) {
                return new PublishResult(false, "回复的目标评论不存在",
                        null, null, null);
            }
            // 不允许回复自己的评论
            if (Objects.equals(parent.getUserId(), c.getUserId())) {
                return new PublishResult(false, "不能回复自己的评论",
                        null, null, null);
            }
            c.setRootId(parent.getRootId() != null ? parent.getRootId() : parent.getId());
            c.setReplyToUserId(parent.getUserId());
            c.setReplyToUsername(parent.getUsername());
            // solutionId 兜底：防止前端传错
            if (c.getSolutionId() == null && parent.getSolutionId() != null) {
                c.setSolutionId(parent.getSolutionId());
            }
            if (c.getProblemId() == null && parent.getProblemId() != null) {
                c.setProblemId(parent.getProblemId());
            }
        }
        c.setLikeCount(0);
        c.setAuditStatus(d.getAuditStatus());
        c.setRiskLevel(d.getRiskLevel());
        c.setDetectSummary(buildSummary(d));
        c.setStatus("PUBLISHED");
        commentMapper.insert(c);

        // 顶层评论：回填 root_id = 自身 id
        if (c.getParentId() == 0) {
            commentMapper.updateRootId(c.getId(), c.getId());
        } else {
            // 子评论：查父评论的 root_id
            OJSolutionComment parent = commentMapper.selectById(c.getParentId());
            if (parent != null) {
                commentMapper.updateRootId(c.getId(), parent.getRootId() != null ? parent.getRootId() : parent.getId());
            }
        }

        // 题解评论数 +1
        solutionMapper.incrementCommentCount(c.getSolutionId(), 1);

        logAudit(c, d, d.getAuditStatus());
        // 题解评论被回复：写入站内消息，统一收口到消息中心
        if (c.getReplyToUserId() != null) {
            userMessageService.notifyCommentReply(c.getReplyToUserId(), c.getUserId(),
                    c.getUsername(), c.getProblemId(), c.getContent());
        }
        return new PublishResult(true, "评论发布成功",
                d.getRiskLevel(), d.getAuditStatus(), c.getId());
    }

    // ==================== 查询（屏蔽版） ====================

    /**
     * 顶层评论列表（分页）。
     * 性能核心优化：
     *  - 回复数 N+1 → 一次性批量 GROUP BY 查询（从 21 次 SQL 降到 3 次）
     *  - DFA 屏蔽走本地缓存，相同评论内容不重复扫描 DFA Trie
     */
    public PageResult<OJSolutionComment> listTopLevel(Long solutionId, int page, int pageSize) {
        int total = commentMapper.countTopLevel(solutionId);
        List<OJSolutionComment> list = commentMapper.selectTopLevel(solutionId,
                (page - 1) * pageSize, pageSize);

        // --- 批量查回复数：1 次 SQL 取代 pageSize 次 COUNT ---
        if (!list.isEmpty()) {
            List<Long> rootIds = list.stream()
                    .map(OJSolutionComment::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
            Map<Long, Integer> replyCountMap = new HashMap<>(rootIds.size());
            try {
                List<IdCount> idCounts = commentMapper.countRepliesByRootIds(rootIds);
                if (idCounts != null) {
                    for (IdCount ic : idCounts) {
                        if (ic != null && ic.getId() != null) {
                            replyCountMap.put(ic.getId(), ic.getCnt() == null ? 0 : ic.getCnt());
                        }
                    }
                }
            } catch (Exception e) {
                // 兜底：退化到逐行查询（避免批量方法异常时整页不可用）
                log.warn("[oj-comment] 批量查询回复数失败，退化到 N+1: {}", e.getMessage());
                list.forEach(c -> replyCountMap.put(c.getId(), commentMapper.countReplies(c.getId())));
            }
            list.forEach(c -> {
                Integer rc = replyCountMap.get(c.getId());
                c.setReplyCount(rc == null ? 0 : rc);
                c.setMaskContent(cachedMaskContent(c.getContent())); // 缓存 DFA 扫描
            });
        }
        return PageResult.of(list, total, page, pageSize);
    }

    /** 子评论列表（扁平列表，兼容旧前端） */
    public PageResult<OJSolutionComment> listReplies(Long rootId, int page, int pageSize) {
        int total = commentMapper.countReplies(rootId);
        List<OJSolutionComment> list = commentMapper.selectReplies(rootId,
                (page - 1) * pageSize, pageSize);
        list.forEach(c -> c.setMaskContent(cachedMaskContent(c.getContent())));
        return PageResult.of(list, total, page, pageSize);
    }

    /**
     * 某顶层评论下完整子评论树（支持二级 / 三级 / N 级嵌套）。
     * 设计：
     *   1) 一次 SQL 把 root_id 下所有 parent!=0 的评论拉出来（索引支持）
     *   2) HashMap<parentId, children> 分组 + 两层遍历在内存组装嵌套 children
     *   3) 只返回挂载在 root_id 直接或间接 parent=顶层评论id 下的节点
     *   4) 所有节点都应用 DFA 屏蔽（cachedMaskContent LRU 命中）
     */
    public List<OJSolutionComment> listRepliesTree(Long rootId) {
        List<OJSolutionComment> all = commentMapper.selectAllRepliesByRootId(rootId);
        if (all == null || all.isEmpty()) return java.util.Collections.emptyList();

        // 先跑一遍 DFA 屏蔽（统一写 maskContent）
        all.forEach(c -> c.setMaskContent(cachedMaskContent(c.getContent())));

        // 1. 按 parentId 分桶
        Map<Long, List<OJSolutionComment>> byParent = new HashMap<>(Math.max(all.size() / 2 + 1, 8));
        for (OJSolutionComment c : all) {
            Long pid = c.getParentId() == null ? 0L : c.getParentId();
            byParent.computeIfAbsent(pid, k -> new ArrayList<>(4)).add(c);
        }

        // 2. 递归挂载 children（从 rootId 的直接孩子开始）
        return attachChildren(rootId, byParent);
    }

    /** 递归构建 children：返回 parentId 下所有子节点（并把孙节点挂到每个子节点的 children 上） */
    private List<OJSolutionComment> attachChildren(Long parentId, Map<Long, List<OJSolutionComment>> byParent) {
        List<OJSolutionComment> kids = byParent.get(parentId);
        if (kids == null || kids.isEmpty()) return java.util.Collections.emptyList();
        for (OJSolutionComment kid : kids) {
            kid.setChildren(attachChildren(kid.getId(), byParent));
        }
        return kids;
    }

    // ==================== 点赞 ====================

    @Transactional
    public boolean toggleLike(Long userId, Long commentId) {
        OJSolutionLike existing = likeMapper.selectByUserAndTarget(userId, "COMMENT", commentId);
        if (existing != null) {
            likeMapper.deleteByUserAndTarget(userId, "COMMENT", commentId);
            commentMapper.incrementLikeCount(commentId, -1);
            return false;
        } else {
            OJSolutionLike l = new OJSolutionLike();
            l.setUserId(userId);
            l.setTargetType("COMMENT");
            l.setTargetId(commentId);
            try {
                likeMapper.insert(l);
                commentMapper.incrementLikeCount(commentId, 1);
                return true;
            } catch (Exception e) {
                return false;
            }
        }
    }

    // ==================== 后台审核 ====================

    public PageResult<OJSolutionComment> adminList(String keyword, String auditStatus, int page, int pageSize) {
        // ① 先查 Redis 缓存
        String key = buildCmtCacheKey(keyword, auditStatus, page, pageSize);
        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) {
                return objectMapper.readValue(cached, new TypeReference<PageResult<OJSolutionComment>>() {});
            }
        } catch (Exception e) {
            log.warn("评论列表缓存读取失败，降级查DB", e);
        }

        // ② 缓存未命中 → 查 DB
        int total = commentMapper.countByPage(keyword, auditStatus);
        List<OJSolutionComment> list = commentMapper.selectByPage(keyword, auditStatus,
                (page - 1) * pageSize, pageSize);
        PageResult<OJSolutionComment> result = PageResult.of(list, total, page, pageSize);

        // ③ 写入缓存（TTL=2h）
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(result),
                    CMT_CACHE_TTL_HOURS, TimeUnit.HOURS);
        } catch (Exception e) {
            log.warn("评论列表缓存写入失败", e);
        }
        return result;
    }

    @Transactional
    public boolean adminPassAudit(Long id) {
        commentMapper.updateAuditStatus(id, "passed", "NONE", null);
        commentMapper.updateStatus(id, "PUBLISHED");
        evictCmtListCache();
        return true;
    }

    /** 后台：把已通过/已驳回的评论退回待审核 */
    @Transactional
    public boolean adminResetToPending(Long id) {
        int n = commentMapper.resetToPending(id);
        evictCmtListCache();
        return n > 0;
    }

    /** 后台：一键通过所有待审核评论（可按关键词过滤），返回处理条数 */
    @Transactional
    public int adminPassAllPending(String keyword) {
        String kw = (keyword == null || keyword.trim().isEmpty()) ? null : keyword.trim();
        int affected = commentMapper.passAllPending(kw);
        evictCmtListCache();
        return affected;
    }

    @Transactional
    public boolean adminRejectAudit(Long id) {
        commentMapper.updateAuditStatus(id, "rejected", "NONE", null);
        commentMapper.updateStatus(id, "HIDDEN");
        evictCmtListCache();
        return true;
    }

    // ==================== 屏蔽工具 ====================

    /** 真正执行 DFA 扫描并做 *** 屏蔽（外层通过 cachedMaskContent + 内存缓存调用） */
    private String doMaskContent(String text) {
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

    private void logAudit(OJSolutionComment c, DetectResult d, String status) {
        try {
            AuditLogEntry e = new AuditLogEntry();
            e.setSubmitId(AuditLogService.nextSubmitId("cmt"));
            e.setUserId(c.getUserId());
            e.setProblemId(c.getProblemId());
            e.setContentType("OJ_COMMENT");
            e.setLanguage("ALL");
            e.setTitle(null);
            e.setContent(truncate(c.getContent(), 500));
            e.setRiskLevel(d.getRiskLevel());
            e.setTotalScore(d.getTotalScore());
            e.setHitDetails(d.getHits());
            e.setPreCheck(d.getPreCheck());
            e.setAuditStatus(status);
            e.setSubmitTime(java.time.LocalDateTime.now()
                    .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            auditLogService.log(e);
        } catch (Exception ex) {
            log.warn("[oj-comment] 审计日志写入失败: {}", ex.getMessage());
        }
    }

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
        private Long commentId;
    }
}
