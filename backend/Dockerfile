# Stage 1: Build JAR bằng Maven (Java 17 / Spring Boot 3.4.5)
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    mvn dependency:go-offline -B

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn package -Dmaven.test.skip=true -B \
    && rm -f target/*.jar.original

# Stage 2: Runtime gọn nhẹ cho Render Free 512MB
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

COPY --chown=appuser:appgroup --from=build /app/target/*.jar app.jar

USER appuser
EXPOSE 8080

# Heap 220m + Metaspace 110m + CodeCache 48m = 378m; có thể override nóng qua Env Var trên Render
ENV JAVA_TOOL_OPTIONS="-XX:+UseSerialGC -Xms96m -Xmx220m -XX:MaxMetaspaceSize=110m -XX:ReservedCodeCacheSize=48m -Xss512k -XX:+ExitOnOutOfMemoryError -Duser.timezone=UTC"

ENTRYPOINT ["java", "-jar", "app.jar"]