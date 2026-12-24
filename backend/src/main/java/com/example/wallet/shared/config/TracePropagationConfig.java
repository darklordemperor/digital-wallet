package com.example.wallet.shared.config;

import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.propagation.TextMapPropagator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Follows the trace in the {@code traceparent} header of requests and Kafka records. Spring Boot does so only while
 * spans are exported. Without this, each application would log its own trace id for the same request unless Jaeger
 * is on.
 */
@Configuration
public class TracePropagationConfig {

    @Bean
    TextMapPropagator traceContextPropagator() {
        return W3CTraceContextPropagator.getInstance();
    }
}
