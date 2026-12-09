package com.algoviz.mapper;

import com.algoviz.entity.DailyProblemEntry;
import com.algoviz.entity.OJProblem;
import org.apache.ibatis.annotations.*;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface DailyProblemMapper {

    @Select("""
            SELECT p.* FROM oj_daily_problem dp JOIN oj_problem p ON p.id=dp.problem_id
            WHERE dp.problem_date=#{date} AND p.status='ACTIVE'
            """)
    OJProblem findPlatformProblem(LocalDate date);

    @Select("""
            SELECT dp.*, p.problem_no, p.title, p.difficulty, p.status
            FROM oj_daily_problem dp LEFT JOIN oj_problem p ON p.id=dp.problem_id
            WHERE dp.problem_date=#{date}
            """)
    DailyProblemEntry findEntry(LocalDate date);

    @Select("""
            <script>
            SELECT dp.*, p.problem_no, p.title, p.difficulty, p.status
            FROM oj_daily_problem dp LEFT JOIN oj_problem p ON p.id=dp.problem_id
            WHERE 1=1
            <if test="startDate != null">AND dp.problem_date &gt;= #{startDate}</if>
            <if test="endDate != null">AND dp.problem_date &lt;= #{endDate}</if>
            ORDER BY dp.problem_date DESC LIMIT 400
            </script>
            """)
    List<DailyProblemEntry> findEntries(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    @Insert("""
            INSERT INTO oj_daily_problem (problem_id, problem_date, created_by)
            VALUES (#{problemId}, #{problemDate}, #{createdBy})
            ON DUPLICATE KEY UPDATE problem_id=VALUES(problem_id), created_by=VALUES(created_by), created_at=NOW()
            """)
    int upsert(DailyProblemEntry entry);

    @Delete("DELETE FROM oj_daily_problem WHERE problem_date=#{date}")
    int delete(LocalDate date);

    @Insert("INSERT IGNORE INTO oj_daily_checkin (user_id, checkin_date, problem_id) VALUES (#{userId}, #{date}, #{problemId})")
    int checkin(@Param("userId") Long userId, @Param("date") LocalDate date, @Param("problemId") Long problemId);

    @Select("SELECT checkin_date FROM oj_daily_checkin WHERE user_id=#{userId} ORDER BY checkin_date DESC LIMIT 500")
    List<LocalDate> findCheckinDates(Long userId);

    @Select("SELECT COUNT(*) FROM oj_daily_checkin WHERE user_id=#{userId} AND checkin_date=#{date}")
    int isCheckedIn(@Param("userId") Long userId, @Param("date") LocalDate date);
}
