package lk.agrimarket.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple in-memory sliding-window rate limiter keyed by client address.
 * Sensitive auth endpoints get a much tighter budget (brute-force / OTP-guessing protection).
 * Behind a reverse proxy set server.forward-headers-strategy=native so getRemoteAddr is the real client.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW_MS = 60_000;
    private final int authLimit;
    private final int apiLimit;

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private volatile long lastCleanup = System.currentTimeMillis();

    public RateLimitFilter(@org.springframework.beans.factory.annotation.Value("${app.rate-limit.auth:15}") int authLimit,
                           @org.springframework.beans.factory.annotation.Value("${app.rate-limit.api:400}") int apiLimit) {
        this.authLimit = authLimit;
        this.apiLimit = apiLimit;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String path = req.getRequestURI();
        boolean sensitive = path.startsWith("/api/auth/") && !path.equals("/api/auth/refresh");
        String key = (sensitive ? "auth:" : "api:") + req.getRemoteAddr();
        int limit = sensitive ? authLimit : apiLimit;

        long now = System.currentTimeMillis();
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        boolean allowed;
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > WINDOW_MS) q.pollFirst();
            allowed = q.size() < limit;
            if (allowed) q.addLast(now);
        }
        cleanup(now);
        if (!allowed) {
            res.setStatus(429);
            res.setContentType("application/json");
            res.setHeader("Retry-After", "60");
            res.getWriter().write("{\"error\":\"TOO_MANY_REQUESTS\",\"message\":\"Too many requests. Please wait a minute.\"}");
            return;
        }
        chain.doFilter(req, res);
    }

    private void cleanup(long now) {
        if (now - lastCleanup < WINDOW_MS) return;
        lastCleanup = now;
        hits.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().isEmpty() || now - e.getValue().peekLast() > WINDOW_MS;
            }
        });
    }
}
