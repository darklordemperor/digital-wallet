package com.example.wallet.shared.config;

import com.example.wallet.shared.application.observability.TrackExecutionTime;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.concurrent.TimeUnit;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Around advice for {@link TrackExecutionTime}: one monotonic-clock measurement per proxied call, the
 * original return value or exception passed through unchanged, and only operation / outcome / duration
 * recorded (never arguments: they hold amounts, emails, OTPs and tokens).
 *
 * <p>Ordering: the transaction interceptor runs at {@code Ordered.LOWEST_PRECEDENCE}; this aspect has a
 * higher precedence, so it wraps the transaction and the measured time INCLUDES the commit. A failure at
 * commit time is therefore counted as {@code outcome=error}.
 */
@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 100)
public class ExecutionTimingAspect {

    static final String METRIC = "wallet.usecase.duration";
    private static final Logger log = LoggerFactory.getLogger(ExecutionTimingAspect.class);
    private static final long SLOW_THRESHOLD_MS = 1_000;

    private final MeterRegistry registry;

    public ExecutionTimingAspect(MeterRegistry registry) {
        this.registry = registry;
    }

    @Around("@annotation(track)")
    public Object time(ProceedingJoinPoint joinPoint, TrackExecutionTime track) throws Throwable {
        long start = System.nanoTime();
        String outcome = "success";
        try {
            return joinPoint.proceed();
        } catch (Throwable ex) {
            outcome = "error";
            throw ex;
        } finally {
            long elapsed = System.nanoTime() - start;
            Timer.builder(METRIC)
                    .description("Duration of use-case entry points (includes the transaction commit)")
                    .tag("operation", track.value())
                    .tag("outcome", outcome)
                    .register(registry)
                    .record(elapsed, TimeUnit.NANOSECONDS);
            long millis = TimeUnit.NANOSECONDS.toMillis(elapsed);
            if (millis >= SLOW_THRESHOLD_MS) {
                log.warn("Slow use case {} took {} ms ({})", track.value(), millis, outcome);
            }
        }
    }
}
