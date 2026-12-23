# Stage 1: Build JAR bằng Maven & tải OpenTelemetry Java Agent (ghim phiên bản + SHA-256)
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

ARG OTEL_AGENT_VERSION=2.34.0
ARG OTEL_AGENT_SHA256=da44154cea128257779c8a782b9651fd7c0c6aa177cd3810f9a867ac8509555d
RUN curl -fsSL -o /tmp/opentelemetry-javaagent.jar \
      "https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/download/v${OTEL_AGENT_VERSION}/opentelemetry-javaagent.jar" \
    && echo "${OTEL_AGENT_SHA256}  /tmp/opentelemetry-javaagent.jar" | sha256sum -c -

COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    mvn dependency:go-offline -B

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn package -Dmaven.test.skip=true -B \
    && rm -f target/*.jar.original

# Stage 2: Chạy ứng dụng với JRE gọn nhẹ & giới hạn RAM cho gói Free 512MB
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup \
    && mkdir -p /app/logs && chown -R appuser:appgroup /app

COPY --chown=appuser:appgroup --from=build /app/target/*.jar app.jar
COPY --chown=appuser:appgroup --from=build /tmp/opentelemetry-javaagent.jar opentelemetry-javaagent.jar
COPY --chown=appuser:appgroup entrypoint.sh entrypoint.sh
RUN sed -i 's/\r$//' /app/entrypoint.sh \
    && chown appuser:appgroup /app/entrypoint.sh \
    && chmod 755 /app/entrypoint.sh

# Mặc định bật OTel Java Agent; entrypoint.sh đọc biến OTel từ Render Secret File
# (/etc/secrets/render-OTEL.env nếu tồn tại) và tự bỏ -javaagent khi ENABLE_OTEL_AGENT=false
# hoặc khi chưa cấu hình OTEL_EXPORTER_OTLP_ENDPOINT (tránh spam retry localhost:4318).
# Các biến môi trường của ứng dụng (TFX_*, SERVER_PORT...) vẫn đọc từ env vars trên Render.
ENV ENABLE_OTEL_AGENT=true
ENV OTEL_ENV_FILE=/etc/secrets/render-OTEL.env

USER appuser
EXPOSE 8080

ENTRYPOINT ["/app/entrypoint.sh"]