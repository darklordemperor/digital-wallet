package com.example.notification.config;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
public class SecurityConfig {

    private final ProblemWriter problemWriter;

    SecurityConfig(ProblemWriter problemWriter) {
        this.problemWriter = problemWriter;
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http, RateLimiter rateLimiter, RateLimitProperties limits, MeterRegistry meterRegistry)
            throws Exception {
        // No CSRF token: nothing here acts on a cookie, and a browser never sends a bearer token by itself.
        return http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(this::rejectToken)
                        .accessDeniedHandler((request, response, cause) -> problemWriter.write(
                                HttpStatus.FORBIDDEN,
                                "FORBIDDEN",
                                "You do not have permission to access this resource.",
                                request,
                                response)))
                .oauth2ResourceServer(tokens -> tokens.jwt(
                                jwt -> jwt.jwtAuthenticationConverter(AccessTokens::authenticate))
                        .authenticationEntryPoint(this::rejectToken)
                        .withObjectPostProcessor(new ObjectPostProcessor<BearerTokenAuthenticationFilter>() {
                            @Override
                            public <T extends BearerTokenAuthenticationFilter> T postProcess(T filter) {
                                filter.setAuthenticationFailureHandler(SecurityConfig.this::rejectToken);
                                return filter;
                            }
                        }))
                .authorizeHttpRequests(auth -> auth
                        // The end of an event stream; the request that opened it was already checked.
                        .dispatcherTypeMatchers(DispatcherType.ASYNC)
                        .permitAll()
                        // The API description exists only where springdoc is on (tests).
                        .requestMatchers(
                                "/actuator/health", "/actuator/health/**", "/actuator/prometheus", "/v3/api-docs/**")
                        .permitAll()
                        // Admins have no inbox: they only monitor.
                        .anyRequest()
                        .hasRole("USER"))
                .addFilterAfter(
                        new RateLimitFilter(rateLimiter, limits, meterRegistry, problemWriter),
                        BearerTokenAuthenticationFilter.class)
                .build();
    }

    private void rejectToken(HttpServletRequest request, HttpServletResponse response, AuthenticationException cause)
            throws IOException {
        if (cause instanceof AuthenticationServiceException) {
            // Not the token's fault: this instance started while the wallet is down and has no key yet.
            response.setHeader(HttpHeaders.RETRY_AFTER, "5");
            problemWriter.write(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "SERVICE_UNAVAILABLE",
                    "Access tokens cannot be checked right now. Try again shortly.",
                    request,
                    response);
            return;
        }
        problemWriter.write(
                HttpStatus.UNAUTHORIZED,
                "UNAUTHORIZED",
                "Authentication is required to access this resource.",
                request,
                response);
    }
}
