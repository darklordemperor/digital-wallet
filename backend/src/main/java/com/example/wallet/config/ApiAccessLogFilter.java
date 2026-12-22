package com.example.wallet.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Log inside the HTTP observation scope without recording URLs, headers or payloads. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 3)
public class ApiAccessLogFilter extends OncePerRequestFilter {
    private static final Logger LOG = LoggerFactory.getLogger(ApiAccessLogFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        chain.doFilter(request, response);
        if (request.getRequestURI().startsWith("/api/") && !request.isAsyncStarted()) {
            LOG.info("API {} returned {}", request.getMethod(), response.getStatus());
        }
    }
}
