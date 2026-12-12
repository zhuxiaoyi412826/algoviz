package com.algoviz.commerce;

import com.algoviz.config.AuthInterceptor;
import com.algoviz.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

public final class CommerceSession {
    private CommerceSession() {}
    public static Long userId(HttpServletRequest request) {
        HttpSession session=request.getSession(false);
        if(session==null) return null;
        Object value=session.getAttribute(AuthInterceptor.SESSION_USER);
        if(value instanceof User user && user.getId()!=null) return user.getId().longValue();
        return null;
    }
    public static Long requireUserId(HttpServletRequest request) {
        Long id=userId(request);
        if(id==null) throw new IllegalStateException("请先登录");
        return id;
    }
}
