# syntax=docker/dockerfile:1

# Stage 1: build the jar (Maven downloads Node via frontend-maven-plugin)
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY backend/mvnw backend/pom.xml backend/lombok.config backend/
COPY backend/.mvn backend/.mvn
COPY backend/src backend/src
COPY frontend frontend
RUN --mount=type=cache,target=/root/.m2 \
    --mount=type=cache,target=/workspace/frontend/node_modules \
    ./backend/mvnw -f backend -B package -DskipTests

# Stage 2: run on a slim JRE
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S tsumiki && adduser -S tsumiki -G tsumiki
USER tsumiki
WORKDIR /app
COPY --from=build /workspace/backend/target/tsumiki-*.jar app.jar
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -qO /dev/null http://localhost:8080/actuator/health || exit 1
# exec form: the JVM is PID 1 and receives SIGTERM for the graceful shutdown
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
