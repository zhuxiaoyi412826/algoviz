package com.algoviz.mapper;

import com.algoviz.entity.ProblemSubmission;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface ProblemSubmissionMapper {

    @Insert("INSERT INTO problem_submission (type, title, difficulty, tags, category, description, input_format, output_format, " +
            "code_template, solution, user_id, username, status, created_at, updated_at) VALUES (" +
            "#{type}, #{title}, #{difficulty}, #{tags}, #{category}, #{description}, #{inputFormat}, #{outputFormat}, " +
            "#{codeTemplate}, #{solution}, #{userId}, #{username}, #{status}, NOW(), NOW())")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ProblemSubmission submission);

    @Select("<script>" +
            "SELECT * FROM problem_submission WHERE 1 = 1 " +
            "<if test='type != null and type != \"\"'> AND type = #{type} </if>" +
            "<if test='status != null and status != \"\"'> AND status = #{status} </if>" +
            "<if test='keyword != null and keyword != \"\"'> AND (title LIKE CONCAT('%', #{keyword}, '%') OR username LIKE CONCAT('%', #{keyword}, '%')) </if>" +
            "ORDER BY id DESC LIMIT #{offset}, #{limit}" +
            "</script>")
    List<ProblemSubmission> selectPage(@Param("type") String type,
                                       @Param("status") String status,
                                       @Param("keyword") String keyword,
                                       @Param("offset") int offset,
                                       @Param("limit") int limit);

    @Select("<script>" +
            "SELECT COUNT(*) FROM problem_submission WHERE 1 = 1 " +
            "<if test='type != null and type != \"\"'> AND type = #{type} </if>" +
            "<if test='status != null and status != \"\"'> AND status = #{status} </if>" +
            "<if test='keyword != null and keyword != \"\"'> AND (title LIKE CONCAT('%', #{keyword}, '%') OR username LIKE CONCAT('%', #{keyword}, '%')) </if>" +
            "</script>")
    int countPage(@Param("type") String type,
                  @Param("status") String status,
                  @Param("keyword") String keyword);

    @Select("SELECT * FROM problem_submission WHERE id = #{id}")
    ProblemSubmission selectById(Long id);

    @Update("UPDATE problem_submission SET status = #{status}, review_comment = #{reviewComment}, " +
            "reviewed_by = #{reviewedBy}, reviewed_at = NOW(), target_id = #{targetId}, updated_at = NOW() WHERE id = #{id}")
    int updateReview(@Param("id") Long id,
                     @Param("status") String status,
                     @Param("reviewComment") String reviewComment,
                     @Param("reviewedBy") String reviewedBy,
                     @Param("targetId") Long targetId);
}
