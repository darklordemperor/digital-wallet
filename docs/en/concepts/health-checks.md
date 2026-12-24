# Startup, readiness and liveness

**English** · [ภาษาไทย](../../th/concepts/health-checks.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Docker and runtime operations

## Why can a running application still be unready?

A Java process may be alive while PostgreSQL is unavailable. Liveness describes the running application. Readiness describes whether it can take traffic. Compose also applies startup dependencies before it launches some services.

```mermaid
flowchart TD
    N0["Process running"] --> N1["Liveness probe"]
    N0 --> N2["Readiness state"] --> N3["Readiness probe"]
    N4["Database health"] --> N3 --> N5["Docker health status"]
```

## How the wallet implements it

[application.yml · L103–117](../../../backend/src/main/resources/application.yml#L103-L117)

```yaml
show-details: never
# Kubernetes-style probes. Orchestration (Docker HEALTHCHECK) uses readiness, which deliberately leaves
# Redis out: rate limiting fails open / degrades without it, so a Redis outage must not take the API down.
# /actuator/health (all indicators) and the "dependencies" group still show Redis for operators.
probes:
  enabled: true
# "redis" only exists with REDIS_HEALTH_ENABLED=true (RATE_LIMIT_STORE=redis); without it the group is just db.
validate-group-membership: false
group:
  liveness:
    include: livenessState
  readiness:
    include: readinessState,db
  dependencies:
    include: db,redis
```

The backend groups readiness state and database health together. Redis can degrade to a local limiter and is excluded from readiness. The broader dependency health group helps operators see the difference.

[Dockerfile · L31–36](../../../backend/Dockerfile#L31-L36)

```dockerfile
USER wallet
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
HEALTHCHECK --interval=10s --timeout=5s --start-period=40s --retries=6 \
    CMD wget -qO- http://localhost:8080/actuator/health/readiness | grep -q '"status":"UP"' || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

Docker checks the readiness endpoint and looks for an UP status. It has a startup allowance and retry settings. This health check reports state. It does not implement a full restart or request-routing policy.

## What to check

Compare [the initial Compose dependencies](../../../docker-compose.yml#L123-L129) with the running health groups. Redis must become healthy for initial Compose startup even though a later Redis outage need not make the backend unready.

---

Previous · [Docker volumes and database isolation](docker-volumes.md) · Next · [Rolling updates and graceful shutdown](rolling-updates.md)
