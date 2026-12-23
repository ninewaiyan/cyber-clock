#!/usr/bin/env bash
# Run the portable WAR on lightweight embedded Jetty (no application server install required).
# Usage: ./scripts/run-local.sh [--port 8080] [--host 127.0.0.1] [--context /cyberclock]
#                               [--war target/sample.war] [--build]
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

PORT="${PORT:-8080}"
HOST="${HOST:-127.0.0.1}"
CONTEXT=""
TARGET_WAR=""
FORCE_BUILD=false
JETTY_RUNNER_VERSION="${JETTY_RUNNER_VERSION:-11.0.26}"

while [[ $# -gt 0 ]]; do
    case "$1" in
        --port) PORT="${2:?--port needs a number}"; shift 2 ;;
        --host) HOST="${2:?--host needs an address}"; shift 2 ;;
        --context) CONTEXT="${2:?--context needs a path}"; shift 2 ;;
        --war) TARGET_WAR="${2:?--war needs a path}"; shift 2 ;;
        --build) FORCE_BUILD=true; shift ;;
        -h|--help)
            cat <<'USAGE'
Usage: ./scripts/run-local.sh [options]

  --port N        HTTP port (default 8080, or $PORT).
  --host ADDRESS  Bind address (default 127.0.0.1, or $HOST).
  --context PATH  Context path (default: derived from the WAR file name).
  --war FILE      WAR to run (default target/cyberclock.war; target/sample.war also works).
  --build         Rebuild the WARs with Maven before starting Jetty.

Portable local runner: downloads Jetty Runner 11 (Servlet 5.0, Jakarta EE 9)
once into .tools/ and runs the WAR exactly as a container would. No datasource,
JNDI, queue or other configuration is required. Press Ctrl+C to stop.
USAGE
            exit 0
            ;;
        *) die "Unknown argument: $1 (try --help)" ;;
    esac
done

require_cmd curl
resolve_java

if [[ -z "$TARGET_WAR" ]]; then
    TARGET_WAR="$WAR_PATH"
    if [[ "$FORCE_BUILD" == "true" || ! -f "$TARGET_WAR" ]]; then
        "$SCRIPT_DIR/build.sh"
    fi
elif [[ "$FORCE_BUILD" == "true" ]]; then
    "$SCRIPT_DIR/build.sh"
fi

[[ -f "$TARGET_WAR" ]] || die "WAR not found: $TARGET_WAR (run ./scripts/build.sh or omit --war)."
TARGET_WAR="$(cd "$(dirname "$TARGET_WAR")" && pwd)/$(basename "$TARGET_WAR")"
WAR_BASENAME="$(basename "$TARGET_WAR")"

if [[ -z "$CONTEXT" ]]; then
    if [[ "$WAR_BASENAME" == "ROOT.war" ]]; then
        CONTEXT="/"
    else
        CONTEXT="/${WAR_BASENAME%.war}"
    fi
fi
case "$CONTEXT" in
    /*) ;;
    *) CONTEXT="/$CONTEXT" ;;
esac
CONTEXT="${CONTEXT%/}"
[[ -z "$CONTEXT" ]] && CONTEXT="/"

JETTY_JAR="$REPO_ROOT/.tools/jetty-runner-${JETTY_RUNNER_VERSION}.jar"
if [[ ! -f "$JETTY_JAR" ]]; then
    mkdir -p "$REPO_ROOT/.tools"
    JETTY_URL="https://repo1.maven.org/maven2/org/eclipse/jetty/jetty-runner/${JETTY_RUNNER_VERSION}/jetty-runner-${JETTY_RUNNER_VERSION}.jar"
    log "Downloading lightweight Jetty Runner ${JETTY_RUNNER_VERSION} into .tools/ ..."
    if ! curl -fsSL --retry 2 --max-time 180 -o "$JETTY_JAR.tmp" "$JETTY_URL"; then
        rm -f "$JETTY_JAR.tmp"
        die "Could not download $JETTY_URL. Download it manually into .tools/ or deploy $TARGET_WAR to your application server."
    fi
    mv -f "$JETTY_JAR.tmp" "$JETTY_JAR"
    ok "Jetty Runner cached at $JETTY_JAR"
fi

BASE_LOCAL="http://${HOST}:${PORT}"
if [[ "$CONTEXT" == "/" ]]; then
    APP_LOCAL="${BASE_LOCAL}/"
else
    APP_LOCAL="${BASE_LOCAL}${CONTEXT}/"
fi

section "CyberClock local runner (embedded Jetty ${JETTY_RUNNER_VERSION})"
printf '  WAR      %s\n' "$TARGET_WAR"
printf '  UI       %s\n' "$APP_LOCAL"
printf '  Health   %sapi/health\n' "$APP_LOCAL"
printf '  Info     %sapi/info\n' "$APP_LOCAL"
printf '  Zones    %sapi/zones\n' "$APP_LOCAL"
printf '  %sPress Ctrl+C to stop, or run ./scripts/stop.sh --local from another terminal.%s\n\n' "$C_DIM" "$C_RESET"

mkdir -p "$RUN_DIR"
printf '%s\n' "$$" > "$RUN_DIR/jetty-local.pid"
exec "$JAVA_HOME/bin/java" -jar "$JETTY_JAR" --host "$HOST" --port "$PORT" --path "$CONTEXT" "$TARGET_WAR"
