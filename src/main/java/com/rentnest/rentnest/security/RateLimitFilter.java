package com.rentnest.rentnest.security;

import com.rentnest.rentnest.exception.TooManyAttemptsException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Limits how often one address can use the public forms in 15 minutes. */
@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {
    private static final String ENQUIRIES = "/api/public/listings/enquiries";
    private static final Map<String, Integer> LIMITS = Map.of(
            "/api/auth/login", 30,
            "/api/auth/forgot-password", 5,
            "/api/auth/reset-password", 20,
            "/api/auth/accept-invite", 20,
            "/api/auth/link", 60,
            "/api/public/companies", 10,
            ENQUIRIES, 10);

    private final RateLimiter rateLimiter;
    private final JsonErrorWriter errors;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !LIMITS.containsKey(limitKey(request));
    }

    /** Enquiries about every listing count together. */
    private static String limitKey(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/api/public/listings/") && path.endsWith("/enquiries") ? ENQUIRIES : path;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = limitKey(request);
        try {
            rateLimiter.check(path + "|" + request.getRemoteAddr(), LIMITS.get(path));
        } catch (TooManyAttemptsException e) {
            errors.write(response, 429, e.getMessage());
            return;
        }
        chain.doFilter(request, response);
    }
}
