package com.algoviz.mapper;

import com.algoviz.entity.OJSolutionIncentive;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OJSolutionIncentiveMapper {
    int insertIgnore(OJSolutionIncentive incentive);

    OJSolutionIncentive findBySolutionId(@Param("solutionId") Long solutionId);
}
