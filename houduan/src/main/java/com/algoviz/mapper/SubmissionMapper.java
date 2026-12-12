package com.algoviz.mapper;

import com.algoviz.entity.Submission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface SubmissionMapper {
    
    /**
     * 获取所有提交记录
     */
    List<Submission> getAllSubmissions();
    
    /**
     * 根据用户ID获取提交记录
     */
    List<Submission> getSubmissionsByUserId(@Param("userId") Long userId);
    
    /**
     * 根据题目ID获取提交记录
     */
    List<Submission> getSubmissionsByProblemId(@Param("problemId") Long problemId);
    
    /**
     * 根据状态获取提交记录
     */
    List<Submission> getSubmissionsByStatus(@Param("status") String status);
    
    /**
     * 根据提交ID获取提交记录
     */
    Submission getSubmissionById(@Param("submissionId") String submissionId);
    
    /**
     * 插入提交记录
     */
    int insertSubmission(Submission submission);
    
    /**
     * 更新提交状态
     */
    int updateSubmissionStatus(@Param("submissionId") String submissionId, 
                               @Param("status") String status,
                               @Param("runtime") Integer runtime,
                               @Param("memory") Integer memory,
                               @Param("errorMessage") String errorMessage,
                               @Param("judgeLog") String judgeLog);
    
    /**
     * 删除提交记录
     */
    int deleteSubmission(@Param("submissionId") String submissionId);
    
    /**
     * 统计用户提交数量
     */
    int countByUserId(@Param("userId") Long userId);
    
    /**
     * 统计题目提交数量
     */
    int countByProblemId(@Param("problemId") Long problemId);
    
    /**
     * 统计AC数量
     */
    int countACByUserId(@Param("userId") Long userId);
    
    /**
     * 获取用户最近提交
     */
    List<Submission> getRecentSubmissionsByUserId(@Param("userId") Long userId, @Param("limit") int limit);

    /**
     * 按用户+题目查询提交记录（题解发布时查是否已 AC）
     */
    List<Submission> findByUserIdAndProblemId(@Param("userId") Long userId, @Param("problemId") Long problemId);

    int countNormalAcceptedExcept(@Param("userId") Long userId,
                                  @Param("problemId") Long problemId,
                                  @Param("submissionId") String submissionId);

    @Select("SELECT COUNT(*) FROM submission WHERE problem_id = #{problemId} AND status = 'AC'")
    int countACByProblemId(@Param("problemId") Long problemId);

    @Select("SELECT COUNT(DISTINCT user_id) FROM submission WHERE problem_id = #{problemId} AND status = 'AC' AND user_id IS NOT NULL")
    int countAcceptedUsersByProblemId(@Param("problemId") Long problemId);

    @Select("SELECT COUNT(DISTINCT problem_id) FROM submission WHERE user_id = #{userId} AND status = 'AC'")
    int countSolvedProblemsByUserId(@Param("userId") Long userId);

    @Select("SELECT COUNT(DISTINCT problem_id) FROM submission WHERE user_id = #{userId}")
    int countAttemptedProblemsByUserId(@Param("userId") Long userId);

    @Select("SELECT MAX(submit_time) FROM submission WHERE user_id = #{userId}")
    LocalDateTime findLastSubmitTimeByUserId(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM submission")
    int countAll();

    @Select("SELECT COUNT(*) FROM submission WHERE status = 'AC'")
    int countAllAC();

    @Select("SELECT COUNT(DISTINCT user_id) FROM submission WHERE status = 'AC' AND user_id IS NOT NULL")
    int countAllAcceptedUsers();

    @Select("SELECT p.difficulty AS difficulty, COUNT(DISTINCT p.id) AS problemCount, " +
            "COUNT(s.id) AS submissionCount, " +
            "COUNT(DISTINCT CASE WHEN s.status = 'AC' AND s.user_id IS NOT NULL THEN s.user_id END) AS acceptedCount, " +
            "COALESCE(ROUND(SUM(CASE WHEN s.status = 'AC' THEN 1 ELSE 0 END) * 100.0 / NULLIF(COUNT(s.id), 0), 2), 0) AS acRate " +
            "FROM oj_problem p LEFT JOIN submission s ON s.problem_id = p.id " +
            "GROUP BY p.difficulty ORDER BY FIELD(p.difficulty, 'easy', 'medium', 'hard')")
    List<Map<String, Object>> getDifficultyStatistics();
}