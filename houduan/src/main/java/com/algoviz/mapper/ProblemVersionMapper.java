package com.algoviz.mapper;

import com.algoviz.entity.ProblemVersion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ProblemVersionMapper {
    Long lockProblem(@Param("problemId") Long problemId);

    Integer findMaxVersionNo(@Param("problemId") Long problemId);

    ProblemVersion findLatest(@Param("problemId") Long problemId);

    List<ProblemVersion> findByProblemId(@Param("problemId") Long problemId);

    ProblemVersion findByIdAndProblemId(@Param("id") Long id, @Param("problemId") Long problemId);

    ProblemVersion findByVersionNo(@Param("problemId") Long problemId, @Param("versionNo") Integer versionNo);

    int insert(ProblemVersion version);
}
