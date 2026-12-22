package com.example.notification.config;

import com.example.notification.domain.AuthenticatedUser;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * A budget per signed-in user. Not a component: it is only in the security chain, after the token was checked. Calls
 * without a valid token pass, because the chain answers them with 401 before they reach the database.
 */
class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimiter limiter;
    private final RateLimitProperties limits;
    private final MeterRegistry meterRegistry;
    private final ProblemWriter problemWriter;

    RateLimitFilter(
            RateLimiter limiter, RateLimitProperties limits, MeterRegistry meterRegistry, ProblemWriter problemWriter) {
        this.limiter = limiter;
        this.limits = limits;
        this.meterRegistry = meterRegistry;
        this.problemWriter = problemWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (limits.enabled()
                && authentication != null
                && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            boolean stream = request.getRequestURI().endsWith("/notifications/stream");
            String rule = stream ? "notification-stream" : "notification";
            long wait = limiter.tryConsume(
                    rule + ":user:" + user.userId(), stream ? limits.streamPerMinute() : limits.requestsPerMinute());
            if (wait > 0) {
                meterRegistry.counter("wallet.ratelimit.rejected", "rule", rule).increment();
                response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(wait));
                problemWriter.write(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "RATE_LIMITED",
                        "Too many requests. Retry after " + wait + " seconds.",
                        request,
                        response);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
