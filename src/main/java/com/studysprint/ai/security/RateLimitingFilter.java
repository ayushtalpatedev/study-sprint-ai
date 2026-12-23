package com.studysprint.ai.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studysprint.ai.config.AppProperties;
import com.studysprint.ai.exception.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Lightweight in-memory sliding-window rate limiter for auth and AI endpoints (no Redis dependency).
 */
@Component
@RequiredArgsConstructor
public class RateLimitingFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000L;

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, Deque<Long>> requestBuckets = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        String method = request.getMethod();

        int limit = -1;
        String bucketPrefix = null;

        if ("POST".equalsIgnoreCase(method) && path.startsWith("/api/v1/auth/")
                && !path.endsWith("/logout")) {
            limit = appProperties.getRateLimit().getAuthRequestsPerMinute();
            bucketPrefix = "AUTH";
        } else if ("POST".equalsIgnoreCase(method) && (path.startsWith("/api/v1/ai/")
                || path.equals("/api/v1/study-plans/generate")
                || (path.startsWith("/api/v1/study-plans/") && path.endsWith("/regenerate")))) {
            limit = appProperties.getRateLimit().getAiRequestsPerMinute();
            bucketPrefix = "AI";
        }

        if (limit > 0) {
            String key = bucketPrefix + ":" + resolveClientIp(request);
            if (!tryAcquire(key, limit)) {
                response.setStatus(429);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                ApiError err = ApiError.of(429, "Too Many Requests",
                        "Rate limit exceeded. Please wait a minute before trying again.", path);
                response.getWriter().write(objectMapper.writeValueAsString(err));
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean tryAcquire(String key, int maxRequests) {
        long now = Instant.now().toEpochMilli();
        Deque<Long> timestamps = requestBuckets.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > WINDOW_MS) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
