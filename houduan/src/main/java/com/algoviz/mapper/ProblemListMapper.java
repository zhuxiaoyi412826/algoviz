package com.algoviz.mapper;

import com.algoviz.entity.OJProblem;
import com.algoviz.entity.ProblemList;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ProblemListMapper {
    List<ProblemList> findByUserId(@Param("userId") Long userId);

    ProblemList findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    ProblemList findDefaultByUserId(@Param("userId") Long userId);

    int insert(ProblemList problemList);

    int insertDefault(@Param("userId") Long userId, @Param("name") String name);

    int update(ProblemList problemList);

    int deleteByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    int deleteItems(@Param("listId") Long listId);

    List<OJProblem> findProblemsByListId(@Param("listId") Long listId);

    int insertItem(@Param("listId") Long listId, @Param("problemId") Long problemId);

    int deleteItem(@Param("listId") Long listId, @Param("problemId") Long problemId);
}
