#!/bin/sh
set -eu

# Nap rieng cac bien OpenTelemetry tu Render Secret File (mac dinh: /etc/secrets/render-OTEL.env)
# Chi chap nhan ENABLE_OTEL_AGENT va OTEL_* de dam bao cac bien ung dung (TFX_*, SERVER_PORT...)
# van doc tu bien moi truong thong thuong tren Render. Parse an toan (khong dung `source`/`.`).
OTEL_ENV_FILE="${OTEL_ENV_FILE:-/etc/secrets/render-OTEL.env}"

load_otel_env_file() {
    env_file="$1"
    if [ -z "$env_file" ] || [ ! -e "$env_file" ]; then
        return 0
    fi
    if [ ! -f "$env_file" ]; then
        echo "WARN: ${env_file} khong phai regular file -> bo qua." >&2
        return 0
    fi
    if [ ! -r "$env_file" ]; then
        echo "WARN: Khong doc duoc secret file ${env_file} (kiem tra quyen doc cho appuser) -> dung bien moi truong hien co." >&2
        return 0
    fi

    cr="$(printf '\r')"
    loaded_count=0
    ignored_count=0

    while IFS= read -r line || [ -n "$line" ]; do
        # Loai bo CR (CRLF tu Windows) va khoang trang dau/cuoi dong
        line="${line%"$cr"}"
        line="${line#"${line%%[![:space:]]*}"}"
        line="${line%"${line##*[![:space:]]}"}"

        case "$line" in
            ""|\#*)
                continue
                ;;
            "export "*)
                line="${line#export }"
                line="${line#"${line%%[![:space:]]*}"}"
                ;;
        esac

        case "$line" in
            *=*)
                ;;
            *)
                ignored_count=$((ignored_count + 1))
                echo "WARN: Bo qua dong khong hop le trong ${env_file} (thieu dau '=')." >&2
                continue
                ;;
        esac

        key="${line%%=*}"
        val="${line#*=}"
        key="${key%"${key##*[![:space:]]}"}"

        case "$val" in
            \"*\")
                val="${val#\"}"
                val="${val%\"}"
                ;;
            \'*\')
                val="${val#\'}"
                val="${val%\'}"
                ;;
        esac

        case "$key" in
            ENABLE_OTEL_AGENT)
                ;;
            OTEL_*)
                case "$key" in
                    *[!A-Za-z0-9_]*)
                        ignored_count=$((ignored_count + 1))
                        echo "WARN: Bo qua key khong hop le trong ${env_file}." >&2
                        continue
                        ;;
                esac
                ;;
            *)
                ignored_count=$((ignored_count + 1))
                echo "WARN: Bo qua bien khong thuoc OTel (${key}) trong ${env_file}." >&2
                continue
                ;;
        esac

        export "${key}=${val}"
        loaded_count=$((loaded_count + 1))
    done < "$env_file"

    echo "INFO: Loaded ${loaded_count} OTel env var(s) from ${env_file} (ignored=${ignored_count})." >&2
}

load_otel_env_file "$OTEL_ENV_FILE"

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
