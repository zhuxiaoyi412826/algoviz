package com.algoviz.mapper;

import com.algoviz.entity.OJSolutionReport;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OJSolutionReportMapper {
    int insert(OJSolutionReport report);

    OJSolutionReport findById(@Param("id") Long id);

    OJSolutionReport findByUserAndSolution(@Param("userId") Long userId,
                                           @Param("solutionId") Long solutionId);

    List<OJSolutionReport> findByPage(@Param("status") String status,
                                      @Param("keyword") String keyword,
                                      @Param("offset") int offset,
                                      @Param("limit") int limit);

    int countByConditions(@Param("status") String status, @Param("keyword") String keyword);

    int handle(@Param("id") Long id,
               @Param("status") String status,
               @Param("adminReply") String adminReply,
               @Param("handledBy") String handledBy);
}
