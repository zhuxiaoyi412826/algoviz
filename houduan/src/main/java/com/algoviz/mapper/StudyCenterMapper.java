package com.algoviz.mapper;

import com.algoviz.entity.Submission;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface StudyCenterMapper {

    // ==================== 错题本 ====================

    @Select("""
            SELECT p.id AS problemId, p.problem_no AS problemNo, p.title, p.difficulty, p.tags,
                   COUNT(s.id) AS submitCount,
                   SUM(CASE WHEN s.status = 'AC' THEN 1 ELSE 0 END) AS acCount,
                   SUM(CASE WHEN s.status <> 'AC' THEN 1 ELSE 0 END) AS wrongCount,
                   MAX(s.submit_time) AS lastSubmitTime
            FROM submission s
            JOIN oj_problem p ON p.id = s.problem_id
            WHERE s.user_id = #{userId}
            GROUP BY p.id, p.problem_no, p.title, p.difficulty, p.tags
            HAVING acCount = 0
            ORDER BY wrongCount DESC, lastSubmitTime DESC
            LIMIT 200
            """)
    List<Map<String, Object>> findWrongBook(@Param("userId") Long userId);

    @Select("""
            SELECT problem_id AS problemId, status
            FROM submission WHERE user_id = #{userId}
            ORDER BY submit_time DESC, id DESC LIMIT 600
            """)
    List<Map<String, Object>> findRecentStatuses(@Param("userId") Long userId);

    @Select("""
            SELECT status FROM submission
            WHERE user_id = #{userId} AND problem_id = #{problemId}
            ORDER BY submit_time DESC, id DESC LIMIT 3
            """)
    List<String> findRecentProblemStatuses(@Param("userId") Long userId, @Param("problemId") Long problemId);

    // ==================== 单题提交历史 ====================

    @Select("""
            SELECT * FROM submission
            WHERE user_id = #{userId} AND problem_id = #{problemId}
            ORDER BY submit_time DESC, id DESC LIMIT 60
            """)
    List<Submission> findUserProblemSubmissions(@Param("userId") Long userId, @Param("problemId") Long problemId);

    @Select("""
            SELECT COUNT(*) FROM submission
            WHERE problem_id = #{problemId} AND status = 'AC' AND runtime IS NOT NULL
            """)
    int countAcceptedRuntimes(@Param("problemId") Long problemId);

    @Select("""
            SELECT COUNT(*) FROM submission
            WHERE problem_id = #{problemId} AND status = 'AC' AND runtime IS NOT NULL AND runtime > #{runtime}
            """)
    int countAcceptedRuntimeGreater(@Param("problemId") Long problemId, @Param("runtime") int runtime);

    // ==================== 排行榜 ====================

    @Select("""
            <script>
            SELECT u.id AS userId, u.username, u.nickname, u.avatar_url AS avatar,
                   COUNT(DISTINCT s.problem_id) AS score, MAX(s.submit_time) AS lastActiveAt
            FROM submission s
            JOIN user u ON u.id = s.user_id
            WHERE s.status = 'AC' AND s.user_id IS NOT NULL AND u.is_deleted = 0 AND u.status = 1
            <if test="start != null">AND s.submit_time &gt;= #{start}</if>
            GROUP BY u.id, u.username, u.nickname, u.avatar_url
            ORDER BY score DESC, lastActiveAt ASC
            LIMIT 100
            </script>
            """)
    List<Map<String, Object>> leaderboardSolved(@Param("start") LocalDateTime start);

    @Select("""
            <script>
            SELECT u.id AS userId, u.username, u.nickname, u.avatar_url AS avatar,
                   COUNT(*) AS score, MAX(c.checkin_date) AS lastActiveAt
            FROM oj_daily_checkin c
            JOIN user u ON u.id = c.user_id
            WHERE u.is_deleted = 0 AND u.status = 1
            <if test="startDate != null">AND c.checkin_date &gt;= #{startDate}</if>
            GROUP BY u.id, u.username, u.nickname, u.avatar_url
            ORDER BY score DESC
            LIMIT 100
            </script>
            """)
    List<Map<String, Object>> leaderboardCheckin(@Param("startDate") LocalDate startDate);

    @Select("""
            <script>
            SELECT u.id AS userId, u.username, u.nickname, u.avatar_url AS avatar,
                   COUNT(*) AS score, MAX(dp.accepted_at) AS lastActiveAt
            FROM growth_plan_day_problem dp
            JOIN growth_plan_day d ON d.id = dp.day_id
            JOIN growth_plan p ON p.id = d.plan_id
            JOIN user u ON u.id = p.user_id
            WHERE dp.status = 'AC' AND dp.accepted_at IS NOT NULL AND u.is_deleted = 0 AND u.status = 1
            <if test="start != null">AND dp.accepted_at &gt;= #{start}</if>
            GROUP BY u.id, u.username, u.nickname, u.avatar_url
            ORDER BY score DESC
            LIMIT 100
            </script>
            """)
    List<Map<String, Object>> leaderboardPlan(@Param("start") LocalDateTime start);

    // ==================== 公开个人主页 ====================

    @Select("""
            SELECT id, username, nickname, avatar_url AS avatar, created_at AS createdAt
            FROM user WHERE id = #{userId} AND is_deleted = 0
            """)
    Map<String, Object> findUserBasic(@Param("userId") Long userId);

    @Select("""
            SELECT DATE(submit_time) AS day, COUNT(*) AS count
            FROM submission
            WHERE user_id = #{userId} AND submit_time >= #{start}
            GROUP BY DATE(submit_time)
            """)
    List<Map<String, Object>> findSubmissionHeatmap(@Param("userId") Long userId, @Param("start") LocalDateTime start);

    @Select("""
            SELECT p.difficulty AS difficulty,
                   COUNT(DISTINCT p.id) AS attempted,
                   COUNT(DISTINCT CASE WHEN s.status = 'AC' THEN p.id END) AS solved
            FROM submission s
            JOIN oj_problem p ON p.id = s.problem_id
            WHERE s.user_id = #{userId}
            GROUP BY p.difficulty
            """)
    List<Map<String, Object>> findDifficultyStats(@Param("userId") Long userId);

    @Select("""
            SELECT DISTINCT p.tags FROM submission s
            JOIN oj_problem p ON p.id = s.problem_id
            WHERE s.user_id = #{userId} AND s.status = 'AC' AND p.tags IS NOT NULL AND p.tags <> ''
            """)
    List<String> findSolvedTags(@Param("userId") Long userId);

    @Select("""
            SELECT p.id AS problemId, p.problem_no AS problemNo, p.title, p.difficulty,
                   MAX(s.submit_time) AS acceptedAt
            FROM submission s
            JOIN oj_problem p ON p.id = s.problem_id
            WHERE s.user_id = #{userId} AND s.status = 'AC'
            GROUP BY p.id, p.problem_no, p.title, p.difficulty
            ORDER BY acceptedAt DESC
            LIMIT 12
            """)
    List<Map<String, Object>> findRecentAccepted(@Param("userId") Long userId);

    // ==================== 周报统计 ====================

    @Select("SELECT COUNT(*) FROM submission WHERE user_id = #{userId} AND submit_time >= #{start}")
    int countSubmissionsSince(@Param("userId") Long userId, @Param("start") LocalDateTime start);

    @Select("SELECT COUNT(*) FROM submission WHERE user_id = #{userId} AND status = 'AC' AND submit_time >= #{start}")
    int countAcceptedSince(@Param("userId") Long userId, @Param("start") LocalDateTime start);

    @Select("SELECT COUNT(DISTINCT problem_id) FROM submission WHERE user_id = #{userId} AND status = 'AC' AND submit_time >= #{start}")
    int countSolvedSince(@Param("userId") Long userId, @Param("start") LocalDateTime start);

    @Select("SELECT COUNT(*) FROM oj_daily_checkin WHERE user_id = #{userId} AND checkin_date >= #{startDate}")
    int countCheckinsSince(@Param("userId") Long userId, @Param("startDate") LocalDate startDate);

    // ==================== 解题进度 / 主页访问 ====================

    @Select("""
            SELECT COUNT(*) AS total,
                   SUM(CASE WHEN LOWER(difficulty) = 'easy' THEN 1 ELSE 0 END) AS easy,
                   SUM(CASE WHEN LOWER(difficulty) = 'medium' THEN 1 ELSE 0 END) AS medium,
                   SUM(CASE WHEN LOWER(difficulty) = 'hard' THEN 1 ELSE 0 END) AS hard
            FROM oj_problem WHERE status = 'ACTIVE'
            """)
    Map<String, Object> findActiveProblemTotals();

    @Insert("""
            INSERT IGNORE INTO user_profile_visit (user_id, visitor_id, visit_date)
            VALUES (#{userId}, #{visitorId}, CURDATE())
            """)
    int recordProfileVisit(@Param("userId") Long userId, @Param("visitorId") Long visitorId);

    @Select("SELECT COUNT(*) FROM user_profile_visit WHERE user_id = #{userId}")
    int countProfileVisits(@Param("userId") Long userId);

    @Select("SELECT COUNT(DISTINCT visitor_id) FROM user_profile_visit WHERE user_id = #{userId}")
    int countProfileVisitors(@Param("userId") Long userId);

    @Select("""
            SELECT COUNT(*) FROM growth_plan_day_problem dp
            JOIN growth_plan_day d ON d.id = dp.day_id
            JOIN growth_plan p ON p.id = d.plan_id
            WHERE p.user_id = #{userId} AND dp.status = 'AC' AND dp.accepted_at >= #{start}
            """)
    int countPlanAcceptedSince(@Param("userId") Long userId, @Param("start") LocalDateTime start);

    // ==================== 周报候选用户 ====================

    @Select("""
            SELECT DISTINCT u.id AS userId, u.username, u.email
            FROM user u
            WHERE u.is_deleted = 0 AND u.status = 1
              AND EXISTS (
                  SELECT 1 FROM submission s
                  WHERE s.user_id = u.id AND s.submit_time >= #{start}
              )
            LIMIT 500
            """)
    List<Map<String, Object>> findWeeklyReportCandidates(@Param("start") LocalDateTime start);
}
