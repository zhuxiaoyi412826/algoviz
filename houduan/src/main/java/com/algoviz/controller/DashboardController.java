package com.algoviz.controller;

import com.algoviz.dto.ApiResponse;
import com.algoviz.mapper.DashboardMapper;
import com.algoviz.mapper.OrderMapper;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "仪表盘", description = "后台首页数据聚合接口")
public class DashboardController {

    private static final Logger log = LoggerFactory.getLogger(DashboardController.class);

    @Autowired
    private DashboardMapper dashboardMapper;

    @Autowired
    private OrderMapper orderMapper;

    /** 仪表盘缓存（30 秒 TTL）：短于前端 1 分钟轮询间隔，保证每分钟都能拿到最新实时访问量 */
    private volatile Map<String, Object> cachedStats;
    private volatile long cacheExpireAt;
    private static final long CACHE_TTL_MS = 30_000L; // 30 秒

    @GetMapping("/stats")
    @Operation(summary = "获取仪表盘统计数据")
    @SuppressWarnings("unchecked")
    public ApiResponse<Map<String, Object>> getStats() {
        long totalStart = System.currentTimeMillis();
        long t0 = totalStart;
        boolean useCache = false;

        // 检查缓存
        long now = System.currentTimeMillis();
        if (cachedStats != null && now < cacheExpireAt) {
            long cost = System.currentTimeMillis() - totalStart;
            log.info("[DASHBOARD-stats] CACHE HIT total={}ms", cost);
            return ApiResponse.success(cachedStats);
        }
        log.info("[DASHBOARD-stats] CACHE MISS -> start computing");

        Map<String, Object> result = new HashMap<>();
        try {
            // === 合并查询1：user 表统计（1 次扫描替代原来 8 次） ===
            Map<String, Object> userStats = dashboardMapper.getUserStats();
            long t1 = System.currentTimeMillis();
            log.info("[DASHBOARD-stats] step1 getUserStats={}ms", t1 - t0);
            t0 = t1;
            long totalUsers = toLong(userStats.get("totalUsers"));
            long totalAIDialogues = toLong(userStats.get("totalAIDialogues"));
            long todayAIDialogues = toLong(userStats.get("todayAIDialogues"));
            long yesterdayAIDialogues = toLong(userStats.get("yesterdayAIDialogues"));
            long dsVisits = toLong(userStats.get("dsVisits"));
            long algoVisits = toLong(userStats.get("algoVisits"));
            long ojVisits = toLong(userStats.get("ojVisits"));

            // === 合并查询2：submission 表统计（1 次扫描替代原来 3 次） ===
            Map<String, Object> subStats = dashboardMapper.getSubmissionStats();
            long t2 = System.currentTimeMillis();
            log.info("[DASHBOARD-stats] step2 getSubmissionStats={}ms", t2 - t0);
            t0 = t2;
            long totalSubmissions = toLong(subStats.get("totalSubmissions"));
            long todaySubmissions = toLong(subStats.get("todaySubmissions"));
            long yesterdaySubmissions = toLong(subStats.get("yesterdaySubmissions"));

            // === 活跃用户 ===
            int todayActive = dashboardMapper.countTodayActiveUsers();
            long t3 = System.currentTimeMillis();
            log.info("[DASHBOARD-stats] step3 countTodayActive={}ms", t3 - t0);
            t0 = t3;
            int yesterdayActive = dashboardMapper.countYesterdayActiveUsers();
            long t4 = System.currentTimeMillis();
            log.info("[DASHBOARD-stats] step4 countYesterdayActive={}ms", t4 - t0);
            t0 = t4;

            // === 模块题目数（小表，快） ===
            int ojProblems = dashboardMapper.countOJProblems();
            int interviewProblems = dashboardMapper.countInterviewProblems();
            int algorithms = dashboardMapper.countAlgorithms();
            int dataStructures = dashboardMapper.countDataStructures();
            long t5 = System.currentTimeMillis();
            log.info("[DASHBOARD-stats] step5 problem counts={}ms (oj intv algo ds)", t5 - t0);
            t0 = t5;

            // === 趋势 + 分布 + Top5 ===
            List<Map<String, Object>> weekTrend = dashboardMapper.getTrend(7);
            long t6 = System.currentTimeMillis();
            log.info("[DASHBOARD-stats] step6 getTrend={}ms", t6 - t0);
            t0 = t6;
            List<Map<String, Object>> ojDistribution = dashboardMapper.getOJStatusDistribution();
            long t7 = System.currentTimeMillis();
            log.info("[DASHBOARD-stats] step7 getOJDistribution={}ms", t7 - t0);
            t0 = t7;
            List<Map<String, Object>> topOJProblems = dashboardMapper.getTopOJProblems();
            long t8 = System.currentTimeMillis();
            log.info("[DASHBOARD-stats] step8 getTopOJProblems={}ms", t8 - t0);
            t0 = t8;
            List<Map<String, Object>> topInterviewProblems = dashboardMapper.getTopInterviewProblems();
            long t9 = System.currentTimeMillis();
            log.info("[DASHBOARD-stats] step9 getTopInterviewProblems={}ms", t9 - t0);
            t0 = t9;

            // === 待办数量 + 商业化经营 + OJ 质量（首页运营信息补充） ===
            Map<String, Object> pendingCounts = dashboardMapper.getPendingReviewCounts();
            Map<String, Object> coinStats = dashboardMapper.getTodayCoinStats();
            Map<String, Object> qualityStats = dashboardMapper.getOJQualityStats();
            long t9b = System.currentTimeMillis();
            log.info("[DASHBOARD-stats] step9b pending/commerce/quality={}ms", t9b - t0);
            t0 = t9b;

            // 环比变化
            double dauChange = yesterdayActive > 0 ? (todayActive - yesterdayActive) * 100.0 / yesterdayActive : 0;
            double submissionChange = yesterdaySubmissions > 0 ? (todaySubmissions - yesterdaySubmissions) * 100.0 / yesterdaySubmissions : 0;
            double aiChange = yesterdayAIDialogues > 0 ? (todayAIDialogues - yesterdayAIDialogues) * 100.0 / yesterdayAIDialogues : 0;

            Map<String, Object> overview = new HashMap<>();
            overview.put("totalUsers", totalUsers);
            overview.put("todayActive", todayActive);
            overview.put("todayActiveChange", Math.round(dauChange * 10.0) / 10.0);
            overview.put("todaySubmissions", todaySubmissions);
            overview.put("todaySubmissionsChange", Math.round(submissionChange * 10.0) / 10.0);
            overview.put("todayAIDialogues", todayAIDialogues);
            overview.put("todayAIDialoguesChange", Math.round(aiChange * 10.0) / 10.0);
            overview.put("totalSubmissions", totalSubmissions);
            overview.put("totalAIDialogues", totalAIDialogues);
            overview.put("ojProblems", ojProblems);
            overview.put("interviewProblems", interviewProblems);
            overview.put("algorithms", algorithms);
            overview.put("dataStructures", dataStructures);

            result.put("overview", overview);
            result.put("weekTrend", weekTrend);
            result.put("ojDistribution", ojDistribution);

            // 模块访问量（从合并查询结果中取）
            List<Map<String, Object>> moduleVisits = new ArrayList<>();
            moduleVisits.add(Map.of("name", "数据结构", "value", dsVisits));
            moduleVisits.add(Map.of("name", "算法", "value", algoVisits));
            moduleVisits.add(Map.of("name", "OJ", "value", ojVisits));
            moduleVisits.add(Map.of("name", "AI助手", "value", totalAIDialogues));
            result.put("moduleVisits", moduleVisits);

            result.put("topOJProblems", topOJProblems);
            result.put("topInterviewProblems", topInterviewProblems);

            // 待办数量（题解/评论/投稿/举报/申诉/待开票）
            result.put("pending", pendingCounts);

            // 商业化经营数据与订单总收入页共用统计口径（金额单位：分，实收不扣退款）
            LocalDate currentDate = LocalDate.now();
            Map<String, Object> todayRevenue = orderMapper.summarizeRevenue(
                    currentDate.atStartOfDay(), currentDate.plusDays(1).atStartOfDay(), null);
            Map<String, Object> monthRevenue = orderMapper.summarizeRevenue(
                    currentDate.minusDays(29).atStartOfDay(), currentDate.plusDays(1).atStartOfDay(), null);
            Map<String, Object> commerce = new HashMap<>();
            commerce.put("todayIncome", toLong(todayRevenue.get("gross")));
            commerce.put("monthIncome", toLong(monthRevenue.get("gross")));
            commerce.put("todayOrders", toLong(todayRevenue.get("orderCount")));
            commerce.put("todayPaidUsers", toLong(todayRevenue.get("paidUsers")));
            commerce.put("todayRefund", toLong(todayRevenue.get("refund")));
            commerce.put("todayCoinIssued", toLong(coinStats.get("todayCoinIssued")));
            commerce.put("todayCoinConsumed", toLong(coinStats.get("todayCoinConsumed")));
            commerce.put("pendingInvoices", toLong(pendingCounts.get("invoicePending")));
            result.put("commerce", commerce);

            // OJ 质量与内容增长
            long qualityTotal = toLong(qualityStats.get("totalSubmissions"));
            long qualityAc = toLong(qualityStats.get("acSubmissions"));
            Map<String, Object> ojQuality = new HashMap<>();
            ojQuality.put("acRate", qualityTotal > 0 ? Math.round(qualityAc * 1000.0 / qualityTotal) / 10.0 : 0);
            ojQuality.put("avgRuntime", toLong(qualityStats.get("avgAcRuntime")));
            ojQuality.put("todaySubmissions", toLong(qualityStats.get("todaySubmissions")));
            ojQuality.put("todayAcSubmissions", toLong(qualityStats.get("todayAcSubmissions")));
            ojQuality.put("failedSubmissions", toLong(qualityStats.get("failedSubmissions")));
            ojQuality.put("todaySolutions", toLong(qualityStats.get("todaySolutions")));
            ojQuality.put("todayComments", toLong(qualityStats.get("todayComments")));
            result.put("ojQuality", ojQuality);

            // 写入缓存（以计算完成时刻为准，避免长查询把过期时间提前）
            cachedStats = result;
            cacheExpireAt = System.currentTimeMillis() + CACHE_TTL_MS;

            long t10 = System.currentTimeMillis();
            log.info("[DASHBOARD-stats] step10 组装JSON+写缓存={}ms", t10 - t0);
            log.info("[DASHBOARD-stats] TOTAL COST={}ms (cache miss, computed)", t10 - totalStart);

        } catch (Exception e) {
            long failedAt = System.currentTimeMillis();
            log.error("[DASHBOARD-stats] FAILED total={}ms err={}", failedAt - totalStart, e.getMessage(), e);
            result.put("error", e.getMessage());
        }
        return ApiResponse.success(result);
    }

    @GetMapping("/trend")
    @Operation(summary = "获取数据趋势", description = "近 N 天 DAU、提交数、AI 对话、新增用户趋势，days 支持 7 / 30 / 365")
    public ApiResponse<List<Map<String, Object>>> getTrend(@RequestParam(defaultValue = "7") int days) {
        int n = days <= 7 ? 7 : days <= 30 ? 30 : 365;
        return ApiResponse.success(dashboardMapper.getTrend(n));
    }

    @GetMapping("/pending")
    @Operation(summary = "获取待审核待办数量", description = "后台顶栏通知使用：题解、题解评论、题目投稿的待审核数量")
    public ApiResponse<Map<String, Object>> getPending() {
        return ApiResponse.success(dashboardMapper.getPendingReviewCounts());
    }

    private long toLong(Object val) {
        if (val == null) return 0;
        if (val instanceof Number) return ((Number) val).longValue();
        try { return Long.parseLong(val.toString()); } catch (Exception e) { return 0; }
    }
}
