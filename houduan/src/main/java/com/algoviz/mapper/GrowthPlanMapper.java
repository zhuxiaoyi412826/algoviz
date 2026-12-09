package com.algoviz.mapper;

import com.algoviz.entity.GrowthPlan;
import com.algoviz.entity.GrowthPlanDay;
import com.algoviz.entity.GrowthPlanDayProblem;
import com.algoviz.entity.LearningSetting;
import org.apache.ibatis.annotations.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface GrowthPlanMapper {

    @Insert("""
            INSERT INTO growth_plan
                (user_id, title, goal, status, source, start_date, end_date, duration_days,
                 daily_problem_count, daily_learning_minutes)
            VALUES (#{userId}, #{title}, #{goal}, #{status}, #{source}, #{startDate}, #{endDate},
                    #{durationDays}, #{dailyProblemCount}, #{dailyLearningMinutes})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertPlan(GrowthPlan plan);

    @Update("""
            UPDATE growth_plan SET title=#{title}, goal=#{goal}, source=#{source}, start_date=#{startDate},
                end_date=#{endDate}, duration_days=#{durationDays}, daily_problem_count=#{dailyProblemCount},
                daily_learning_minutes=#{dailyLearningMinutes}, updated_at=NOW()
            WHERE id=#{id} AND user_id=#{userId} AND status='DRAFT'
            """)
    int updateDraft(GrowthPlan plan);

    @Select("SELECT * FROM growth_plan WHERE id=#{id}")
    GrowthPlan findPlanById(Long id);

    @Select("SELECT * FROM growth_plan WHERE user_id=#{userId} AND status='ACTIVE' ORDER BY activated_at DESC, id DESC LIMIT 1")
    GrowthPlan findActivePlan(Long userId);

    @Select("SELECT * FROM growth_plan WHERE user_id=#{userId} AND status='DRAFT' ORDER BY updated_at DESC, id DESC LIMIT 1")
    GrowthPlan findLatestDraft(Long userId);

    @Select("""
            <script>
            SELECT * FROM growth_plan WHERE user_id=#{userId}
            <if test="status != null and status != ''">AND status=#{status}</if>
            ORDER BY created_at DESC, id DESC
            </script>
            """)
    List<GrowthPlan> findPlans(@Param("userId") Long userId, @Param("status") String status);

    @Select("""
            SELECT p.id, p.title, p.goal, p.status, p.source,
                   p.start_date AS startDate, p.end_date AS endDate,
                   p.duration_days AS durationDays, p.daily_problem_count AS dailyProblemCount,
                   p.daily_learning_minutes AS dailyLearningMinutes,
                   p.activated_at AS activatedAt, p.created_at AS createdAt,
                   COUNT(dp.id) AS totalProblems,
                   COALESCE(SUM(CASE WHEN dp.status='AC' THEN 1 ELSE 0 END), 0) AS completedProblems,
                   COUNT(DISTINCT CASE WHEN d.status='COMPLETED' THEN d.id END) AS completedDays,
                   COUNT(DISTINCT d.id) AS totalDays
            FROM growth_plan p
            LEFT JOIN growth_plan_day d ON d.plan_id=p.id
            LEFT JOIN growth_plan_day_problem dp ON dp.day_id=d.id
            WHERE p.user_id=#{userId}
            GROUP BY p.id
            ORDER BY p.created_at DESC, p.id DESC
            """)
    List<Map<String, Object>> findPlanSummaries(@Param("userId") Long userId);

    @Update("UPDATE growth_plan SET status='ARCHIVED', updated_at=NOW() WHERE user_id=#{userId} AND status='ACTIVE'")
    int archiveActivePlans(Long userId);

    @Update("UPDATE growth_plan SET status='ACTIVE', activated_at=NOW(), updated_at=NOW() WHERE id=#{id} AND user_id=#{userId} AND status='DRAFT'")
    int activateDraft(@Param("id") Long id, @Param("userId") Long userId);

    @Update("UPDATE growth_plan SET status='ARCHIVED', updated_at=NOW() WHERE id=#{id} AND user_id=#{userId} AND status IN ('DRAFT','ACTIVE')")
    int archivePlan(@Param("id") Long id, @Param("userId") Long userId);

    @Insert("""
            INSERT INTO growth_plan_day (plan_id, day_number, task_date, title, learning_content)
            VALUES (#{planId}, #{dayNumber}, #{taskDate}, #{title}, #{learningContent})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertDay(GrowthPlanDay day);

    @Insert("""
            INSERT INTO growth_plan_day_problem (day_id, problem_id, sort_order, is_core)
            VALUES (#{dayId}, #{problemId}, #{sortOrder}, #{isCore})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertDayProblem(GrowthPlanDayProblem problem);

    @Select("SELECT * FROM growth_plan_day WHERE plan_id=#{planId} ORDER BY day_number")
    List<GrowthPlanDay> findDays(Long planId);

    @Select("""
            SELECT dp.*, p.problem_no, p.title, p.difficulty
            FROM growth_plan_day_problem dp
            JOIN growth_plan_day d ON d.id=dp.day_id
            LEFT JOIN oj_problem p ON p.id=dp.problem_id
            WHERE d.plan_id=#{planId}
            ORDER BY d.day_number, dp.sort_order, dp.id
            """)
    List<GrowthPlanDayProblem> findDayProblems(Long planId);

    @Delete("DELETE dp FROM growth_plan_day_problem dp JOIN growth_plan_day d ON d.id=dp.day_id WHERE d.plan_id=#{planId}")
    int deleteDayProblems(Long planId);

    @Delete("DELETE FROM growth_plan_day WHERE plan_id=#{planId}")
    int deleteDays(Long planId);

    @Select("""
            SELECT d.id FROM growth_plan_day d
            JOIN growth_plan p ON p.id=d.plan_id
            JOIN growth_plan_day_problem dp ON dp.day_id=d.id
            WHERE p.user_id=#{userId} AND p.status='ACTIVE' AND dp.problem_id=#{problemId} AND dp.status='PENDING'
            """)
    List<Long> findPendingDayIds(@Param("userId") Long userId, @Param("problemId") Long problemId);

    @Update("""
            UPDATE growth_plan_day_problem dp
            JOIN growth_plan_day d ON d.id=dp.day_id
            JOIN growth_plan p ON p.id=d.plan_id
            SET dp.status='AC', dp.accepted_at=NOW()
            WHERE p.user_id=#{userId} AND p.status='ACTIVE' AND dp.problem_id=#{problemId} AND dp.status='PENDING'
            """)
    int markAccepted(@Param("userId") Long userId, @Param("problemId") Long problemId);

    @Update("""
            UPDATE growth_plan_day d SET d.status='COMPLETED', d.completed_at=NOW()
            WHERE d.id=#{dayId} AND EXISTS (SELECT 1 FROM growth_plan_day_problem dp WHERE dp.day_id=d.id)
              AND NOT EXISTS (SELECT 1 FROM growth_plan_day_problem dp WHERE dp.day_id=d.id AND dp.status<>'AC')
            """)
    int completeDayIfFinished(Long dayId);

    @Update("""
            UPDATE growth_plan p SET p.status='COMPLETED', p.updated_at=NOW()
            WHERE p.user_id=#{userId} AND p.status='ACTIVE'
              AND EXISTS (SELECT 1 FROM growth_plan_day d WHERE d.plan_id=p.id)
              AND NOT EXISTS (SELECT 1 FROM growth_plan_day d WHERE d.plan_id=p.id AND d.status<>'COMPLETED')
            """)
    int completePlanIfFinished(Long userId);

    @Insert("INSERT IGNORE INTO learning_setting (user_id) VALUES (#{userId})")
    int ensureSetting(Long userId);

    @Select("SELECT * FROM learning_setting WHERE user_id=#{userId}")
    LearningSetting findSetting(Long userId);

    @Update("UPDATE learning_setting SET email_enabled=#{emailEnabled}, reminder_time=#{reminderTime}, updated_at=NOW() WHERE user_id=#{userId}")
    int updateSetting(LearningSetting setting);

    @Select("""
            SELECT u.id AS userId, u.email AS email, u.username AS username,
                   p.id AS planId, p.title AS planTitle
            FROM learning_setting s
            JOIN user u ON u.id=s.user_id AND u.is_deleted=0 AND u.status=1
            JOIN growth_plan p ON p.user_id=s.user_id AND p.status='ACTIVE'
                AND CURDATE() BETWEEN p.start_date AND p.end_date
            WHERE s.email_enabled=1 AND s.reminder_time <= #{nowTime}
              AND (s.last_reminder_date IS NULL OR s.last_reminder_date < #{today})
              AND u.email IS NOT NULL AND u.email<>''
            """)
    List<Map<String, Object>> findReminderCandidates(@Param("nowTime") LocalTime nowTime, @Param("today") LocalDate today);

    @Update("UPDATE learning_setting SET last_reminder_date=#{today}, updated_at=NOW() WHERE user_id=#{userId}")
    int markReminderSent(@Param("userId") Long userId, @Param("today") LocalDate today);
}
