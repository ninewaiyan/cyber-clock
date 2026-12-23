#!/usr/bin/env bash
# Undeploy only CyberClock from JBoss EAP 8.1 (the server keeps running).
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

require_cmd curl
resolve_jboss

TARGET="$DEPLOY_DIR/$WAR_NAME"
if [[ ! -e "$TARGET" ]]; then
    warn "Nothing to undeploy: $TARGET does not exist."
    exit 0
fi

log "Removing $TARGET"
rm -f "$TARGET"

DEADLINE=$((SECONDS + 30))
UNDEPLOYED=false
while (( SECONDS < DEADLINE )); do
    STATUS="$(http_status "$APP_URL" 2)"
    if [[ "$STATUS" == "404" || "$STATUS" == "000" ]]; then
        UNDEPLOYED=true
        break
    fi
    sleep 1
done

if [[ "$UNDEPLOYED" == "true" ]]; then
    ok "CyberClock undeployed ($WAR_NAME removed from $DEPLOY_DIR)."
    printf '  JBoss EAP remains running. Redeploy with ./scripts/deploy.sh or ./scripts/setup.sh.\n'
else
    warn "Removed $TARGET, but $APP_URL still answers (HTTP ${STATUS:-unknown}). Check the JBoss server log."
    exit 1
fi
