package com.algoviz.mapper;

import com.algoviz.dto.interview.IdCount;
import com.algoviz.entity.OJSolutionComment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OJSolutionCommentMapper {

    /** 用户侧：查询顶层评论（parent_id=0） */
    List<OJSolutionComment> selectTopLevel(@Param("solutionId") Long solutionId,
                                           @Param("offset") int offset,
                                           @Param("limit") int limit);

    int countTopLevel(@Param("solutionId") Long solutionId);

    /** 查询某个顶层评论下的子评论 */
    List<OJSolutionComment> selectReplies(@Param("rootId") Long rootId,
                                          @Param("offset") int offset,
                                          @Param("limit") int limit);

    int countReplies(@Param("rootId") Long rootId);

    /**
     * 一次性批量查询多个顶层评论的子评论数量。
     * 将 N+1 查询（20条=20次COUNT）优化为 1 次 GROUP BY 查询，
     * 在几千条评论场景下速度从秒级降到毫秒级。
     */
    List<IdCount> countRepliesByRootIds(@Param("rootIds") List<Long> rootIds);

    /**
     * 查询某个顶层评论下的所有子评论（任意层级，不做 LIMIT）。
     * 返回扁平列表，由 Service 层在内存中组装成嵌套 children 树。
     */
    List<OJSolutionComment> selectAllRepliesByRootId(@Param("rootId") Long rootId);

    /** 后台：分页查询所有评论 */
    List<OJSolutionComment> selectByPage(@Param("keyword") String keyword,
                                         @Param("auditStatus") String auditStatus,
                                         @Param("offset") int offset,
                                         @Param("limit") int limit);

    int countByPage(@Param("keyword") String keyword,
                    @Param("auditStatus") String auditStatus);

    OJSolutionComment selectById(@Param("id") Long id);

    int insert(OJSolutionComment c);

    int updateAuditStatus(@Param("id") Long id,
                          @Param("auditStatus") String auditStatus,
                          @Param("riskLevel") String riskLevel,
                          @Param("detectSummary") String detectSummary);

    /** 后台：一键通过所有待审核评论（可按关键词过滤），返回受影响行数 */
    int passAllPending(@Param("keyword") String keyword);

    /** 后台：把已通过/已驳回的评论退回待审核 */
    int resetToPending(@Param("id") Long id);

    int updateStatus(@Param("id") Long id, @Param("status") String status);

    int incrementLikeCount(@Param("id") Long id, @Param("delta") int delta);

    int updateRootId(@Param("id") Long id, @Param("rootId") Long rootId);
}
