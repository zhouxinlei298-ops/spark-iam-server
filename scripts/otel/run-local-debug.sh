#!/usr/bin/env bash

set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
JAR_PATH="${OTEL_LOCAL_JAR:-$ROOT_DIR/authorization-server/target/spark-iam-server.jar}"
AGENT_JAR="${OTEL_AGENT_JAR:-$ROOT_DIR/../../materials/otel/javaagent/opentelemetry-javaagent-2.34.0.jar}"
SPRING_PROFILE="${SPRING_PROFILE:-local}"
SERVICE_NAME="${OTEL_SERVICE_NAME:-spark-iam-server-local}"
RESOURCE_ATTRIBUTES="${OTEL_RESOURCE_ATTRIBUTES:-deployment.environment=local}"

if [[ ! -f "$AGENT_JAR" ]]; then
  echo "OTel Agent does not exist: $AGENT_JAR" >&2
  echo "Expected workspace material: materials/otel/javaagent/opentelemetry-javaagent-2.34.0.jar" >&2
  exit 2
fi

if [[ "$SPRING_PROFILE" == "local" && -z "${APOLLO_SECURITY_KEY_DIR:-}" ]]; then
  echo "APOLLO_SECURITY_KEY_DIR is required for local profile; use \$PWD/security from the repository root" >&2
  exit 2
fi

if [[ ! -f "$JAR_PATH" ]]; then
  echo "Executable JAR does not exist: $JAR_PATH" >&2
  echo "Build it first with: mvn -pl authorization-server -am clean package -DskipTests" >&2
  exit 2
fi

if [[ ! -d "$HOME/logs/nacos" ]]; then
  echo "Nacos client log directory is missing. Create it before startup:" >&2
  echo "  mkdir -p \"\$HOME/logs/nacos\"" >&2
  exit 2
fi

LOG_PATTERN='%d{yyyy-MM-dd HH:mm:ss.SSS} [trace_id:%X{trace_id:-}, tenantId:%X{tenantId:-N/A}] %5p ${PID:- } [%-40.40logger{15}] : %m%n${LOG_EXCEPTION_CONVERSION_WORD:-%wEx}'

export OTEL_SERVICE_NAME="$SERVICE_NAME"
export OTEL_RESOURCE_ATTRIBUTES="$RESOURCE_ATTRIBUTES"

export JAVA_TOOL_OPTIONS="-javaagent:${AGENT_JAR} -Dotel.traces.exporter=none -Dotel.metrics.exporter=none -Dotel.logs.exporter=none -Dotel.propagators=tracecontext,baggage -Dotel.instrumentation.logback-mdc.enabled=true -Dotel.instrumentation.logback-appender.enabled=false -Dlogging.console-pattern=\"${LOG_PATTERN}\" -Dlogging.file-pattern=\"${LOG_PATTERN}\""

echo "Starting spark-iam-server with OTel Agent none mode"
echo "  agent:  $AGENT_JAR"
echo "  jar:    $JAR_PATH"
echo "  profile: $SPRING_PROFILE"

cd "$ROOT_DIR"
exec java -jar "$JAR_PATH" --spring.profiles.active="$SPRING_PROFILE"
