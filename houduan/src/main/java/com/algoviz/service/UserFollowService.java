package com.algoviz.service;

import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.entity.User;
import com.algoviz.entity.UserFollow;
import com.algoviz.mapper.UserFollowMapper;
import com.algoviz.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserFollowService {
    private final UserFollowMapper followMapper;
    private final UserMapper userMapper;

    public Map<String, Object> follow(Long currentUserId, Long targetUserId) {
        validateTarget(currentUserId, targetUserId);
        UserFollow follow = new UserFollow();
        follow.setFollowerId(currentUserId);
        follow.setFollowingId(targetUserId);
        followMapper.insertIgnore(follow);
        return status(currentUserId, targetUserId);
    }

    public Map<String, Object> unfollow(Long currentUserId, Long targetUserId) {
        validateTarget(currentUserId, targetUserId);
        followMapper.delete(currentUserId, targetUserId);
        return status(currentUserId, targetUserId);
    }

    public Map<String, Object> status(Long currentUserId, Long targetUserId) {
        if (targetUserId == null || userMapper.findById(Math.toIntExact(targetUserId)) == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        boolean following = currentUserId != null
                && followMapper.find(currentUserId, targetUserId) != null;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("following", following);
        data.put("followerCount", followMapper.countFollowers(targetUserId));
        data.put("followingCount", followMapper.countFollowing(targetUserId));
        return data;
    }

    private void validateTarget(Long currentUserId, Long targetUserId) {
        if (currentUserId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (currentUserId.equals(targetUserId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不能关注自己");
        }
        if (targetUserId == null || userMapper.findById(Math.toIntExact(targetUserId)) == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
    }
}
