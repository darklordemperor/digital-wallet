package com.example.notification.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/** Errors in the same form as the wallet's, so the frontend handles both the same way. */
final class Problems {

    private Problems() {}

    static ProblemDetail of(
            HttpStatus status, String code, String detail, HttpServletRequest request, HttpServletResponse response) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("https://wallet.example.com/errors/"
                + code.toLowerCase(java.util.Locale.ROOT).replace('_', '-')));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("code", code);
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        if (requestId != null) {
            problem.setProperty("requestId", requestId);
        }
        String traceId = response.getHeader(TraceIdResponseFilter.TRACE_ID_HEADER);
        if (traceId != null) {
            problem.setProperty("traceId", traceId);
        }
        return problem;
    }
}
