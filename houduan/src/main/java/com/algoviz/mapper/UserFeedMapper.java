package com.algoviz.mapper;

import com.algoviz.entity.UserFeed;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserFeedMapper {
    int insertIgnore(UserFeed feed);

    List<UserFeed> findFeed(@Param("userId") Long userId,
                            @Param("offset") int offset,
                            @Param("limit") int limit);

    int countFeed(@Param("userId") Long userId);
}
