#!/usr/bin/env bash
# Verify a running CyberClock deployment: UI assets, JSON APIs and hardening headers.
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

require_cmd curl grep sed awk

TMP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/cyberclock-verify.XXXXXX")"
cleanup() { rm -rf "$TMP_DIR"; }
trap cleanup EXIT

FAILURES=0
fail() { err "$*"; FAILURES=$((FAILURES + 1)); }

UA="CyberClock-Verify"
EXPECTED_VERSION="${EXPECTED_VERSION:-$PROJECT_VERSION}"

section "CyberClock verification // $APP_URL"

# ---- 1. Static console ------------------------------------------------------
UI_CODE="$(curl -sS -o "$TMP_DIR/index.html" -w '%{http_code}' --max-time 6 -A "$UA" "$APP_URL" || true)"
if [[ "$UI_CODE" == "200" ]] && grep -q "CyberClock" "$TMP_DIR/index.html"; then
    ok "UI             200  $APP_URL"
else
    fail "UI             unexpected response (HTTP ${UI_CODE:-none}) at $APP_URL"
fi

ASSET_FAIL=0
for asset in assets/css/app.css assets/js/app.js assets/img/favicon.svg; do
    CODE="$(curl -sS -o /dev/null -w '%{http_code}' --max-time 6 -A "$UA" "${APP_URL}${asset}" || true)"
    [[ "$CODE" == "200" ]] || { fail "Static asset   $asset returned HTTP ${CODE:-none}"; ASSET_FAIL=1; }
done
[[ "$ASSET_FAIL" == "0" ]] && ok "Static assets  200  css, js and favicon reachable"

# ---- 2. /api/health ---------------------------------------------------------
HEALTH_CODE="$(curl -sS -o "$TMP_DIR/health.json" -D "$TMP_DIR/headers.txt" -w '%{http_code}' --max-time 6 -A "$UA" "$APP_API_HEALTH" || true)"
if [[ "$HEALTH_CODE" == "200" ]] \
    && grep -Fq '"status": "UP"' "$TMP_DIR/health.json" \
    && grep -Fq '"available": true' "$TMP_DIR/health.json" \
    && grep -Fq "\"version\": \"$EXPECTED_VERSION\"" "$TMP_DIR/health.json"; then
    ok "GET /api/health 200  status UP / version $EXPECTED_VERSION"
else
    fail "GET /api/health failed or returned an unexpected payload (HTTP ${HEALTH_CODE:-none})"
    sed -n '1,20p' "$TMP_DIR/health.json" >&2 || true
fi

# ---- 3. /api/info -----------------------------------------------------------
INFO_CODE="$(curl -sS -o "$TMP_DIR/info.json" -w '%{http_code}' --max-time 6 -A "$UA" "$APP_API_INFO" || true)"
if [[ "$INFO_CODE" == "200" ]] \
    && grep -Fq '"available": true' "$TMP_DIR/info.json" \
    && grep -Fq "\"version\": \"$EXPECTED_VERSION\"" "$TMP_DIR/info.json" \
    && grep -Fq '"serverProduct":' "$TMP_DIR/info.json" \
    && grep -Fq '"serverVersion":' "$TMP_DIR/info.json" \
    && grep -Fq '"serverVendor":' "$TMP_DIR/info.json" \
    && grep -Fq '"host":' "$TMP_DIR/info.json" \
    && grep -Fq '"disks":' "$TMP_DIR/info.json" \
    && grep -Fq '"physicalMemoryTotalBytes":' "$TMP_DIR/info.json" \
    && grep -Fq '"memory":' "$TMP_DIR/info.json" \
    && grep -Fq '"uptime":' "$TMP_DIR/info.json"; then
    SERVER_PRODUCT="$(sed -n 's/.*"serverProduct": "\([^"]*\)".*/\1/p' "$TMP_DIR/info.json" | head -1)"
    JAVA_VERSION="$(sed -n 's/.*"javaVersion": "\([^"]*\)".*/\1/p' "$TMP_DIR/info.json" | head -1)"
    ok "GET /api/info   200  ${SERVER_PRODUCT:-server} / Java ${JAVA_VERSION:-unknown}"
else
    fail "GET /api/info failed or returned an unexpected payload (HTTP ${INFO_CODE:-none})"
    sed -n '1,20p' "$TMP_DIR/info.json" >&2 || true
fi

# ---- 4. /api/zones ----------------------------------------------------------
ZONES_CODE="$(curl -sS -o "$TMP_DIR/zones.json" -w '%{http_code}' --max-time 6 -A "$UA" "$APP_API_ZONES" || true)"
ZONES_OK=false
if [[ "$ZONES_CODE" == "200" ]] && grep -Fq '"count": 8' "$TMP_DIR/zones.json"; then
    ZONES_OK=true
    for city in Yangon Singapore Bangkok Tokyo Dubai London "New York" Sydney; do
        if ! grep -Fq "\"city\": \"$city\"" "$TMP_DIR/zones.json"; then
            ZONES_OK=false
            fail "GET /api/zones is missing the city: $city"
        fi
    done
fi
if [[ "$ZONES_CODE" == "200" ]]; then
    if [[ "$ZONES_OK" == "true" ]]; then
        ok "GET /api/zones  200  8 timezones + UTC reference"
    else
        fail "GET /api/zones omitted one or more expected cities or the count field"
    fi
else
    fail "GET /api/zones failed (HTTP ${ZONES_CODE:-none})"
fi

# ---- 5. Hardening headers ---------------------------------------------------
HEADERS_PRESENT=0
for header in content-security-policy x-content-type-options x-frame-options referrer-policy permissions-policy cross-origin-opener-policy cross-origin-resource-policy; do
    if grep -qi "^${header}:" "$TMP_DIR/headers.txt"; then
        HEADERS_PRESENT=$((HEADERS_PRESENT + 1))
    else
        fail "Missing security header on /api/health: $header"
    fi
done
if grep -qi '^content-security-policy:.*frame-ancestors' "$TMP_DIR/headers.txt" \
    && grep -qi '^cache-control:.*no-store' "$TMP_DIR/headers.txt"; then
    ok "Security        7/7 headers present; CSP frame-ancestors + no-store cache verified"
else
    fail "CSP frame-ancestors or no-store Cache-Control missing on /api/health"
fi

if (( FAILURES > 0 )); then
    err "Verification failed with $FAILURES issue(s)."
    exit 1
fi

section "Verification passed"
print_targets
