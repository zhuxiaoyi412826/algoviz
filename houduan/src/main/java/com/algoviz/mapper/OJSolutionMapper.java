package com.algoviz.mapper;

import com.algoviz.entity.OJSolution;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OJSolutionMapper {

    /** 用户侧：分页查询已发布题解（排除审核驳回/已删除）—— 完整字段 */
    List<OJSolution> selectPublished(@Param("problemId") Long problemId,
                                     @Param("offset") int offset,
                                     @Param("limit") int limit);

    /** 用户侧：分页查询已发布题解 —— 仅列表页需要的精简字段（排除 idea/process/code 大字段，大幅减少数据传输） */
    List<OJSolution> selectPublishedBrief(@Param("problemId") Long problemId,
                                          @Param("tag") String tag,
                                          @Param("language") String language,
                                          @Param("sort") String sort,
                                          @Param("currentUserId") Long currentUserId,
                                          @Param("offset") int offset,
                                          @Param("limit") int limit);

    int countPublished(@Param("problemId") Long problemId,
                       @Param("tag") String tag,
                       @Param("language") String language,
                       @Param("sort") String sort,
                       @Param("currentUserId") Long currentUserId);

    List<String> selectPublishedLanguages(@Param("problemId") Long problemId);

    /** 后台：分页查询所有题解（含审核中/驳回） */
    List<OJSolution> selectByPage(@Param("keyword") String keyword,
                                  @Param("auditStatus") String auditStatus,
                                  @Param("offset") int offset,
                                  @Param("limit") int limit);

    int countByPage(@Param("keyword") String keyword,
                    @Param("auditStatus") String auditStatus);

    OJSolution selectById(@Param("id") Long id);

    OJSolution selectByIdForUpdate(@Param("id") Long id);

    /** 查询用户自己的题解（编辑页用，返回原文） */
    OJSolution selectByUserAndProblem(@Param("userId") Long userId,
                                      @Param("problemId") Long problemId);

    int insert(OJSolution s);

    int updateById(OJSolution s);

    int updateAuditStatus(@Param("id") Long id,
                          @Param("auditStatus") String auditStatus,
                          @Param("riskLevel") String riskLevel,
                          @Param("detectSummary") String detectSummary);

    /** 后台：一键通过所有待审核题解（可按关键词过滤），返回受影响行数 */
    int passAllPending(@Param("keyword") String keyword);

    /** 后台：把已通过/已驳回的题解退回待审核 */
    int resetToPending(@Param("id") Long id);

    int updateStatus(@Param("id") Long id, @Param("status") String status);

    int updateFeatured(@Param("id") Long id, @Param("featured") boolean featured);

    int incrementViewCount(@Param("id") Long id);

    int incrementLikeCount(@Param("id") Long id, @Param("delta") int delta);

    int incrementCommentCount(@Param("id") Long id, @Param("delta") int delta);

    int countByProblemAndUser(@Param("problemId") Long problemId, @Param("userId") Long userId);
}
