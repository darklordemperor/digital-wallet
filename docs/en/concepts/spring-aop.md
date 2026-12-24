# Aspect-oriented programming with Spring AOP

**English** · [ภาษาไทย](../../th/concepts/spring-aop.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Method calls and transactions

## How does the wallet time a transfer even when it fails?

An aspect groups behavior shared across operations. Here an annotation selects the calls to measure. Spring wraps the managed service in a proxy that runs the timing code around a matching method call.

```mermaid
flowchart TD
    N0["Annotated call"] --> N1["Start timer"] --> N2["Proceed with operation"]
    N2 --> N3["Return value"] --> N4["Record success"]
    N2 --> N5["Exception"] --> N6["Record error"] --> N7["Rethrow to caller"]
```

## How the wallet implements it

[ExecutionTimingAspect.java · L40–49](../../../backend/src/main/java/com/example/wallet/shared/config/ExecutionTimingAspect.java#L40-L49)

```java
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
```

The pointcut matches methods carrying the tracking annotation and binds it to track. Calling proceed hands control to the rest of the invocation. If it throws, the advice labels the outcome as an error and preserves the exception.

[ExecutionTimingAspect.java · L50–60](../../../backend/src/main/java/com/example/wallet/shared/config/ExecutionTimingAspect.java#L50-L60)

```java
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
```

The finally block records elapsed time in a Micrometer timer tagged by operation and outcome. [Advice ordering](../../../backend/src/main/java/com/example/wallet/shared/config/ExecutionTimingAspect.java#L20-L28) places the timer around transaction completion. A commit failure can therefore appear as an error even after the method body returned.

## What to check

Read the [insufficient balance assertion](../../../backend/src/test/java/com/example/wallet/ExecutionTimingIntegrationTest.java#L65-L74). The transfer exception reaches the caller and the error count increases once. Compare [self-invocation](spring-proxies.md) to understand the sample count.

---

Previous · [Controller advice and exception handling](exception-handling.md) · Next · [Spring proxies and self-invocation](spring-proxies.md)
