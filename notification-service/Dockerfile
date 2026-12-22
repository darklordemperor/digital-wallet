# syntax=docker/dockerfile:1

# ---- Build stage ----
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
    && java -Djarmode=tools -jar target/notification-0.0.1-SNAPSHOT.jar extract --layers --launcher --destination target/extracted

# ---- Runtime stage ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
# Pick up Alpine security fixes released after the base image was built (Trivy gate in verify-all -Security).
RUN apk upgrade --no-cache
RUN addgroup -S wallet && adduser -S wallet -G wallet

# Layered copy: dependencies change rarely, application classes often.
COPY --from=build /workspace/target/extracted/dependencies/ ./
COPY --from=build /workspace/target/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/target/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/target/extracted/application/ ./

USER wallet
EXPOSE 8090
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
HEALTHCHECK --interval=10s --timeout=5s --start-period=40s --retries=6 \
    CMD wget -qO- http://localhost:8090/actuator/health/readiness | grep -q '"status":"UP"' || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
