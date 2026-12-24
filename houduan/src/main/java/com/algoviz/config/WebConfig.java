package com.algoviz.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    private AuthInterceptor authInterceptor;

    @Autowired
    private RateLimitInterceptor rateLimitInterceptor;

    @Autowired
    private NonceReplayInterceptor nonceReplayInterceptor;

    @Autowired
    private GraphqlSaAuthInterceptor graphqlSaAuthInterceptor;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Knife4j 资源映射
        registry.addResourceHandler("/doc.html")
                .addResourceLocations("classpath:/META-INF/resources/");
        
        registry.addResourceHandler("/webjars/**")
                .addResourceLocations("classpath:/META-INF/resources/webjars/");
        
        // 管理后台路径
        registry.addResourceHandler("/admin/**")
                .addResourceLocations("file:../houtai/dist/")
                .setCachePeriod(0);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 0) 接口级 IP 限流（防 CC 攻击）
        registry.addInterceptor(rateLimitInterceptor).addPathPatterns("/api/**");

        // 0.5) 防重放（nonce + 时间戳 + Redis 去重；未携带 nonce 的请求兼容放行）
        registry.addInterceptor(nonceReplayInterceptor).addPathPatterns("/api/**");

        // 0.6) GraphQL 商品管理：统一 Sa-Token 登录校验（面板页 /graphiql 不拦截）
        registry.addInterceptor(graphqlSaAuthInterceptor)
                .addPathPatterns("/graphql", "/graphql/**");

        // 1) 注册登录拦截器：Cookie + Session + 14天双重校验
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                // 公开接口：登录流程本身、验证码获取、登出等不拦截
                .excludePathPatterns(
                        "/api/captcha",
                        "/api/captcha/**",
                        "/api/login",
                        "/api/login/account",
                        "/api/login/email",
                        "/api/login/email-code",
                        "/api/login/send-email-code",
                        "/api/login/register",
                        "/api/login/verification-code",
                        "/api/login/check-status",
                        "/api/login/logout",
                        // 后台 AI 生成题目保留原管理端调用方式；AI 助手与 AI 代码能力必须登录
                        "/api/ai/generate-problems",
                        "/api/ai/generate-problems/**",
                        // 密码重置（忘记密码、重置密码，不需要登录）
                        "/api/password",
                        "/api/password/**",
                        // 测试接口
                        "/api/password/test-generate-token",
                        // 金币商品浏览（公开，购买需登录）
                        "/api/coin/products",
                        "/api/coin/products/**",
                        // 人民币商品浏览（公开，前台商品中心展示，购买走支付流程）
                        "/api/products",
                        "/api/products/**",
                        // 后台管理接口（使用独立 Bearer Token 鉴权，不走前台 Cookie/Session）
                        // 注意：Spring Boot 3.x PathPattern 中 /xxx/** 不匹配 /xxx 本身，需同时排除
                        "/api/admin",
                        "/api/admin/**",
                        "/api/system",
                        "/api/system/**",
                        "/api/content",
                        "/api/content/**",
                        "/api/payment/products",
                        "/api/payment/products/**",
                        "/api/payment/callback",
                        "/api/payment/refund-callback",
                        "/api/orders",
                        "/api/orders/**",
                        "/api/coin/admin",
                        "/api/coin/admin/**",
                        // 用户消费与金币统计（后台管理接口，Sa-Token 鉴权）
                        "/api/user-consumption",
                        "/api/user-consumption/**",
                        "/api/interview",
                        "/api/interview/**",
                        "/api/users",
                        "/api/users/**",
                        // OJ 题目管理（后台管理接口，使用独立 Bearer Token 鉴权）
                        "/api/problems",
                        "/api/problems/**",
                        // OJ 用户题解（公开读取；写接口在 Controller 内从 Session 校验身份）
                        "/api/solutions",
                        "/api/solutions/**",
                        // 用户题目投稿（写接口在 Controller 内从 Session / X-User-Id 校验身份）
                        "/api/problem-submissions",
                        "/api/problem-submissions/**",
                        // 关注状态支持匿名查询；关注/取消关注在 Controller 内校验 Session
                        "/api/follows",
                        "/api/follows/**",
                        // 向量检索服务（管理端 Bearer Token 鉴权，用户端公开搜索）
                        "/api/vector",
                        "/api/vector/**",
                        // 算法题目向量管理（后台，走 Sa-Token 鉴权）
                        "/api/algorithm-vector",
                        "/api/algorithm-vector/**",
                        // 内容审核系统（后台 Bearer Token 鉴权）
                        "/api/audit",
                        "/api/audit/**",
                        // 反馈管理（后台接口）
                        "/api/feedback",
                        "/api/feedback/**",
                        // 封禁申诉（公开：被封禁用户无法登录，只能在未登录状态提交；
                        // 管理端查看/处理走 /api/admin/ban-appeals，由 Sa-Token 鉴权）
                        "/api/ban-appeal",
                        "/api/ban-appeal/**",
                        // 公告管理（后台接口）
                        "/api/announcements",
                        "/api/announcements/**",
                        // 更新日志（后台 CRUD，Sa-Token 做管理员鉴权；公开列表另走 /api/public/changelog）
                        "/api/changelog",
                        "/api/changelog/**",
                        // 仪表盘数据（后台接口）
                        "/api/dashboard",
                        "/api/dashboard/**",
                        // 模块访问埋点（公开：未登录访客也计入实时访问量；/api/visit/me 在 Controller 内校验登录）
                        "/api/visit",
                        "/api/visit/**",
                        // 前台公开接口（页脚动态配置等）
                        "/api/public",
                        "/api/public/**",
                        // 第三方授权登录信息查询（公开：告知前端当前已配置哪些 OAuth 平台）
                        "/api/oauth",
                        "/api/oauth/**",
                        // 公开个人主页（匿名可访问；其余 /api/study/** 仍需登录）
                        "/api/study/profile",
                        "/api/study/profile/**",
                        // Knife4j / Swagger 文档资源
                        "/doc.html",
                        "/webjars/**",
                        "/v3/api-docs/**",
                        "/swagger-resources/**",
                        "/favicon.ico"
                );
    }
}
