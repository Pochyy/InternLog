package com.internlog.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private static final class Window {
        private long resetAt;
        private int count;
    }

    private final AppProperties properties;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitFilter(AppProperties properties) {
        this.properties = properties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        AppProperties.RateLimit limits = properties.getRateLimit();

        if (limits.isDisabled() || !path.startsWith("/api")) {
            chain.doFilter(request, response);
            return;
        }

        int max = path.startsWith("/api/auth") ? limits.getAuthMax() : limits.getGlobalMax();
        if (max <= 0) {
            chain.doFilter(request, response);
            return;
        }

        long now = System.currentTimeMillis();
        long windowMs = Math.max(1, limits.getWindowSeconds()) * 1000L;
        String key = (path.startsWith("/api/auth") ? "auth:" : "global:") + request.getRemoteAddr();
        Window window = windows.computeIfAbsent(key, ignored -> new Window());

        synchronized (window) {
            if (window.resetAt <= now) {
                window.count = 0;
                window.resetAt = now + windowMs;
            }
            window.count += 1;

            int remaining = Math.max(0, max - window.count);
            response.setHeader("X-RateLimit-Limit", String.valueOf(max));
            response.setHeader("X-RateLimit-Remaining", String.valueOf(remaining));
            response.setHeader("X-RateLimit-Reset", String.valueOf(window.resetAt / 1000));

            if (window.count > max) {
                long retryAfter = Math.max(1, (window.resetAt - now) / 1000);
                response.setStatus(429);
                response.setHeader("Retry-After", String.valueOf(retryAfter));
                response.setContentType("application/json");
                response.getWriter().write(
                        "{\"success\":false,\"message\":\"Too many requests. Please wait "
                                + retryAfter + " seconds and try again.\",\"data\":null}");
                return;
            }
        }

        if (windows.size() > 5000) {
            windows.entrySet().removeIf(entry -> entry.getValue().resetAt <= now);
        }

        chain.doFilter(request, response);
    }
}
