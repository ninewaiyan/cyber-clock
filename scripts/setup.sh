#!/usr/bin/env bash
# One-command setup: build, start JBoss EAP if needed, deploy and verify CyberClock.
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

SKIP_BUILD=false
NO_START=false
while [[ $# -gt 0 ]]; do
    case "$1" in
        --skip-build) SKIP_BUILD=true; shift ;;
        --no-start) NO_START=true; shift ;;
        -h|--help)
            cat <<'USAGE'
Usage: ./scripts/setup.sh [--skip-build] [--no-start]

  --skip-build   Use the existing target/cyberclock.war.
  --no-start     Never start JBoss EAP; fail if it is not already listening.

Environment overrides:
  JAVA_HOME, MVN, JBOSS_HOME, JBOSS_HOST (127.0.0.1), JBOSS_HTTP_PORT (8080),
  JBOSS_BIND (127.0.0.1), WAR_NAME (cyberclock.war), JBOSS_START_TIMEOUT (120),
  DEPLOY_TIMEOUT (90).
USAGE
            exit 0
            ;;
        *) die "Unknown argument: $1 (try --help)" ;;
    esac
done

require_cmd curl stat awk
resolve_java
resolve_maven
resolve_jboss

section "1/4 Build"
if [[ "$SKIP_BUILD" == "true" ]]; then
    FORCE_BUILD=false
else
    FORCE_BUILD=true
fi

# Build first so a broken build never leaves a newly started server behind.
if [[ "$FORCE_BUILD" == "true" ]]; then
    "$SCRIPT_DIR/build.sh"
else
    [[ -f "$WAR_PATH" ]] || die "--skip-build was requested but $WAR_PATH does not exist."
    ok "Using existing $WAR_PATH"
fi

section "2/4 JBoss EAP"
SERVER_WAS_RUNNING=false
if [[ "$(http_status "$BASE_URL/")" != "000" ]]; then
    SERVER_WAS_RUNNING=true
    ok "JBoss EAP already responding at $BASE_URL"
else
    if [[ "$NO_START" == "true" ]]; then
        die "JBoss EAP is not responding at $BASE_URL and --no-start was given."
    fi
    mkdir -p "$RUN_DIR"
    JBOSS_LOG="$RUN_DIR/jboss-standalone.log"
    JBOSS_PID_FILE="$RUN_DIR/jboss-standalone.pid"
    log "Starting JBoss EAP: $JBOSS_HOME/bin/standalone.sh -b $JBOSS_BIND"
    (
        cd "$JBOSS_HOME"
        nohup env JAVA_HOME="$JAVA_HOME" "$JBOSS_HOME/bin/standalone.sh" -b "$JBOSS_BIND" \
            >"$JBOSS_LOG" 2>&1 </dev/null &
        echo $! >"$JBOSS_PID_FILE"
    )
    START_WAIT=0
    SERVER_UP=false
    while (( START_WAIT < JBOSS_START_TIMEOUT )); do
        if [[ "$(http_status "$BASE_URL/" 2)" != "000" ]]; then
            SERVER_UP=true
            break
        fi
        if [[ -f "$JBOSS_PID_FILE" ]] && ! kill -0 "$(cat "$JBOSS_PID_FILE")" 2>/dev/null; then
            err "JBoss EAP process exited during startup. Last log lines ($JBOSS_LOG):"
            tail -30 "$JBOSS_LOG" >&2 || true
            exit 1
        fi
        sleep 1
        START_WAIT=$((START_WAIT + 1))
    done
    if [[ "$SERVER_UP" != "true" ]]; then
        err "JBoss EAP did not respond at $BASE_URL within ${JBOSS_START_TIMEOUT}s. Last log lines ($JBOSS_LOG):"
        tail -30 "$JBOSS_LOG" >&2 || true
        exit 1
    fi
    # Record the Java child so `stop.sh` and the README stop command terminate
    # the application server itself rather than only the launcher shell.
    SHELL_PID="$(cat "$JBOSS_PID_FILE")"
    JAVA_PID="$(ps -o pid=,comm= --ppid "$SHELL_PID" 2>/dev/null | awk '$2 == "java" {print $1; exit}')"
    if [[ -n "$JAVA_PID" ]]; then
        printf '%s\n' "$JAVA_PID" >"$JBOSS_PID_FILE"
    fi
    ok "JBoss EAP is listening on $BASE_URL (log: $JBOSS_LOG)"
fi

section "3/4 Deploy"
"$SCRIPT_DIR/deploy.sh"

section "4/4 Summary"
printf '  %sCyberClock is live.%s\n\n' "$C_GREEN" "$C_RESET"
print_targets
printf '  %s\n' "Mode: $( [[ "$SERVER_WAS_RUNNING" == "true" ]] && echo 'existing server' || echo 'started by setup' )"
if [[ "$SERVER_WAS_RUNNING" != "true" && -f "$RUN_DIR/jboss-standalone.pid" ]]; then
    printf '  %s\n' "Stop server: kill \$(cat \"$RUN_DIR/jboss-standalone.pid\")"
fi
