package com.algoviz.controller;

import com.algoviz.common.exception.UnauthorizedException;
import com.algoviz.config.AuthInterceptor;
import com.algoviz.entity.User;
import com.algoviz.service.UserFollowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/follows")
@RequiredArgsConstructor
@Tag(name = "用户关注", description = "关注、取消关注与关注状态")
public class UserFollowController {
    private final UserFollowService followService;

    @Operation(summary = "关注用户")
    @PutMapping("/{userId}")
    public Map<String, Object> follow(@PathVariable Long userId, HttpServletRequest request) {
        Long currentUserId = requireUserId(request);
        return success(followService.follow(currentUserId, userId));
    }

    @Operation(summary = "取消关注用户")
    @DeleteMapping("/{userId}")
    public Map<String, Object> unfollow(@PathVariable Long userId, HttpServletRequest request) {
        Long currentUserId = requireUserId(request);
        return success(followService.unfollow(currentUserId, userId));
    }

    @Operation(summary = "查询用户关注状态")
    @GetMapping("/{userId}")
    public Map<String, Object> status(@PathVariable Long userId, HttpServletRequest request) {
        return success(followService.status(optionalUserId(request), userId));
    }

    private static Long optionalUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object value = session == null ? null : session.getAttribute(AuthInterceptor.SESSION_USER);
        return value instanceof User user ? user.getId().longValue() : null;
    }

    private static Long requireUserId(HttpServletRequest request) {
        Long userId = optionalUserId(request);
        if (userId == null) throw new UnauthorizedException();
        return userId;
    }

    private static Map<String, Object> success(Object data) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", data);
        return result;
    }
}
