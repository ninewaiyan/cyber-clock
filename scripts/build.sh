#!/usr/bin/env bash
# Build CyberClock: runs the JUnit tests and packages target/cyberclock.war + target/sample.war.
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
resolve_java
resolve_maven

log "Building CyberClock v${PROJECT_VERSION} with Maven: $MVN_BIN"
(
    cd "$REPO_ROOT"
    "$MVN_BIN" -B clean package "$@"
)

for artifact in "$REPO_ROOT/target/cyberclock.war" "$REPO_ROOT/target/sample.war"; do
    [[ -f "$artifact" ]] || die "Build finished but $artifact is missing."
done
WAR_SIZE="$(du -h "$WAR_PATH" | awk '{print $1}')"
ok "Built $WAR_PATH ($WAR_SIZE)"
ok "Built $REPO_ROOT/target/sample.war (generic drop-in WAR; deploy as sample.war for context /sample)"
printf '  %sLocal lightweight run: ./scripts/run-local.sh [--port 8080]%s\n' "$C_DIM" "$C_RESET"
