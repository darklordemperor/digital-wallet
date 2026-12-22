package com.example.wallet.config;

import com.example.wallet.shared.config.TraceContextCodec;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Adds {@code X-Trace-Id} to every response so a user report (or the error toast) leads straight to the trace.
 * Runs right after Spring's ServerHttpObservationFilter (HIGHEST_PRECEDENCE + 1), which opens the server span.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
public class TraceIdResponseFilter extends OncePerRequestFilter {

    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    static String problemField(HttpServletResponse response) {
        String traceId = response.getHeader(TRACE_ID_HEADER);
        return traceId != null && traceId.matches("[0-9a-f]{32}") ? ",\"traceId\":\"" + traceId + "\"" : "";
    }

    private final TraceContextCodec traceContextCodec;

    public TraceIdResponseFilter(TraceContextCodec traceContextCodec) {
        this.traceContextCodec = traceContextCodec;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String traceId = traceContextCodec.currentTraceId();
        if (traceId != null) {
            response.setHeader(TRACE_ID_HEADER, traceId);
        }
        chain.doFilter(request, response);
    }
}
