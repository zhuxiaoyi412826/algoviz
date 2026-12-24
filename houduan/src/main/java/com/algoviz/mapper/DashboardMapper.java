package com.algoviz.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

@Mapper
public interface DashboardMapper {

    /**
     * 合并查询1（写时累加改造）：不再全表 COUNT/SUM user_visit_stat，
     * 改为读 stat_total（单行）+ ai_call_log（今日/昨日真实调用记录）——O(1) 主键查询。
     * 返回字段名与旧实现完全一致：
     *   totalUsers, totalAIDialogues, todayAIDialogues, yesterdayAIDialogues,
     *   dsVisits, algoVisits, ojVisits
     * 口径说明：
     *   - totalUsers/totalAIDialogues/ds/algo/ojVisits = stat_total（注册+1、删除-1/扣贡献、访问实时累加）
     *   - todayAIDialogues/yesterdayAIDialogues = ai_call_log 真实调用次数（stat_daily 依赖前端上报，容易漏计）
     */
    @Select("SELECT t.total_users AS totalUsers, " +
            "t.total_ai_dialogues AS totalAIDialogues, " +
            "t.total_ds_visits AS dsVisits, " +
            "t.total_algo_visits AS algoVisits, " +
            "t.total_oj_visits AS ojVisits, " +
            "(SELECT COUNT(*) FROM ai_call_log WHERE created_at >= CURDATE()) AS todayAIDialogues, " +
            "(SELECT COUNT(*) FROM ai_call_log WHERE created_at >= DATE_SUB(CURDATE(), INTERVAL 1 DAY) AND created_at < CURDATE()) AS yesterdayAIDialogues " +
            "FROM stat_total t WHERE t.id = 1")
    Map<String, Object> getUserStats();

    /**
     * 合并查询2：submission 表一次性统计
     * 返回：totalSubmissions, todaySubmissions, yesterdaySubmissions, todayOJStatusDist
     */
    @Select("SELECT " +
            "COUNT(*) AS totalSubmissions, " +
            "IFNULL(SUM(CASE WHEN submit_time >= DATE_SUB(NOW(), INTERVAL 1 DAY) THEN 1 ELSE 0 END), 0) AS todaySubmissions, " +
            "IFNULL(SUM(CASE WHEN submit_time >= DATE_SUB(CURDATE(), INTERVAL 1 DAY) AND submit_time < CURDATE() THEN 1 ELSE 0 END), 0) AS yesterdaySubmissions " +
            "FROM submission")
    Map<String, Object> getSubmissionStats();

    /**
     * 待审核待办数量：题解 / 题解评论 / 题目投稿 / 题解举报 / 题目举报 / 封禁申诉 / 待开票
     * 供后台首页待办卡片与顶栏通知铃铛展示，登录管理员即可查询，具体操作入口再按权限控制
     */
    @Select("SELECT " +
            "(SELECT COUNT(*) FROM oj_solution WHERE audit_status = 'pending') AS solutionPending, " +
            "(SELECT COUNT(*) FROM oj_solution_comment WHERE audit_status = 'pending' AND status != 'DELETED') AS commentPending, " +
            "(SELECT COUNT(*) FROM problem_submission WHERE status = 'PENDING') AS submissionPending, " +
            "(SELECT COUNT(*) FROM oj_solution_report WHERE status = 'PENDING') AS solutionReportPending, " +
            "(SELECT COUNT(*) FROM oj_problem_report WHERE status = 'PENDING') AS problemReportPending, " +
            "(SELECT COUNT(*) FROM ban_appeal WHERE status = 'pending') AS banAppealPending, " +
            "(SELECT COUNT(*) FROM commerce_invoice WHERE status = 'APPLIED') AS invoicePending")
    Map<String, Object> getPendingReviewCounts();

    /** 今日金币收支，人民币收入统一由 OrderMapper 按订单口径统计。 */
    @Select("SELECT " +
            "IFNULL((SELECT SUM(delta) FROM coin_transaction WHERE delta > 0 AND created_at >= CURDATE()), 0) AS todayCoinIssued, " +
            "IFNULL((SELECT -SUM(delta) FROM coin_transaction WHERE delta < 0 AND created_at >= CURDATE()), 0) AS todayCoinConsumed")
    Map<String, Object> getTodayCoinStats();

    /**
     * OJ 质量与内容增长：AC 率、AC 平均用时、今日提交/AC、今日新增题解/评论、非 AC 提交数
     */
    @Select("SELECT COUNT(*) AS totalSubmissions, " +
            "IFNULL(SUM(CASE WHEN status = 'AC' THEN 1 ELSE 0 END), 0) AS acSubmissions, " +
            "IFNULL(ROUND(AVG(CASE WHEN status = 'AC' THEN NULLIF(runtime, 0) END)), 0) AS avgAcRuntime, " +
            "IFNULL(SUM(CASE WHEN submit_time >= CURDATE() THEN 1 ELSE 0 END), 0) AS todaySubmissions, " +
            "IFNULL(SUM(CASE WHEN submit_time >= CURDATE() AND status = 'AC' THEN 1 ELSE 0 END), 0) AS todayAcSubmissions, " +
            "IFNULL(SUM(CASE WHEN status <> 'AC' THEN 1 ELSE 0 END), 0) AS failedSubmissions, " +
            "(SELECT COUNT(*) FROM oj_solution WHERE created_at >= CURDATE()) AS todaySolutions, " +
            "(SELECT COUNT(*) FROM oj_solution_comment WHERE created_at >= CURDATE() AND status <> 'DELETED') AS todayComments " +
            "FROM submission")
    Map<String, Object> getOJQualityStats();

    // === 今日活跃用户（走 login_log 索引） ===
    @Select("SELECT COUNT(DISTINCT user_id) FROM login_log WHERE login_time >= DATE_SUB(NOW(), INTERVAL 1 DAY) AND status = 'success'")
    int countTodayActiveUsers();

    // === 昨日活跃用户 ===
    @Select("SELECT COUNT(DISTINCT user_id) FROM login_log WHERE login_time >= DATE_SUB(CURDATE(), INTERVAL 1 DAY) AND login_time < CURDATE() AND status = 'success'")
    int countYesterdayActiveUsers();

    // === 各模块题目数（小表，快） ===
    @Select("SELECT COUNT(*) FROM oj_problem")
    int countOJProblems();

    @Select("SELECT COUNT(*) FROM interview_problem WHERE status = 'ACTIVE' AND (is_deleted = 0 OR is_deleted IS NULL)")
    int countInterviewProblems();

    @Select("SELECT COUNT(*) FROM algorithm")
    int countAlgorithms();

    @Select("SELECT COUNT(*) FROM data_structure")
    int countDataStructures();

    /**
     * 趋势数据（近 N 天，N 由前端切换 7/30 决定）
     * 用递归 CTE 生成连续日期，LEFT JOIN 每日 DAU、提交数、AI 对话数、新增用户数，保证没有数据的日期也返回 0
     */
    @Select("WITH RECURSIVE dseq AS (" +
            "  SELECT 0 AS n UNION ALL SELECT n + 1 FROM dseq WHERE n < #{days} - 1" +
            ") " +
            "SELECT DATE_SUB(CURDATE(), INTERVAL n DAY) AS date, " +
            "IFNULL(l.dau, 0) AS dau, " +
            "IFNULL(s.submissions, 0) AS submissions, " +
            "IFNULL(a.aiDialogues, 0) AS aiDialogues, " +
            "IFNULL(u.newUsers, 0) AS newUsers " +
            "FROM dseq " +
            "LEFT JOIN (" +
            "  SELECT DATE(login_time) AS dt, COUNT(DISTINCT user_id) AS dau " +
            "  FROM login_log WHERE status = 'success' AND login_time >= DATE_SUB(CURDATE(), INTERVAL (#{days} - 1) DAY) " +
            "  GROUP BY DATE(login_time)" +
            ") l ON l.dt = DATE_SUB(CURDATE(), INTERVAL n DAY) " +
            "LEFT JOIN (" +
            "  SELECT DATE(submit_time) AS dt, COUNT(*) AS submissions " +
            "  FROM submission WHERE submit_time >= DATE_SUB(CURDATE(), INTERVAL (#{days} - 1) DAY) " +
            "  GROUP BY DATE(submit_time)" +
            ") s ON s.dt = DATE_SUB(CURDATE(), INTERVAL n DAY) " +
            "LEFT JOIN (" +
            "  SELECT DATE(created_at) AS dt, COUNT(*) AS aiDialogues " +
            "  FROM ai_call_log WHERE created_at >= DATE_SUB(CURDATE(), INTERVAL (#{days} - 1) DAY) " +
            "  GROUP BY DATE(created_at)" +
            ") a ON a.dt = DATE_SUB(CURDATE(), INTERVAL n DAY) " +
            "LEFT JOIN (" +
            "  SELECT DATE(created_at) AS dt, COUNT(*) AS newUsers " +
            "  FROM user WHERE created_at >= DATE_SUB(CURDATE(), INTERVAL (#{days} - 1) DAY) " +
            "  GROUP BY DATE(created_at)" +
            ") u ON u.dt = DATE_SUB(CURDATE(), INTERVAL n DAY) " +
            "ORDER BY n DESC")
    List<Map<String, Object>> getTrend(@Param("days") int days);

    // === OJ 判题分布 ===
    @Select("SELECT status as name, COUNT(*) as value FROM submission GROUP BY status")
    List<Map<String, Object>> getOJStatusDistribution();

    // === 最多提交的 OJ 题目 Top 5 ===
    @Select("SELECT p.title AS title, p.submission_count AS submissions, p.difficulty AS difficulty " +
            "FROM oj_problem p ORDER BY p.submission_count DESC LIMIT 5")
    List<Map<String, Object>> getTopOJProblems();

    // === 最多浏览的面试题 Top 5 ===
    @Select("SELECT p.title AS title, p.view_count AS views, p.difficulty AS difficulty, p.category AS category " +
            "FROM interview_problem p WHERE p.status = 'ACTIVE' AND (p.is_deleted = 0 OR p.is_deleted IS NULL) " +
            "ORDER BY p.view_count DESC LIMIT 5")
    List<Map<String, Object>> getTopInterviewProblems();
}
