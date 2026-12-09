package com.algoviz.mapper;

import com.algoviz.entity.ProblemReport;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ProblemReportMapper {
    int insert(ProblemReport report);

    ProblemReport findById(@Param("id") Long id);

    List<ProblemReport> findByPage(@Param("status") String status,
                                   @Param("problemId") Long problemId,
                                   @Param("keyword") String keyword,
                                   @Param("offset") int offset,
                                   @Param("size") int size);

    int countByConditions(@Param("status") String status,
                          @Param("problemId") Long problemId,
                          @Param("keyword") String keyword);

    int handle(@Param("id") Long id,
               @Param("status") String status,
               @Param("adminReply") String adminReply,
               @Param("handledBy") String handledBy);
}
