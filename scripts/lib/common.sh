#!/usr/bin/env bash
# Shared helpers for the CyberClock build/deploy scripts.

if [[ -t 1 ]]; then
    C_RESET=$'\033[0m'
    C_GREEN=$'\033[38;5;154m'
    C_CYAN=$'\033[38;5;45m'
    C_YELLOW=$'\033[38;5;221m'
    C_RED=$'\033[38;5;204m'
    C_DIM=$'\033[2m'
else
    C_RESET=""
    C_GREEN=""
    C_CYAN=""
    C_YELLOW=""
    C_RED=""
    C_DIM=""
fi

COMMON_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$COMMON_DIR/../.." && pwd)"

PROJECT_VERSION="$(sed -n 's:.*<version>\(.*\)</version>.*:\1:p' "$REPO_ROOT/pom.xml" | head -1)"
PROJECT_VERSION="${PROJECT_VERSION:-1.0.0}"

WAR_PATH="$REPO_ROOT/target/cyberclock.war"
WAR_NAME="${WAR_NAME:-cyberclock.war}"
WAR_NAME="$(basename "$WAR_NAME")"
case "$WAR_NAME" in
    *.war) ;;
    *) WAR_NAME="${WAR_NAME}.war" ;;
esac

if [[ "$WAR_NAME" == "ROOT.war" ]]; then
    CONTEXT_PATH="/"
else
    CONTEXT_PATH="/${WAR_NAME%.war}"
fi

JBOSS_HOST="${JBOSS_HOST:-127.0.0.1}"
JBOSS_HTTP_PORT="${JBOSS_HTTP_PORT:-8080}"
JBOSS_BIND="${JBOSS_BIND:-127.0.0.1}"
BASE_URL="http://${JBOSS_HOST}:${JBOSS_HTTP_PORT}"
APP_URL="${BASE_URL}${CONTEXT_PATH%/}/"
APP_API_HEALTH="${APP_URL}api/health"
APP_API_INFO="${APP_URL}api/info"
APP_API_ZONES="${APP_URL}api/zones"

RUN_DIR="$REPO_ROOT/.run"
JBOSS_START_TIMEOUT="${JBOSS_START_TIMEOUT:-120}"
DEPLOY_TIMEOUT="${DEPLOY_TIMEOUT:-90}"

log() { printf '%s==>%s %s\n' "$C_CYAN" "$C_RESET" "$*"; }
ok() { printf '%s[OK]%s  %s\n' "$C_GREEN" "$C_RESET" "$*"; }
warn() { printf '%s[!!]%s  %s\n' "$C_YELLOW" "$C_RESET" "$*" >&2; }
err() { printf '%s[XX]%s  %s\n' "$C_RED" "$C_RESET" "$*" >&2; }
section() { printf '\n%s%s%s\n' "$C_CYAN" "$*" "$C_RESET"; }
die() { err "$*"; exit 1; }

is_true() {
    case "${1,,}" in
        1|true|yes|on) return 0 ;;
        *) return 1 ;;
    esac
}

require_cmd() {
    local cmd
    for cmd in "$@"; do
        command -v "$cmd" >/dev/null 2>&1 || die "Required command not found: $cmd"
    done
}

resolve_java() {
    local candidate java_major
    for candidate in "${JAVA_HOME:-}" "$REPO_ROOT/.tools/jdk17" "$REPO_ROOT/../.tools/jdk17"; do
        if [[ -n "$candidate" && -x "$candidate/bin/java" && -x "$candidate/bin/javac" ]]; then
            JAVA_HOME="$(cd "$candidate" && pwd)"
            export JAVA_HOME
            break
        fi
    done
    if [[ -z "${JAVA_HOME:-}" ]] && command -v java >/dev/null 2>&1; then
        candidate="$(dirname "$(dirname "$(readlink -f "$(command -v java)")")")"
        if [[ -x "$candidate/bin/javac" ]]; then
            JAVA_HOME="$candidate"
            export JAVA_HOME
        fi
    fi
    [[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/java" ]] || \
        die "Java 17 JDK not found. Set JAVA_HOME to a JDK 17 installation."

    java_major="$("$JAVA_HOME/bin/java" -XshowSettings:properties -version 2>&1 \
        | awk -F'= ' '/java.specification.version/ {print $2; exit}')"
    if [[ -n "$java_major" && "$java_major" =~ ^[0-9]+$ && "$java_major" -lt 17 ]]; then
        die "Java 17 or newer is required; JAVA_HOME points to Java $java_major ($JAVA_HOME)."
    fi
    ok "Java: $("$JAVA_HOME/bin/java" -version 2>&1 | head -1) (JAVA_HOME=$JAVA_HOME)"
}

resolve_maven() {
    local candidate
    if [[ -n "${MVN:-}" && -x "${MVN}" ]]; then
        MVN_BIN="$MVN"
        return 0
    fi
    if command -v mvn >/dev/null 2>&1; then
        MVN_BIN="$(command -v mvn)"
        return 0
    fi
    for candidate in "$REPO_ROOT/.tools/maven/bin/mvn" "$REPO_ROOT/../.tools/maven/bin/mvn"; do
        if [[ -x "$candidate" ]]; then
            MVN_BIN="$candidate"
            return 0
        fi
    done
    die "Maven not found. Install Maven 3.9+ or set MVN=/path/to/mvn."
}

resolve_jboss() {
    local candidate
    if [[ -n "${JBOSS_HOME:-}" && -x "${JBOSS_HOME}/bin/standalone.sh" ]]; then
        JBOSS_HOME="$(cd "$JBOSS_HOME" && pwd)"
        export JBOSS_HOME
    else
        for candidate in "$REPO_ROOT/.runtime/jboss-eap-8.1" "$REPO_ROOT/../.runtime/jboss-eap-8.1" \
                         "/opt/jboss/jboss-eap-8.1" "/opt/jboss-eap-8.1" \
                         "/opt/redhat/jboss-eap-8.1" "/opt/eap-8.1"; do
            if [[ -x "$candidate/bin/standalone.sh" ]]; then
                JBOSS_HOME="$(cd "$candidate" && pwd)"
                export JBOSS_HOME
                break
            fi
        done
    fi
    [[ -n "${JBOSS_HOME:-}" && -x "$JBOSS_HOME/bin/standalone.sh" ]] || \
        die "JBoss EAP 8.1 not found. Set JBOSS_HOME to the EAP installation directory."
    DEPLOY_DIR="$JBOSS_HOME/standalone/deployments"
}

http_status() {
    local url="$1" timeout="${2:-3}"
    curl -sS -o /dev/null -w '%{http_code}' --max-time "$timeout" "$url" 2>/dev/null || true
}

wait_for_http() {
    local url="$1" timeout="$2" label="${3:-$1}" waited=0 status
    while (( waited < timeout )); do
        status="$(http_status "$url" 2)"
        if [[ "$status" != "000" && -n "$status" ]]; then
            return 0
        fi
        sleep 1
        waited=$((waited + 1))
    done
    err "Timed out after ${timeout}s waiting for $label"
    return 1
}

print_targets() {
    printf '  UI          %s\n' "$APP_URL"
    printf '  Health      %s\n' "$APP_API_HEALTH"
    printf '  System info %s\n' "$APP_API_INFO"
    printf '  Zones       %s\n' "$APP_API_ZONES"
}
