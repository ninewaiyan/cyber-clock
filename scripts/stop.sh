#!/usr/bin/env bash
# Stop local CyberClock servers: the embedded Jetty runner (run-local.sh) and/or
# the JBoss EAP instance started by setup.sh. External servers are left untouched;
# use jboss-cli.sh --connect --command=:shutdown for those.
# Usage: ./scripts/stop.sh [--local] [--jboss]
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

STOP_LOCAL=false
STOP_JBOSS=false
for arg in "$@"; do
    case "$arg" in
        --local) STOP_LOCAL=true ;;
        --jboss) STOP_JBOSS=true ;;
        -h|--help)
            sed -n '2,5p' "$0" | sed 's/^# \{0,1\}//'
            exit 0
            ;;
        *) die "Unknown argument: $arg (try --help)" ;;
    esac
done
if [[ "$STOP_LOCAL" == "false" && "$STOP_JBOSS" == "false" ]]; then
    STOP_LOCAL=true
    STOP_JBOSS=true
fi

require_cmd ps

stop_pid() {
    local pid="$1" label="$2" pidfile="$3" timeout="${4:-30}" waited=0
    log "Stopping $label (PID $pid)..."
    kill "$pid" 2>/dev/null || true
    while (( waited < timeout )); do
        if ! kill -0 "$pid" 2>/dev/null; then
            [[ -n "$pidfile" ]] && rm -f "$pidfile"
            ok "$label stopped."
            return 0
        fi
        sleep 1
        waited=$((waited + 1))
    done
    warn "$label (PID $pid) has not exited after ${timeout}s."
    return 1
}

stop_local() {
    local pidfile="$RUN_DIR/jetty-local.pid"
    local -a pids=()
    local pid cmdline proc found

    if [[ -f "$pidfile" ]]; then
        pid="$(tr -dc '0-9' < "$pidfile" || true)"
        if [[ -n "$pid" ]] && kill -0 "$pid" 2>/dev/null; then
            cmdline="$(tr '\0' ' ' < "/proc/$pid/cmdline" 2>/dev/null || true)"
            if [[ "$cmdline" != *"$REPO_ROOT"* || "$cmdline" != *"jetty-runner"* || "$cmdline" != *"java"* ]]; then
                die "PID $pid does not look like the CyberClock local Jetty runner for $REPO_ROOT. Refusing to stop it."
            fi
            pids+=("$pid")
        else
            warn "Local runner process ${pid:-<empty>} is not running; removing stale PID file."
            rm -f "$pidfile"
        fi
    fi

    # Fallback for runners started before PID files existed: match this repo's Jetty jar + WAR.
    if (( ${#pids[@]} == 0 )); then
        for proc in /proc/[0-9]*/cmdline; do
            [[ -r "$proc" ]] || continue
            cmdline="$(tr '\0' ' ' < "$proc" 2>/dev/null || true)"
            if [[ "$cmdline" == *"$REPO_ROOT"* && "$cmdline" == *"jetty-runner"* && "$cmdline" == *"java"* ]]; then
                pid="${proc#/proc/}"
                pids+=("${pid%/cmdline}")
            fi
        done
    fi

    if (( ${#pids[@]} == 0 )); then
        if [[ "$STOP_LOCAL" == "true" && "$STOP_JBOSS" == "false" ]]; then
            warn "No local Jetty runner for $REPO_ROOT is running. Nothing to stop."
        fi
        return 0
    fi

    found=0
    for pid in "${pids[@]}"; do
        stop_pid "$pid" "local Jetty runner" "$pidfile" 30 || found=1
    done
    return "$found"
}

stop_jboss() {
    local pidfile="$RUN_DIR/jboss-standalone.pid"
    if [[ ! -f "$pidfile" ]]; then
        if [[ "$STOP_JBOSS" == "true" && "$STOP_LOCAL" == "false" ]]; then
            warn "No setup-managed server PID file at $pidfile. Nothing to stop."
        fi
        return 0
    fi

    local pid cmdline
    pid="$(tr -dc '0-9' < "$pidfile" || true)"
    if [[ -z "$pid" ]] || ! kill -0 "$pid" 2>/dev/null; then
        warn "Process ${pid:-<empty>} is not running; removing stale PID file."
        rm -f "$pidfile"
        return 0
    fi

    resolve_jboss
    cmdline="$(tr '\0' ' ' < "/proc/$pid/cmdline" 2>/dev/null || true)"
    if [[ "$cmdline" != *"$JBOSS_HOME"* || "$cmdline" != *"java"* ]]; then
        die "PID $pid does not look like the JBoss EAP JVM for $JBOSS_HOME. Refusing to stop it."
    fi

    stop_pid "$pid" "setup-managed JBoss EAP" "$pidfile" 30 || {
        warn "Inspect $JBOSS_HOME/standalone/log/server.log."
        return 1
    }
}

status=0
[[ "$STOP_LOCAL" == "true" ]] && { stop_local || status=1; }
[[ "$STOP_JBOSS" == "true" ]] && { stop_jboss || status=1; }
exit "$status"
