package com.algoviz.mapper;

import com.algoviz.entity.AlgorithmExamPaper;
import com.algoviz.entity.AlgorithmExamQuestion;
import com.algoviz.entity.AlgorithmExamRecord;
import com.algoviz.entity.AlgorithmExamSubmission;
import com.algoviz.entity.Submission;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface AlgorithmExamMapper {

    @Select("""
            <script>
            SELECT p.id, p.id AS problemId, p.problem_no AS problemNo, p.title, p.difficulty,
                   p.tags, p.companies, p.description, p.template
            FROM oj_problem p
            WHERE p.status = 'ACTIVE'
              AND p.difficulty = #{difficulty}
            <if test="knowledgePoints != null and knowledgePoints.size() > 0">
              AND (
                <foreach collection="knowledgePoints" item="kw" separator=" OR ">
                  p.tags LIKE CONCAT('%', #{kw}, '%')
                </foreach>
              )
            </if>
            ORDER BY RAND()
            LIMIT #{limit}
            </script>
            """)
    List<AlgorithmExamQuestion> findCandidates(@Param("difficulty") String difficulty,
                                               @Param("knowledgePoints") List<String> knowledgePoints,
                                               @Param("limit") int limit);

    @Select("""
            <script>
            SELECT p.id, p.id AS problemId, p.problem_no AS problemNo, p.title, p.difficulty,
                   p.tags, p.companies, p.description, p.template
            FROM oj_problem p
            WHERE p.status = 'ACTIVE'
              AND p.id IN
              <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<AlgorithmExamQuestion> findValidProblemsByIds(@Param("ids") List<Long> ids);

    @Select("""
            <script>
            SELECT p.id, p.id AS problemId, p.problem_no AS problemNo, p.title, p.difficulty,
                   p.tags, p.companies, p.description, p.template
            FROM oj_problem p
            WHEREAND p.status = 'ACTIVE'
            <if test="keyword != null and keyword != ''">
              AND (p.title LIKE CONCAT('%', #{keyword}, '%')
                   OR p.problem_no LIKE CONCAT('%', #{keyword}, '%')
                   OR p.tags LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="difficulty != null and difficulty != ''">AND p.difficulty = #{difficulty}</if>
            ORDER BY p.id ASC
            LIMIT #{offset}, #{limit}
            </script>
            """)
    List<AlgorithmExamQuestion> findCandidatePage(@Param("keyword") String keyword,
                                                  @Param("difficulty") String difficulty,
                                                  @Param("offset") int offset,
                                                  @Param("limit") int limit);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM oj_problem p
            WHEREAND p.status = 'ACTIVE'
            <if test="keyword != null and keyword != ''">
              AND (p.title LIKE CONCAT('%', #{keyword}, '%')
                   OR p.problem_no LIKE CONCAT('%', #{keyword}, '%')
                   OR p.tags LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="difficulty != null and difficulty != ''">AND p.difficulty = #{difficulty}</if>
            </script>
            """)
    int countCandidates(@Param("keyword") String keyword, @Param("difficulty") String difficulty);

    @Select("""
            SELECT DISTINCT p.tags
            FROM oj_problem p
            WHERE p.status = 'ACTIVE' AND p.tags IS NOT NULL AND TRIM(p.tags) != ''
            """)
    List<String> findCandidateTags();

    @Insert("""
            INSERT INTO algorithm_exam_paper
                (title, description, source, visibility, question_count, total_score,
                 difficulty_ratio, knowledge_points, time_limit_minutes, status, created_by, created_by_name)
            VALUES
                (#{title}, #{description}, #{source}, #{visibility}, #{questionCount}, #{totalScore},
                 #{difficultyRatio}, #{knowledgePoints}, #{timeLimitMinutes}, #{status}, #{createdBy}, #{createdByName})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertPaper(AlgorithmExamPaper paper);

    @Update("""
            UPDATE algorithm_exam_paper
            SET title = #{title}, description = #{description}, visibility = #{visibility},
                question_count = #{questionCount}, total_score = #{totalScore},
                difficulty_ratio = #{difficultyRatio}, knowledge_points = #{knowledgePoints},
                time_limit_minutes = #{timeLimitMinutes}, status = #{status}
            WHERE id = #{id}
            """)
    int updatePaper(AlgorithmExamPaper paper);

    @Update("UPDATE algorithm_exam_paper SET status = #{status} WHERE id = #{id}")
    int updatePaperStatus(@Param("id") Long id, @Param("status") String status);

    @Select("SELECT * FROM algorithm_exam_paper WHERE id = #{id}")
    AlgorithmExamPaper findPaperById(@Param("id") Long id);

    @Select("SELECT * FROM algorithm_exam_paper WHERE id = #{id} FOR UPDATE")
    AlgorithmExamPaper lockPaperById(@Param("id") Long id);

    @Select("""
            <script>
            SELECT * FROM algorithm_exam_paper
            <where>
                <if test="keyword != null and keyword != ''">AND title LIKE CONCAT('%', #{keyword}, '%')</if>
                <if test="source != null and source != ''">AND source = #{source}</if>
                <if test="status != null and status != ''">AND status = #{status}</if>
                <if test="visibility != null and visibility != ''">AND visibility = #{visibility}</if>
            </where>
            ORDER BY created_at DESC, id DESC
            LIMIT #{offset}, #{limit}
            </script>
            """)
    List<AlgorithmExamPaper> findPapers(@Param("keyword") String keyword, @Param("source") String source,
                                        @Param("status") String status, @Param("visibility") String visibility,
                                        @Param("offset") int offset, @Param("limit") int limit);

    @Select("""
            <script>
            SELECT COUNT(*) FROM algorithm_exam_paper
            <where>
                <if test="keyword != null and keyword != ''">AND title LIKE CONCAT('%', #{keyword}, '%')</if>
                <if test="source != null and source != ''">AND source = #{source}</if>
                <if test="status != null and status != ''">AND status = #{status}</if>
                <if test="visibility != null and visibility != ''">AND visibility = #{visibility}</if>
            </where>
            </script>
            """)
    int countPapers(@Param("keyword") String keyword, @Param("source") String source,
                    @Param("status") String status, @Param("visibility") String visibility);

    @Select("""
            SELECT * FROM algorithm_exam_paper
            WHERE status = 'PUBLISHED' AND (visibility = 'PUBLIC' OR created_by = #{userId})
            ORDER BY created_at DESC, id DESC
            LIMIT 100
            """)
    List<AlgorithmExamPaper> findUserPapers(@Param("userId") Long userId);

    @Insert("""
            INSERT INTO algorithm_exam_question (paper_id, problem_id, sort_order, score, group_name)
            VALUES (#{paperId}, #{problemId}, #{sortOrder}, #{score}, #{groupName})
            """)
    int insertQuestion(AlgorithmExamQuestion question);

    @Select("""
            SELECT q.id, q.paper_id AS paperId, q.problem_id AS problemId, q.sort_order AS sortOrder,
                   q.score, q.group_name AS groupName,
                   p.problem_no AS problemNo, p.title, p.difficulty, p.tags, p.companies,
                   p.description, p.template
            FROM algorithm_exam_question q
            JOIN oj_problem p ON p.id = q.problem_id
            WHERE q.paper_id = #{paperId}
            ORDER BY q.sort_order ASC, q.id ASC
            """)
    List<AlgorithmExamQuestion> findQuestionsByPaper(@Param("paperId") Long paperId);

    @Select("""
            SELECT q.id, q.paper_id AS paperId, q.problem_id AS problemId, q.sort_order AS sortOrder,
                   q.score, q.group_name AS groupName,
                   p.problem_no AS problemNo, p.title, p.difficulty, p.tags, p.companies,
                   p.description, p.template
            FROM algorithm_exam_question q
            JOIN oj_problem p ON p.id = q.problem_id
            WHERE q.paper_id = #{paperId} AND q.problem_id = #{problemId}
            """)
    AlgorithmExamQuestion findPaperProblem(@Param("paperId") Long paperId, @Param("problemId") Long problemId);

    @Delete("DELETE FROM algorithm_exam_question WHERE paper_id = #{paperId}")
    int deleteQuestionsByPaper(@Param("paperId") Long paperId);

    @Delete("DELETE FROM algorithm_exam_paper WHERE id = #{id}")
    int deletePaper(@Param("id") Long id);

    @Insert("""
            INSERT INTO algorithm_exam_record
                (paper_id, user_id, status, score, accepted_count, total_count,
                 duration_seconds, started_at, deadline_at)
            VALUES
                (#{paperId}, #{userId}, 'ONGOING', 0, 0, #{totalCount},
                 0, #{startedAt}, #{deadlineAt})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertRecord(AlgorithmExamRecord record);

    @Select("""
            SELECT r.*, p.title AS paperTitle, u.username, u.nickname
            FROM algorithm_exam_record r
            LEFT JOIN algorithm_exam_paper p ON p.id = r.paper_id
            LEFT JOIN user u ON u.id = r.user_id
            WHERE r.id = #{id}
            """)
    AlgorithmExamRecord findRecordById(@Param("id") Long id);

    @Select("SELECT * FROM algorithm_exam_record WHERE id = #{id} FOR UPDATE")
    AlgorithmExamRecord lockRecordById(@Param("id") Long id);

    @Select("""
            SELECT * FROM algorithm_exam_record
            WHERE paper_id = #{paperId} AND user_id = #{userId} AND status = 'ONGOING'
            ORDER BY id DESC LIMIT 1
            """)
    AlgorithmExamRecord findOngoingRecord(@Param("paperId") Long paperId, @Param("userId") Long userId);

    @Select("""
            SELECT r.*, p.title AS paperTitle
            FROM algorithm_exam_record r
            LEFT JOIN algorithm_exam_paper p ON p.id = r.paper_id
            WHERE r.user_id = #{userId}
            ORDER BY r.started_at DESC, r.id DESC
            LIMIT 100
            """)
    List<AlgorithmExamRecord> findUserRecords(@Param("userId") Long userId);

    @Select("""
            <script>
            SELECT r.*, p.title AS paperTitle, u.username, u.nickname
            FROM algorithm_exam_record r
            LEFT JOIN algorithm_exam_paper p ON p.id = r.paper_id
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
    List<AlgorithmExamRecord> findRecords(@Param("paperId") Long paperId, @Param("userId") Long userId,
                                          @Param("keyword") String keyword,
                                          @Param("offset") int offset, @Param("limit") int limit);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM algorithm_exam_record r
            LEFT JOIN algorithm_exam_paper p ON p.id = r.paper_id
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

    @Update("""
            UPDATE algorithm_exam_record
            SET status = 'SUBMITTED', duration_seconds = #{durationSeconds}, submitted_at = #{submittedAt}
            WHERE id = #{id} AND status = 'ONGOING'
            """)
    int submitRecord(AlgorithmExamRecord record);

    @Delete("DELETE FROM algorithm_exam_record WHERE paper_id = #{paperId}")
    int deleteRecordsByPaper(@Param("paperId") Long paperId);

    @Insert("""
            INSERT INTO algorithm_exam_submission (record_id, problem_id, submission_id)
            VALUES (#{recordId}, #{problemId}, #{submissionId})
            """)
    int insertSubmissionLink(AlgorithmExamSubmission submission);

    @Select("""
            SELECT * FROM algorithm_exam_submission
            WHERE record_id = #{recordId} AND submission_id = #{submissionId}
            """)
    AlgorithmExamSubmission findSubmissionLink(@Param("recordId") Long recordId,
                                               @Param("submissionId") String submissionId);

    @Select("SELECT record_id FROM algorithm_exam_submission WHERE submission_id = #{submissionId}")
    Long findRecordIdBySubmissionId(@Param("submissionId") String submissionId);

    @Select("""
            SELECT s.*
            FROM algorithm_exam_submission es
            JOIN submission s ON s.submission_id = es.submission_id
            WHERE es.record_id = #{recordId}
            ORDER BY s.submit_time ASC, s.id ASC
            """)
    List<Submission> findSubmissionsByRecord(@Param("recordId") Long recordId);

    @Delete("""
            DELETE FROM algorithm_exam_submission
            WHERE record_id IN (SELECT id FROM algorithm_exam_record WHERE paper_id = #{paperId})
            """)
    int deleteSubmissionLinksByPaper(@Param("paperId") Long paperId);

    @Update("""
            UPDATE algorithm_exam_record r
            LEFT JOIN (
                SELECT r2.id AS record_id,
                       COALESCE(SUM(CASE WHEN ac.problem_id IS NOT NULL THEN q.score ELSE 0 END), 0) AS score,
                       COUNT(ac.problem_id) AS accepted_count
                FROM algorithm_exam_record r2
                JOIN algorithm_exam_question q ON q.paper_id = r2.paper_id
                LEFT JOIN (
                    SELECT es.record_id, es.problem_id
                    FROM algorithm_exam_submission es
                    JOIN submission s ON s.submission_id = es.submission_id
                    WHERE es.record_id = #{recordId} AND s.status = 'AC'
                    GROUP BY es.record_id, es.problem_id
                ) ac ON ac.record_id = r2.id AND ac.problem_id = q.problem_id
                WHERE r2.id = #{recordId}
                GROUP BY r2.id
            ) stat ON stat.record_id = r.id
            SET r.score = COALESCE(stat.score, 0), r.accepted_count = COALESCE(stat.accepted_count, 0)
            WHERE r.id = #{recordId}
            """)
    int recalculateScore(@Param("recordId") Long recordId);

    default void recalculateBySubmissionId(String submissionId) {
        Long recordId = findRecordIdBySubmissionId(submissionId);
        if (recordId != null) {
            recalculateScore(recordId);
        }
    }
}
