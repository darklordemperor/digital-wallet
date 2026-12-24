# Docker multi-stage builds

**English** · [ภาษาไทย](../../th/concepts/docker-images.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Docker and runtime operations

## Why does the running wallet need neither a Java compiler nor Node.js?

The Dockerfiles separate assembling the application from serving it. A build stage resolves packages and compiles code. A later stage copies only the pieces needed to run the service. This also keeps downloaded build tools out of the application’s runtime environment.

```mermaid
flowchart TD
    N0["Java source and Maven"] --> N1["JDK build"] --> N2["Extract Spring layers"] --> N3["JRE image"]
    N4["Angular source and npm"] --> N5["Node build"] --> N6["Static files"] --> N7["nginx image"]
```

## How the wallet implements it

[Dockerfile · L4–16](../../../backend/Dockerfile#L4-L16)

```dockerfile
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Resolve dependencies first so code changes reuse the cached layer.
COPY .mvn .mvn
COPY mvnw pom.xml ./
# Guard against CRLF line endings from a Windows checkout.
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src src
COPY config config
RUN ./mvnw -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/wallet-0.0.1-SNAPSHOT.jar extract --layers --launcher --destination target/extracted
```

The backend copies the wrapper and POM before source files so Docker can reuse dependency layers when only Java code changes. It also normalizes Windows line endings. Packaging here skips tests, which [backend CI](../../../.github/workflows/backend-ci.yml#L35-L43) runs separately.

[Dockerfile · L4–22](../../../frontend/Dockerfile#L4-L22)

```dockerfile
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund --ignore-scripts
COPY . .
RUN npm run build

# ---- Runtime stage: static files + reverse proxy to the backend ----
FROM nginx:1.29-alpine
# Pick up Alpine security fixes released after the base image was built (Trivy gate in verify-all -Security).
RUN apk upgrade --no-cache
COPY nginx.conf /etc/nginx/conf.d/default.conf
# On its own, because infra/k8s replaces it.
COPY nginx-upstreams.conf /etc/nginx/conf.d/upstreams.conf
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html
# Run without root: nginx only needs to write its cache and pid file, and listens above port 1024.
RUN touch /run/nginx.pid && chown -R nginx:nginx /var/cache/nginx /run/nginx.pid
USER nginx
EXPOSE 8080
```

The frontend compiles Angular with Node and copies the browser output into nginx. The final process runs as the nginx user on port 8080. A change in Angular source needs a new build to reach these static files.

## What to check

Compare [the Java runtime layers](../../../backend/Dockerfile#L18-L36) with the frontend copy step. A successful image build verifies packaging. Health checks and browser tests provide separate evidence that the image starts and serves useful responses.

---

Previous · [Database timeouts and retryable failures](database-timeouts.md) · Next · [Compose profiles and overlays](compose-profiles.md)
