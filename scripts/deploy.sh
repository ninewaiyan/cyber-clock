#!/usr/bin/env bash
# Deploy target/cyberclock.war to JBoss EAP 8.1 and verify the JSON endpoints.
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

SOURCE_WAR="${WAR_PATH}"
while [[ $# -gt 0 ]]; do
    case "$1" in
        --war) SOURCE_WAR="${2:?--war needs a path}"; shift 2 ;;
        -h|--help) sed -n '2,3p' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
        *) die "Unknown argument: $1 (try --help)" ;;
    esac
done

require_cmd curl stat
resolve_jboss

[[ -f "$SOURCE_WAR" ]] || die "WAR not found: $SOURCE_WAR (run ./scripts/build.sh first)."
[[ -d "$DEPLOY_DIR" ]] || die "Deployment directory not found: $DEPLOY_DIR"
[[ -w "$DEPLOY_DIR" ]] || die "Deployment directory is not writable by $(id -un): $DEPLOY_DIR"

if [[ "$(http_status "$BASE_URL/")" == "000" ]]; then
    die "No HTTP response from $BASE_URL. Start JBoss EAP or run ./scripts/setup.sh."
fi

log "Deploying $SOURCE_WAR -> $DEPLOY_DIR/$WAR_NAME (context $CONTEXT_PATH)"
START_EPOCH="$(date +%s)"
FAILED_MARK="$DEPLOY_DIR/$WAR_NAME.failed"
DEPLOYED_MARK="$DEPLOY_DIR/$WAR_NAME.deployed"
STAGE="$DEPLOY_DIR/.${WAR_NAME}.staging.$$"

cleanup() { rm -f "$STAGE"; }
trap cleanup EXIT

cp "$SOURCE_WAR" "$STAGE"
chmod 0644 "$STAGE"
mv -f "$STAGE" "$DEPLOY_DIR/$WAR_NAME"
trap - EXIT

log "Waiting for the JBoss deployment scanner (up to ${DEPLOY_TIMEOUT}s)..."
DEADLINE=$((SECONDS + DEPLOY_TIMEOUT))
DEPLOY_OK=false
while (( SECONDS < DEADLINE )); do
    FAILED_MTIME="$(stat -c %Y "$FAILED_MARK" 2>/dev/null || echo 0)"
    DEPLOYED_MTIME="$(stat -c %Y "$DEPLOYED_MARK" 2>/dev/null || echo 0)"
    if [[ -f "$FAILED_MARK" && "$FAILED_MTIME" -ge $((START_EPOCH - 1)) ]]; then
        err "JBoss EAP reported a failed deployment ($FAILED_MARK)."
        if [[ -f "${FAILED_MARK}.txt" ]]; then
            err "Last deployment failure details:"
            tail -40 "${FAILED_MARK}.txt" >&2 || true
        fi
        exit 1
    fi
    if [[ -f "$DEPLOYED_MARK" && "$DEPLOYED_MTIME" -ge $((START_EPOCH - 1)) ]]; then
        DEPLOY_OK=true
        break
    fi
    sleep 1
done

if [[ "$DEPLOY_OK" != "true" ]]; then
    err "Deployment did not complete within ${DEPLOY_TIMEOUT}s."
    if [[ -f "$JBOSS_HOME/standalone/log/server.log" ]]; then
        err "Recent JBoss server.log lines:"
        tail -25 "$JBOSS_HOME/standalone/log/server.log" >&2 || true
    fi
    exit 1
fi

ok "Deployment marker: $DEPLOYED_MARK"
wait_for_http "$APP_API_HEALTH" 30 "CyberClock health endpoint ($APP_API_HEALTH)" || exit 1

"$SCRIPT_DIR/verify.sh"
