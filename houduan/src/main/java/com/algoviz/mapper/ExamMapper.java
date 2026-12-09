package com.algoviz.mapper;

import com.algoviz.entity.ExamPaper;
import com.algoviz.entity.ExamPaperQuestion;
import com.algoviz.entity.ExamRecord;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface ExamMapper {

    // ==================== 题目候选池 ====================

    @Select("""
            <script>
            SELECT id AS questionId, problem_no AS problemNo, title, difficulty, tags, category
            FROM interview_problem
            WHERE status = 'ACTIVE' AND is_deleted = 0 AND difficulty = #{difficulty}
            <if test="knowledgePoints != null and knowledgePoints.size() > 0">
              AND (
                <foreach collection="knowledgePoints" item="kw" separator=" OR ">
                  tags LIKE CONCAT('%', #{kw}, '%') OR category LIKE CONCAT('%', #{kw}, '%')
                </foreach>
              )
            </if>
            ORDER BY RAND()
            LIMIT #{limit}
            </script>
            """)
    List<ExamPaperQuestion> findCandidates(@Param("difficulty") String difficulty,
                                           @Param("knowledgePoints") List<String> knowledgePoints,
                                           @Param("limit") int limit);

    /** 按题目 ID 批量查询基础信息（手工组卷使用） */
    @Select("""
            <script>
            SELECT id AS questionId, problem_no AS problemNo, title, difficulty, tags, category
            FROM interview_problem
            WHERE is_deleted = 0 AND id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<ExamPaperQuestion> findQuestionsByIds(@Param("ids") List<Long> ids);

    // ==================== 试卷 ====================

    @Insert("""
            INSERT INTO exam_paper (title, description, source, visibility, question_count, total_score,
                                    difficulty_ratio, knowledge_points, time_limit_minutes, status, created_by, created_by_name)
            VALUES (#{title}, #{description}, #{source}, #{visibility}, #{questionCount}, #{totalScore},
                    #{difficultyRatio}, #{knowledgePoints}, #{timeLimitMinutes}, #{status}, #{createdBy}, #{createdByName})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertPaper(ExamPaper paper);

    @Update("""
            UPDATE exam_paper SET title = #{title}, description = #{description},
                question_count = #{questionCount}, total_score = #{totalScore},
                difficulty_ratio = #{difficultyRatio}, knowledge_points = #{knowledgePoints},
                time_limit_minutes = #{timeLimitMinutes}, source = #{source}, visibility = #{visibility}
            WHERE id = #{id}
            """)
    int updatePaper(ExamPaper paper);

    @Update("UPDATE exam_paper SET status = #{status} WHERE id = #{id}")
    int updatePaperStatus(@Param("id") Long id, @Param("status") String status);

    @Delete("DELETE FROM exam_paper WHERE id = #{id}")
    int deletePaper(@Param("id") Long id);

    @Select("SELECT * FROM exam_paper WHERE id = #{id}")
    ExamPaper findPaperById(@Param("id") Long id);

    @Select("""
            <script>
            SELECT * FROM exam_paper
            <where>
                <if test="keyword != null and keyword != ''">
                    AND title LIKE CONCAT('%', #{keyword}, '%')
                </if>
                <if test="source != null and source != ''">AND source = #{source}</if>
                <if test="status != null and status != ''">AND status = #{status}</if>
                <if test="visibility != null and visibility != ''">AND visibility = #{visibility}</if>
            </where>
            ORDER BY created_at DESC, id DESC
            LIMIT #{offset}, #{limit}
            </script>
            """)
    List<ExamPaper> findPapers(@Param("keyword") String keyword, @Param("source") String source,
                               @Param("status") String status, @Param("visibility") String visibility,
                               @Param("offset") int offset, @Param("limit") int limit);

    @Select("""
            <script>
            SELECT COUNT(*) FROM exam_paper
            <where>
                <if test="keyword != null and keyword != ''">
                    AND title LIKE CONCAT('%', #{keyword}, '%')
                </if>
                <if test="source != null and source != ''">AND source = #{source}</if>
                <if test="status != null and status != ''">AND status = #{status}</if>
                <if test="visibility != null and visibility != ''">AND visibility = #{visibility}</if>
            </where>
            </script>
            """)
    int countPapers(@Param("keyword") String keyword, @Param("source") String source,
                    @Param("status") String status, @Param("visibility") String visibility);

    /** 前台可见试卷：已发布且（公开或本人创建） */
    @Select("""
            SELECT * FROM exam_paper
            WHERE status = 'PUBLISHED' AND (visibility = 'PUBLIC' OR created_by = #{userId})
            ORDER BY created_at DESC, id DESC
            LIMIT 100
            """)
    List<ExamPaper> findUserPapers(@Param("userId") Long userId);

    // ==================== 试卷题目 ====================

    @Insert("""
            INSERT INTO exam_paper_question (paper_id, question_id, sort_order, score, group_name)
            VALUES (#{paperId}, #{questionId}, #{sortOrder}, #{score}, #{groupName})
            """)
    int insertPaperQuestion(ExamPaperQuestion question);

    @Delete("DELETE FROM exam_paper_question WHERE paper_id = #{paperId}")
    int deletePaperQuestions(@Param("paperId") Long paperId);

    @Select("""
            SELECT pq.id, pq.paper_id AS paperId, pq.question_id AS questionId, pq.sort_order AS sortOrder,
                   pq.score, pq.group_name AS groupName,
                   p.problem_no AS problemNo, p.title, p.difficulty, p.tags, p.category,
                   p.description, p.solution
            FROM exam_paper_question pq
            JOIN interview_problem p ON p.id = pq.question_id
            WHERE pq.paper_id = #{paperId}
            ORDER BY pq.sort_order ASC, pq.id ASC
            """)
    List<ExamPaperQuestion> findQuestionsByPaper(@Param("paperId") Long paperId);

    // ==================== 考试记录 ====================

    @Insert("""
            INSERT INTO exam_record (paper_id, user_id, status, total_count, started_at)
            VALUES (#{paperId}, #{userId}, 'ONGOING', #{totalCount}, NOW())
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertRecord(ExamRecord record);

    @Update("""
            UPDATE exam_record
            SET answers_json = #{answersJson}, answered_count = #{answeredCount},
                duration_seconds = #{durationSeconds}, status = 'SUBMITTED', submitted_at = NOW()
            WHERE id = #{id}
            """)
    int submitRecord(ExamRecord record);

    @Select("""
            SELECT r.*, p.title AS paperTitle, u.username, u.nickname
            FROM exam_record r
            LEFT JOIN exam_paper p ON p.id = r.paper_id
            LEFT JOIN user u ON u.id = r.user_id
            WHERE r.id = #{id}
            """)
    ExamRecord findRecordById(@Param("id") Long id);

    @Select("""
            SELECT r.*, p.title AS paperTitle
            FROM exam_record r
            LEFT JOIN exam_paper p ON p.id = r.paper_id
            WHERE r.user_id = #{userId}
            ORDER BY r.started_at DESC, r.id DESC
            LIMIT 100
            """)
    List<ExamRecord> findUserRecords(@Param("userId") Long userId);

    @Select("""
            <script>
            SELECT r.*, p.title AS paperTitle, u.username, u.nickname
            FROM exam_record r
            LEFT JOIN exam_paper p ON p.id = r.paper_id
            LEFT JOIN user u ON u.id = r.user_id
            <where>
                <if test="paperId != null">AND r.paper_id = #{paperId}</if>
                <if test="userId != null">AND r.user_id = #{userId}</if>
                <if test="keyword != null and keyword != ''">
                    AND (p.title LIKE CONCAT('%', #{keyword}, '%')
                         OR u.username LIKE CONCAT('%', #{keyword}, '%')
                         OR u.nickname LIKE CONCAT('%', #{keyword}, '%'))
                </if>
            </where>
            ORDER BY r.started_at DESC, r.id DESC
            LIMIT #{offset}, #{limit}
            </script>
            """)
    List<ExamRecord> findRecords(@Param("paperId") Long paperId, @Param("userId") Long userId,
                                 @Param("keyword") String keyword,
                                 @Param("offset") int offset, @Param("limit") int limit);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM exam_record r
            LEFT JOIN exam_paper p ON p.id = r.paper_id
            LEFT JOIN user u ON u.id = r.user_id
            <where>
                <if test="paperId != null">AND r.paper_id = #{paperId}</if>
                <if test="userId != null">AND r.user_id = #{userId}</if>
                <if test="keyword != null and keyword != ''">
                    AND (p.title LIKE CONCAT('%', #{keyword}, '%')
                         OR u.username LIKE CONCAT('%', #{keyword}, '%')
                         OR u.nickname LIKE CONCAT('%', #{keyword}, '%'))
                </if>
            </where>
            </script>
            """)
    int countRecords(@Param("paperId") Long paperId, @Param("userId") Long userId,
                     @Param("keyword") String keyword);

    @Delete("DELETE FROM exam_record WHERE paper_id = #{paperId}")
    int deleteRecordsByPaper(@Param("paperId") Long paperId);
}
