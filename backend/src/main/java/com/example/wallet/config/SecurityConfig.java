package com.example.wallet.config;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.slf4j.MDC;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableConfigurationProperties({JwtProperties.class, RateLimitProperties.class})
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            Environment environment,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            TokenBucketRateLimiter rateLimiter,
            RateLimitProperties rateLimitProperties)
            throws Exception {
        boolean isDevProfile = Arrays.asList(environment.getActiveProfiles()).contains("dev");

        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(problemDetailEntryPoint()))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers("/api/v1/auth/**", "/actuator/health", "/actuator/info")
                            .permitAll();
                    if (isDevProfile) {
                        auth.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
                                .permitAll();
                    }
                    auth.anyRequest().authenticated();
                })
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                // After JWT parsing so per-user budgets can use the authenticated principal.
                .addFilterAfter(new RateLimitFilter(rateLimiter, rateLimitProperties), JwtAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private AuthenticationEntryPoint problemDetailEntryPoint() {
        return (request, response, authException) -> {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
            String requestIdField = requestId != null ? ",\"requestId\":\"" + escapeJson(requestId) + "\"" : "";
            String body = "{"
                    + "\"type\":\"https://wallet.example.com/errors/unauthorized\","
                    + "\"title\":\"Unauthorized\","
                    + "\"status\":401,"
                    + "\"detail\":\"Authentication is required to access this resource.\","
                    + "\"instance\":\"" + escapeJson(request.getRequestURI()) + "\","
                    + "\"code\":\"UNAUTHORIZED\""
                    + requestIdField
                    + "}";
            response.getWriter().write(body);
        };
    }

    private String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
