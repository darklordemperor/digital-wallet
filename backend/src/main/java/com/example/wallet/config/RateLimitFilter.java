package com.example.wallet.config;

import com.example.wallet.identity.adapter.in.security.JwtAuthenticationFilter;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Rejects bursts on brute-force and money-moving endpoints with {@code 429 RATE_LIMITED}.
 *
 * <p>Not a {@code @Component}: it is added to the security chain after {@link JwtAuthenticationFilter} so the
 * authenticated user is known; registering it as a servlet filter too would run it before authentication.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimiter limiter;
    private final RateLimitProperties properties;
    private final MeterRegistry meterRegistry;

    public RateLimitFilter(RateLimiter limiter, RateLimitProperties properties, MeterRegistry meterRegistry) {
        this.limiter = limiter;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !properties.enabled() || !"POST".equals(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Rule rule = ruleFor(request.getRequestURI());
        if (rule != null) {
            String key = rule.name + ':' + (rule.perUser ? userKey(request) : "ip:" + request.getRemoteAddr());
            long retryAfter = limiter.tryConsume(key, rule.perMinute);
            if (retryAfter > 0) {
                meterRegistry
                        .counter("wallet.ratelimit.rejected", "rule", rule.name)
                        .increment();
                writeTooManyRequests(request, response, retryAfter);
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private Rule ruleFor(String path) {
        return switch (path) {
            case "/api/v1/auth/login", "/api/v1/auth/register" -> new Rule("auth", properties.authPerMinute(), false);
            case "/api/v1/auth/refresh", "/api/v1/auth/logout" ->
                new Rule("refresh", properties.refreshPerMinute(), false);
            case "/api/v1/transfers", "/api/v1/bank-transfers" ->
                new Rule("transfer", properties.transferPerMinute(), true);
            case "/api/v1/topups" -> new Rule("topup", properties.topupPerMinute(), true);
            case "/api/v1/auth/login/mfa",
                    "/api/v1/auth/passkey/options",
                    "/api/v1/auth/passkey",
                    "/api/v1/auth/password/forgot",
                    "/api/v1/auth/password/reset",
                    "/api/v1/auth/email/verify" -> new Rule("auth", properties.authPerMinute(), false);
            case "/api/v1/me/password",
                    "/api/v1/me/passkeys/options",
                    "/api/v1/me/2fa/enable",
                    "/api/v1/me/2fa/disable" -> new Rule("password", properties.authPerMinute(), true);
            // Lookups reveal a masked name: budget them so phone/account numbers cannot be enumerated quickly.
            case "/api/v1/recipients/lookup",
                    "/api/v1/me/aliases",
                    "/api/v1/transfers/otp",
                    "/api/v1/bank-transfers/otp" -> new Rule("lookup", properties.transferPerMinute(), true);
            default -> null;
        };
    }

    private static String userKey(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return "user:" + user.userId();
        }
        // Unauthenticated calls are rejected later with 401; still budget them per IP.
        return "ip:" + request.getRemoteAddr();
    }

    private static void writeTooManyRequests(HttpServletRequest request, HttpServletResponse response, long retryAfter)
            throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        String requestIdField = requestId != null ? ",\"requestId\":\"" + escapeJson(requestId) + "\"" : "";
        String body = "{"
                + "\"type\":\"https://wallet.example.com/errors/rate-limited\","
                + "\"title\":\"Too Many Requests\","
                + "\"status\":429,"
                + "\"detail\":\"Too many requests. Retry after " + retryAfter + " seconds.\","
                + "\"instance\":\"" + escapeJson(request.getRequestURI()) + "\","
                + "\"code\":\"RATE_LIMITED\""
                + requestIdField
                + TraceIdResponseFilter.problemField(response)
                + "}";
        response.getWriter().write(body);
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private record Rule(String name, int perMinute, boolean perUser) {}
}
