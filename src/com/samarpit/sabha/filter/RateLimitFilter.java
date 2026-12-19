package com.samarpit.sabha.filter;

import com.samarpit.sabha.infra.RedisClient;
import com.samarpit.sabha.util.SecurityGuard;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Per-IP Rate Limiter protecting auth & mutation endpoints against bots and runaway traffic.
 * Uses Redis counters when REDIS_HOST is configured (shared across replicas), with an
 * in-memory fixed-window fallback when Redis is not configured.
 */
public class RateLimitFilter implements Filter {
    private static final int WINDOW_SECONDS = 60;
    private static final int AUTH_LIMIT_PER_MIN = 25;
    private static final int MUTATION_LIMIT_PER_MIN = 120;

    private static final ConcurrentHashMap<String, WindowCounter> LOCAL_COUNTERS = new ConcurrentHashMap<>();

    private static final class WindowCounter {
        final long windowBucket;
        final AtomicInteger count = new AtomicInteger(0);

        WindowCounter(long windowBucket) {
            this.windowBucket = windowBucket;
        }
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        String method = req.getMethod();
        String ctx = req.getContextPath();
        String path = req.getRequestURI().substring(ctx.length());

        // Set CDN-friendly Cache-Control headers for static assets
        if (path.startsWith("/assets/")) {
            resp.setHeader("Cache-Control", "public, max-age=86400, stale-while-revalidate=3600");
            chain.doFilter(request, response);
            return;
        }

        if ("/health".equals(path) || !"POST".equalsIgnoreCase(method)) {
            chain.doFilter(request, response);
            return;
        }

        boolean isAuthPost = "/login".equals(path) || "/register".equals(path);
        int limit = isAuthPost ? AUTH_LIMIT_PER_MIN : MUTATION_LIMIT_PER_MIN;
        String bucketName = isAuthPost ? "auth" : "write";
        String clientIp = resolveClientIp(req);
        long currentBucket = System.currentTimeMillis() / (WINDOW_SECONDS * 1000L);
        String key = "rl:" + bucketName + ":" + clientIp + ":" + currentBucket;

        long count = RedisClient.incrWithTtl(key, WINDOW_SECONDS);
        if (count < 0) {
            count = incrementLocal(bucketName + ":" + clientIp, currentBucket);
        }

        resp.setHeader("X-RateLimit-Limit", String.valueOf(limit));
        resp.setHeader("X-RateLimit-Remaining", String.valueOf(Math.max(0, limit - count)));

        if (count > limit) {
            SecurityGuard.logSecurityEvent("rate_limit_exceeded", bucketName, clientIp,
                    "Exceeded " + limit + "/min on " + path);
            resp.setStatus(429);
            resp.setHeader("Retry-After", String.valueOf(WINDOW_SECONDS));
            resp.setContentType("text/plain; charset=UTF-8");
            resp.getWriter().write("Too many requests. Please wait a minute and try again.");
            return;
        }

        chain.doFilter(request, response);
    }

    private long incrementLocal(String localKey, long currentBucket) {
        if (LOCAL_COUNTERS.size() > 5000) {
            LOCAL_COUNTERS.clear();
        }
        WindowCounter wc = LOCAL_COUNTERS.compute(localKey, (k, existing) ->
                (existing == null || existing.windowBucket != currentBucket)
                        ? new WindowCounter(currentBucket)
                        : existing
        );
        return wc.count.incrementAndGet();
    }

    private String resolveClientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        String realIp = req.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return req.getRemoteAddr();
    }
}
