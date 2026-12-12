package com.algoviz.service;

import com.algoviz.config.AuthInterceptor;
import com.algoviz.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * AI 调用用户上下文
 *
 * <p>普通请求线程可直接从 HttpSession / X-User-Id 解析调用人；
 * SSE 流式接口在子线程中执行，RequestContextHolder 会失效，
 * 因此需要先在请求线程 capture，再在子线程 bind。</p>
 */
public final class AiUsageContext {

    private static final ThreadLocal<Snapshot> HOLDER = new ThreadLocal<>();

    private AiUsageContext() {}

    /** 调用人快照 */
    public static final class Snapshot {
        private final Long userId;
        private final String username;
        private final String scene;

        public Snapshot(Long userId, String username, String scene) {
            this.userId = userId;
            this.username = username;
            this.scene = scene;
        }

        public Long getUserId() { return userId; }
        public String getUsername() { return username; }
        public String getScene() { return scene; }
    }

    public static void bind(Snapshot snapshot) {
        if (snapshot == null) HOLDER.remove();
        else HOLDER.set(snapshot);
    }

    public static Snapshot get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    /**
     * 从当前请求解析调用人；子线程（无请求上下文）返回 null。
     */
    public static Snapshot captureFromRequest() {
        Snapshot bound = HOLDER.get();
        if (bound != null) return bound;
        try {
            if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) {
                return null;
            }
            HttpServletRequest request = attrs.getRequest();
            String scene = request.getRequestURI();

            Long userId = null;
            String username = null;
            HttpSession session = request.getSession(false);
            Object cached = session == null ? null : session.getAttribute(AuthInterceptor.SESSION_USER);
            if (cached instanceof User user) {
                userId = user.getId() == null ? null : user.getId().longValue();
                username = user.getUsername();
            }
            if (userId == null) {
                String header = request.getHeader("X-User-Id");
                if (header != null && !header.isBlank()) {
                    try {
                        userId = Long.parseLong(header.trim());
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            return new Snapshot(userId, username, scene);
        } catch (Exception e) {
            return null;
        }
    }
}
