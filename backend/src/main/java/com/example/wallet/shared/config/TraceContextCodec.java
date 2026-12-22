package com.example.wallet.shared.config;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Carries a W3C trace context ({@code traceparent}) across the transactional outbox: {@link #currentTraceParent()}
 * is stored with the row, and {@link #runInChildSpan} continues that trace when the poller publishes it later.
 * Everything is a no-op when tracing is disabled (no tracer bean, or no current span).
 */
@Component
public class TraceContextCodec {

    public static final String TRACEPARENT = "traceparent";
    private static final Pattern W3C = Pattern.compile("^00-([0-9a-f]{32})-([0-9a-f]{16})-([0-9a-f]{2})$");

    private final ObjectProvider<Tracer> tracer;

    public TraceContextCodec(ObjectProvider<Tracer> tracer) {
        this.tracer = tracer;
    }

    /** {@code traceparent} of the current span, or {@code null}. */
    public String currentTraceParent() {
        TraceContext context = currentContext();
        return context == null ? null : format(context);
    }

    /** Current trace id (32 hex chars), or {@code null}. */
    public String currentTraceId() {
        TraceContext context = currentContext();
        return context == null ? null : context.traceId();
    }

    /**
     * Runs {@code body} inside a PRODUCER span whose parent is {@code traceParent} (plain call when tracing is
     * off or the value is missing/invalid), and hands that span's {@code traceparent} to {@code headerSink} first.
     */
    public <T> T runInChildSpan(
            String traceParent, String spanName, BiConsumer<String, String> headerSink, Work<T> body) throws Exception {
        Tracer current = tracer.getIfAvailable();
        Matcher parsed = traceParent == null ? null : W3C.matcher(traceParent);
        if (current == null || parsed == null || !parsed.matches()) {
            return body.run();
        }
        TraceContext parent = current.traceContextBuilder()
                .traceId(parsed.group(1))
                .spanId(parsed.group(2))
                .sampled("01".equals(parsed.group(3)))
                .build();
        Span span = current.spanBuilder()
                .setParent(parent)
                .name(spanName)
                .kind(Span.Kind.PRODUCER)
                .start();
        try (Tracer.SpanInScope ignored = current.withSpan(span)) {
            headerSink.accept(TRACEPARENT, format(span.context()));
            return body.run();
        } catch (Exception ex) {
            span.error(ex);
            throw ex;
        } finally {
            span.end();
        }
    }

    private TraceContext currentContext() {
        Tracer current = tracer.getIfAvailable();
        if (current == null || current.currentTraceContext() == null) {
            return null;
        }
        TraceContext context = current.currentTraceContext().context();
        if (context == null || context.traceId() == null || context.traceId().isBlank()) {
            return null;
        }
        return context;
    }

    private static String format(TraceContext context) {
        return "00-" + context.traceId() + "-" + context.spanId() + "-"
                + (Boolean.TRUE.equals(context.sampled()) ? "01" : "00");
    }

    @FunctionalInterface
    public interface Work<T> {
        T run() throws Exception;
    }
}
