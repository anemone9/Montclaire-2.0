package com.comp4348.store.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import java.util.List;

@Configuration
public class ApiRateLimits implements WebMvcConfigurer, HandlerInterceptor {
    private record Policy(String name, int maximum, int seconds) {}
    private static final Policy LOGIN = new Policy("login", 10, 60);
    private static final Policy BROWSE = new Policy("browse", 30, 1);
    private static final Policy ORDER = new Policy("order", 5, 60);
    private final DefaultRedisScript<Long> script = new DefaultRedisScript<>();
    private final StringRedisTemplate redis;
    private final boolean enabled;

    public ApiRateLimits(StringRedisTemplate redis, @Value("${store.limits.enabled:true}") boolean enabled) {
        this.redis = redis;
        this.enabled = enabled;
        script.setLocation(new ClassPathResource("rate-limit.lua"));
        script.setResultType(Long.class);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        if (enabled) registry.addInterceptor(this).addPathPatterns("/api/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        String route = req.getMethod() + " " + req.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        Policy policy = switch (route) {
            case "POST /api/auth/login" -> LOGIN;
            case "GET /api/products", "GET /api/products/{id}" -> BROWSE;
            case "POST /api/orders" -> ORDER;
            default -> null;
        };
        if (policy == null) return true;
        String identity = policy == ORDER ? req.getUserPrincipal().getName() : req.getRemoteAddr();
        String key = "montclaire:limit:" + policy.name() + ":" + identity;
        try {
            Long wait = redis.execute(script, List.of(key), Integer.toString(policy.maximum()), Integer.toString(policy.seconds()));
            if (wait == null) throw new IllegalStateException("Missing Redis script response");
            if (wait == 0) return true;
            res.setHeader("Retry-After", Long.toString(wait));
            res.setStatus(429);
            res.setContentType("application/json");
            res.getWriter().write("{\"message\":\"Too many requests\"}");
        } catch (DataAccessException unavailable) {
            if (policy == BROWSE) return true;
            res.sendError(503, "Rate limiter unavailable");
        }
        return false;
    }
}
