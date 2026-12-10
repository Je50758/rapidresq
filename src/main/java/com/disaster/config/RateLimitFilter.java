package com.disaster.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory write rate limit per client address.
 *
 * <p>Sign-in and registration have a small budget. Other writes under {@code /api/}
 * share a larger budget. Reads are not limited. The window is 60 seconds and each
 * blocked call gets a 429 with a {@code Retry-After} header.</p>
 *
 * <p>The client address is the socket address. A reverse proxy must set the real
 * client address itself; this filter does not trust {@code X-Forwarded-For} because a
 * caller can forge it.</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_SECONDS = 60;
    private static final int MAX_TRACKED_KEYS = 20_000;

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    @Value("${rrq.rate-limit.enabled:true}")
    private boolean enabled;

    @Value("${rrq.rate-limit.login-per-minute:10}")
    private int loginLimit;

    @Value("${rrq.rate-limit.register-per-minute:5}")
    private int registerLimit;

    @Value("${rrq.rate-limit.write-per-minute:60}")
    private int writeLimit;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }

        String bucket = bucketFor(request);
        if (bucket == null) {
            filterChain.doFilter(request, response);
            return;
        }

        int limit = switch (bucket) {
            case "login" -> loginLimit;
            case "register" -> registerLimit;
            default -> writeLimit;
        };

        if (!allow(bucket + "|" + clientAddress(request), limit)) {
            response.setStatus(429);
            response.setContentType("application/json");
            response.setHeader("Retry-After", String.valueOf(WINDOW_SECONDS));
            response.getWriter().write(
                    "{\"status\":429,\"error\":\"Too Many Requests\",\"message\":\"Too many requests. Try again in about a minute.\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    /** Returns the limit group, or null when reads and static files are exempt. */
    private String bucketFor(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (!path.startsWith("/api/")) return null;
        String method = request.getMethod();
        boolean write = "POST".equals(method) || "PUT".equals(method)
                || "PATCH".equals(method) || "DELETE".equals(method);
        if (!write) return null;
        if (path.equals("/api/auth/login")) return "login";
        if (path.startsWith("/api/auth/register")) return "register";
        if (path.startsWith("/api/alerts")) return null;
        return "write";
    }

    private String clientAddress(HttpServletRequest request) {
        String address = request.getRemoteAddr();
        return address != null ? address : "unknown";
    }

    private boolean allow(String key, int limit) {
        long now = Instant.now().getEpochSecond();
        if (hits.size() > MAX_TRACKED_KEYS) {
            hits.clear();
        }
        Deque<Long> window = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() >= WINDOW_SECONDS) {
                window.pollFirst();
            }
            if (window.size() >= limit) {
                return false;
            }
            window.addLast(now);
            return true;
        }
    }
}
