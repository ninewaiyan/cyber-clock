#!/usr/bin/env bash
# Stop the JBoss EAP instance that was started by ./scripts/setup.sh.
# External servers are left untouched; use jboss-cli.sh --connect --command=:shutdown for those.
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

for arg in "$@"; do
    if [[ "$arg" == "-h" || "$arg" == "--help" ]]; then
        sed -n '2,3p' "$0" | sed 's/^# \{0,1\}//'
        exit 0
    fi
done

require_cmd ps
resolve_jboss

PID_FILE="$RUN_DIR/jboss-standalone.pid"
if [[ ! -f "$PID_FILE" ]]; then
    warn "No setup-managed server PID file at $PID_FILE. Nothing to stop."
    exit 0
fi

PID="$(tr -dc '0-9' < "$PID_FILE")"
if [[ -z "$PID" ]] || ! kill -0 "$PID" 2>/dev/null; then
    warn "Process ${PID:-<empty>} is not running; removing stale PID file."
    rm -f "$PID_FILE"
    exit 0
fi

CMDLINE="$(tr '\0' ' ' < "/proc/$PID/cmdline" 2>/dev/null || true)"
if [[ "$CMDLINE" != *"$JBOSS_HOME"* || "$CMDLINE" != *"java"* ]]; then
    die "PID $PID does not look like the JBoss EAP JVM for $JBOSS_HOME. Refusing to stop it."
fi

log "Stopping setup-managed JBoss EAP (PID $PID)..."
kill "$PID" 2>/dev/null || true
WAITED=0
while (( WAITED < 30 )); do
    if ! kill -0 "$PID" 2>/dev/null; then
        rm -f "$PID_FILE"
        ok "JBoss EAP stopped."
        exit 0
    fi
    sleep 1
    WAITED=$((WAITED + 1))
done
warn "JBoss EAP (PID $PID) has not exited after 30s. Inspect $JBOSS_HOME/standalone/log/server.log."
exit 1
