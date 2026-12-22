package com.example.wallet.shared.application.observability;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a use-case entry point whose duration and outcome are recorded as the {@code wallet.usecase.duration}
 * timer. A plain annotation: the application layer only declares intent, the aspect that measures lives in
 * the config layer (ExecutionTimingAspect), so this package does not depend on AOP or Micrometer.
 *
 * <p>Measured only when called through the Spring proxy: a call from another method of the same class
 * (self-invocation) is not intercepted, which is also why overloads delegating to each other are counted once.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface TrackExecutionTime {

    /** Low-cardinality operation name used as the metric tag, e.g. {@code transfer}. */
    String value();
}
