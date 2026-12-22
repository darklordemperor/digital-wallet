package com.example.notification.config;

import com.example.notification.adapter.in.security.AccessTokenFilter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.DispatcherType;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
public class SecurityConfig {

    private final ProblemWriter problemWriter;

    SecurityConfig(ProblemWriter problemWriter) {
        this.problemWriter = problemWriter;
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AccessTokenFilter accessTokenFilter,
            RateLimiter rateLimiter,
            RateLimitProperties limits,
            MeterRegistry meterRegistry)
            throws Exception {
        // No CSRF token: nothing here acts on a cookie, and a browser never sends a bearer token by itself.
        return http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, cause) -> problemWriter.write(
                                HttpStatus.UNAUTHORIZED,
                                "UNAUTHORIZED",
                                "Authentication is required to access this resource.",
                                request,
                                response))
                        .accessDeniedHandler((request, response, cause) -> problemWriter.write(
                                HttpStatus.FORBIDDEN,
                                "FORBIDDEN",
                                "You do not have permission to access this resource.",
                                request,
                                response)))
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
                .addFilterBefore(accessTokenFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(
                        new RateLimitFilter(rateLimiter, limits, meterRegistry, problemWriter), AccessTokenFilter.class)
                .build();
    }
}
