# Structured logging with ECS

**English** · [ภาษาไทย](../../th/concepts/structured-logging.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Logs and correlation

## How can a support engineer search logs without reading every line?

Structured logs represent an event as named fields. The wallet writes JSON to the console using Elastic Common Schema, or ECS. A collector can read the severity independently of the wording of the message.

```mermaid
flowchart TD
    N0["API filter"] --> N1["Log event"] --> N2["ECS JSON on console"] --> N3["Alloy extracts level"] --> N4["Loki stream"]
```

## How the wallet implements it

[application.yml · L56–62](../../../backend/src/main/resources/application.yml#L56-L62)

```yaml
logging:
  structured:
    format:
      console: ecs
  level:
    root: INFO
    com.example.wallet: INFO
```

The backend selects ECS and enables INFO-level logging. The [notification service](../../../notification-service/src/main/resources/application.yml#L55-L60) uses the same console format. That gives the collector a common field layout across the two Java applications.

[ApiAccessLogFilter.java · L21–28](../../../backend/src/main/java/com/example/wallet/config/ApiAccessLogFilter.java#L21-L28)

```java
@Override
protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
    chain.doFilter(request, response);
    if (request.getRequestURI().startsWith("/api/") && !request.isAsyncStarted()) {
        LOG.info("API {} returned {}", request.getMethod(), response.getStatus());
    }
}
```

After the chain returns, the filter records the HTTP method and status for API requests that have no async work in progress. The message omits the URL, body and credentials. An exception escaping the chain can skip this line, so it is an incomplete count of requests.

## What to check

Read [the Alloy JSON stage](../../../infra/alloy/config.alloy#L29-L39) and look for `log.level`. Compare a normal API response with an open [event stream](sse.md). The stream can remain asynchronous after the filter returns.

---

Previous · [HTTP histograms and p95 latency](http-histograms.md) · Next · [LogQL and label selection](logql.md)
