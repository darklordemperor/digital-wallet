package com.example.wallet.config;

import com.example.wallet.identity.adapter.in.security.JwtAuthenticationFilter;
import com.example.wallet.identity.adapter.out.security.JwtProperties;
import com.example.wallet.identity.domain.model.IdleLimit;
import com.example.wallet.payment.config.PaymentGatewayProperties;
import com.example.wallet.recipient.adapter.out.catalog.BankCatalogProperties;
import com.example.wallet.shared.config.RequestIdFilter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;

@Configuration
@EnableConfigurationProperties({
    JwtProperties.class,
    RateLimitProperties.class,
    BankCatalogProperties.class,
    PaymentGatewayProperties.class
})
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            Environment environment,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            RateLimiter rateLimiter,
            RateLimitProperties rateLimitProperties,
            MeterRegistry meterRegistry,
            CsrfTokenRepository csrfTokenRepository)
            throws Exception {
        boolean isDevProfile = Arrays.asList(environment.getActiveProfiles()).contains("dev");

        // Only these two act on a cookie the browser sends by itself. Every other call needs the bearer token, which
        // another site cannot make the browser send.
        http.csrf(csrf -> csrf.csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        // The default deletes the CSRF cookie on every call that has a bearer token.
                        .sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy())
                        .requireCsrfProtectionMatcher(new OrRequestMatcher(
                                PathPatternRequestMatcher.withDefaults()
                                        .matcher(HttpMethod.POST, "/api/v1/auth/refresh"),
                                PathPatternRequestMatcher.withDefaults()
                                        .matcher(HttpMethod.POST, "/api/v1/auth/logout"))))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(problemDetailEntryPoint())
                        .accessDeniedHandler(problemDetailAccessDeniedHandler()))
                .authorizeHttpRequests(auth -> {
                    // /actuator/prometheus is unauthenticated for scrapers: never publish the backend port publicly.
                    // /api/v1/webhooks/payment-gateway authenticates via HMAC-SHA256 signature header.
                    // /api/v1/webhooks/bank-transfers only makes the application ask the other bank again.
                    auth.requestMatchers(
                                    "/api/v1/auth/**",
                                    "/api/v1/webhooks/payment-gateway",
                                    "/api/v1/webhooks/bank-transfers",
                                    "/.well-known/jwks.json",
                                    "/actuator/health",
                                    "/actuator/health/**",
                                    "/actuator/info",
                                    "/actuator/prometheus")
                            .permitAll();
                    auth.requestMatchers("/api/v1/admin/**").hasRole("ADMIN");
                    // Retail money endpoints are strictly for customer accounts (USER); ADMIN is monitoring-only.
                    auth.requestMatchers(
                                    "/api/v1/wallets/**",
                                    "/api/v1/topups/**",
                                    "/api/v1/transfers/**",
                                    "/api/v1/bank-transfers/**",
                                    "/api/v1/transactions/**",
                                    "/api/v1/scheduled-transfers/**",
                                    "/api/v1/favorites/**",
                                    "/api/v1/cards/**",
                                    "/api/v1/summaries/**",
                                    "/api/v1/recipients/**",
                                    "/api/v1/me/aliases/**")
                            .hasRole("USER");
                    if (isDevProfile) {
                        auth.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
                                .permitAll();
                    }
                    auth.anyRequest().authenticated();
                })
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                // After JWT parsing so per-user budgets can use the authenticated principal.
                .addFilterAfter(
                        new RateLimitFilter(rateLimiter, rateLimitProperties, meterRegistry),
                        JwtAuthenticationFilter.class);

        return http.build();
    }

    /** The page reads this cookie and sends its value back as X-XSRF-TOKEN; Angular's HttpClient does so by default. */
    @Bean
    CsrfTokenRepository csrfTokenRepository(
            JwtProperties jwtProperties, @Value("${wallet.security.secure-cookies:true}") boolean secure) {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookiePath("/");
        repository.setCookieCustomizer(cookie -> {
            cookie.secure(secure).sameSite("Strict");
            // Lives as long as the refresh token cookie. Zero is the repository deleting it.
            if (!cookie.build().getMaxAge().isZero()) {
                cookie.maxAge(jwtProperties.refreshTokenTtlSeconds());
            }
        });
        return repository;
    }

    @Bean
    IdleLimit idleLimit(@Value("${wallet.security.session-idle:PT15M}") Duration limit) {
        return new IdleLimit(limit);
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private AuthenticationEntryPoint problemDetailEntryPoint() {
        return (request, response, authException) -> writeProblem(
                request,
                response,
                HttpStatus.UNAUTHORIZED,
                "unauthorized",
                "Authentication is required to access this resource.",
                "UNAUTHORIZED");
    }

    private AccessDeniedHandler problemDetailAccessDeniedHandler() {
        return (request, response, accessDeniedException) -> writeProblem(
                request,
                response,
                HttpStatus.FORBIDDEN,
                "forbidden",
                "You do not have permission to access this resource.",
                "FORBIDDEN");
    }

    private void writeProblem(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String type,
            String detail,
            String code)
            throws IOException {
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        String requestIdField = requestId != null ? ",\"requestId\":\"" + escapeJson(requestId) + "\"" : "";
        String body = "{"
                + "\"type\":\"https://wallet.example.com/errors/" + type + "\","
                + "\"title\":\"" + status.getReasonPhrase() + "\","
                + "\"status\":" + status.value() + ","
                + "\"detail\":\"" + detail + "\","
                + "\"instance\":\"" + escapeJson(request.getRequestURI()) + "\","
                + "\"code\":\"" + code + "\""
                + requestIdField
                + TraceIdResponseFilter.problemField(response)
                + "}";
        response.getWriter().write(body);
    }

    private String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
