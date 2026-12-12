package com.algoviz.mapper;

import com.algoviz.entity.UserFollow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserFollowMapper {
    UserFollow find(@Param("followerId") Long followerId, @Param("followingId") Long followingId);

    int insertIgnore(UserFollow follow);

    int delete(@Param("followerId") Long followerId, @Param("followingId") Long followingId);

    int countFollowers(@Param("userId") Long userId);

    int countFollowing(@Param("userId") Long userId);
}
