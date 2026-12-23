#!/bin/sh
set -eu

# Chuan hoa gia tri bat/tat OTel Java Agent (mac dinh: true)
ENABLE_RAW="$(printf '%s' "${ENABLE_OTEL_AGENT:-true}" | tr '[:upper:]' '[:lower:]')"
case "$ENABLE_RAW" in
    true|1|yes|on)
        AGENT_ENABLED="true"
        ;;
    *)
        AGENT_ENABLED="false"
        ;;
esac

# Kiem tra xem da cau hinh OTLP endpoint nao chua de tranh spam retry localhost:4318
HAS_OTLP_ENDPOINT="false"
if [ -n "${OTEL_EXPORTER_OTLP_ENDPOINT:-}" ] \
    || [ -n "${OTEL_EXPORTER_OTLP_LOGS_ENDPOINT:-}" ] \
    || [ -n "${OTEL_EXPORTER_OTLP_METRICS_ENDPOINT:-}" ] \
    || [ -n "${OTEL_EXPORTER_OTLP_TRACES_ENDPOINT:-}" ]; then
    HAS_OTLP_ENDPOINT="true"
fi

if [ "$AGENT_ENABLED" = "true" ] && [ "$HAS_OTLP_ENDPOINT" = "true" ]; then
    export OTEL_SERVICE_NAME="${OTEL_SERVICE_NAME:-tfx-backend}"
    export OTEL_EXPORTER_OTLP_PROTOCOL="${OTEL_EXPORTER_OTLP_PROTOCOL:-http/protobuf}"
    export OTEL_LOGS_EXPORTER="${OTEL_LOGS_EXPORTER:-otlp}"
    export OTEL_METRICS_EXPORTER="${OTEL_METRICS_EXPORTER:-otlp}"
    export OTEL_TRACES_EXPORTER="${OTEL_TRACES_EXPORTER:-otlp}"
    export OTEL_TRACES_SAMPLER="${OTEL_TRACES_SAMPLER:-parentbased_traceidratio}"
    export OTEL_TRACES_SAMPLER_ARG="${OTEL_TRACES_SAMPLER_ARG:-0.1}"
    export OTEL_METRIC_EXPORT_INTERVAL="${OTEL_METRIC_EXPORT_INTERVAL:-60000}"
    export OTEL_BSP_MAX_QUEUE_SIZE="${OTEL_BSP_MAX_QUEUE_SIZE:-512}"
    export OTEL_BLRP_MAX_QUEUE_SIZE="${OTEL_BLRP_MAX_QUEUE_SIZE:-512}"
    export OTEL_INSTRUMENTATION_JDBC_STATEMENT_SANITIZER_ENABLED="${OTEL_INSTRUMENTATION_JDBC_STATEMENT_SANITIZER_ENABLED:-true}"

    # Tran RAM co dinh cho goi Render Free 512MB khi bat OTel Java Agent
    # Tong tran quan ly: 192m heap + 160m metaspace + 48m codecache + 32m direct = 432m
    # Chua ~80m cho thread stacks, JVM native memory & Alpine musl/OS
    echo "INFO: Starting tfx-backend with OpenTelemetry Java Agent (service=${OTEL_SERVICE_NAME}, protocol=${OTEL_EXPORTER_OTLP_PROTOCOL}, logs=${OTEL_LOGS_EXPORTER}, metrics=${OTEL_METRICS_EXPORTER}, traces=${OTEL_TRACES_EXPORTER})" >&2
    exec java \
        -XX:+UseSerialGC \
        -Xms64m \
        -Xmx192m \
        -XX:MaxMetaspaceSize=160m \
        -XX:ReservedCodeCacheSize=48m \
        -XX:MaxDirectMemorySize=32m \
        -XX:+ExitOnOutOfMemoryError \
        -javaagent:/app/opentelemetry-javaagent.jar \
        -jar /app/app.jar "$@"
fi

if [ "$AGENT_ENABLED" = "true" ] && [ "$HAS_OTLP_ENDPOINT" = "false" ]; then
    echo "WARN: ENABLE_OTEL_AGENT=true nhung chua cau hinh OTEL_EXPORTER_OTLP_ENDPOINT -> tam bo qua -javaagent de tranh retry localhost:4318 va tiet kiem RAM." >&2
else
    echo "INFO: Starting tfx-backend with OpenTelemetry Java Agent disabled (ENABLE_OTEL_AGENT=${ENABLE_OTEL_AGENT:-})." >&2
fi

# Profile RAM goc khi tat OTel agent tren goi Free 512MB
exec java \
    -XX:+UseSerialGC \
    -Xms96m \
    -Xmx240m \
    -XX:MaxMetaspaceSize=110m \
    -XX:+ExitOnOutOfMemoryError \
    -jar /app/app.jar "$@"
