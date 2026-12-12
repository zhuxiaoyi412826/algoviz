package com.algoviz.controller;

import com.algoviz.common.exception.UnauthorizedException;
import com.algoviz.config.AuthInterceptor;
import com.algoviz.dto.interview.PageResult;
import com.algoviz.entity.User;
import com.algoviz.entity.UserFeed;
import com.algoviz.service.UserFeedService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/feed")
@RequiredArgsConstructor
@Tag(name = "关注动态", description = "当前用户关注对象的社区动态")
public class UserFeedController {
    private final UserFeedService feedService;

    @Operation(summary = "查询关注动态")
    @GetMapping
    public Map<String, Object> feed(@RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "20") int pageSize,
                                    HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object value = session == null ? null : session.getAttribute(AuthInterceptor.SESSION_USER);
        if (!(value instanceof User user)) throw new UnauthorizedException();
        PageResult<UserFeed> result = feedService.feed(user.getId().longValue(), page, pageSize);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("data", result);
        return response;
    }
}
