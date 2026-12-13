#!/usr/bin/env bash
# Root helper for building, testing, installing, and inspecting the Android app.
# Works from the repository root (or any directory) and resolves ANDROID_HOME
# automatically from android/local.properties when unset in the shell.
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd -- "${SCRIPT_DIR}/.." && pwd)"
ANDROID_DIR="${REPO_ROOT}/android"
APP_ID="dev.pukan.metroprague"

resolve_android_home() {
    if [[ -n "${ANDROID_HOME:-}" && -d "${ANDROID_HOME}" ]]; then
        printf '%s\n' "${ANDROID_HOME}"
        return 0
    fi
    if [[ -n "${ANDROID_SDK_ROOT:-}" && -d "${ANDROID_SDK_ROOT}" ]]; then
        printf '%s\n' "${ANDROID_SDK_ROOT}"
        return 0
    fi
    if [[ -f "${ANDROID_DIR}/local.properties" ]]; then
        local sdk_dir
        sdk_dir="$(awk -F= '/^sdk\.dir=/ { sub(/^sdk\.dir=/, ""); print; exit }' "${ANDROID_DIR}/local.properties")"
        sdk_dir="${sdk_dir//\\:/:}"
        sdk_dir="${sdk_dir//\\\\/\\}"
        if [[ -n "${sdk_dir}" && -d "${sdk_dir}" ]]; then
            printf '%s\n' "${sdk_dir}"
            return 0
        fi
    fi
    if [[ -d "${HOME}/Library/Android/sdk" ]]; then
        printf '%s\n' "${HOME}/Library/Android/sdk"
        return 0
    fi
    return 1
}

configure_sdk_env() {
    local sdk_dir
    if sdk_dir="$(resolve_android_home)"; then
        export ANDROID_HOME="${sdk_dir}"
        export ANDROID_SDK_ROOT="${sdk_dir}"
        export PATH="${ANDROID_HOME}/platform-tools:${ANDROID_HOME}/emulator:${PATH}"
    fi
}

require_adb() {
    configure_sdk_env
    if ! command -v adb >/dev/null 2>&1; then
        echo "adb not found. Set ANDROID_HOME or sdk.dir in android/local.properties." >&2
        exit 1
    fi
}

usage() {
    cat <<'EOF'
Usage: scripts/android.sh <command> [args...]

Commands:
  build          Compile the debug APK (assembleDebug)
  test           Run JVM unit tests
  android-test   Run instrumentation tests on a connected/emulated device
  install        Build and install the debug APK (installDebug)
  clean          Remove Gradle build outputs
  logs           Stream logcat for dev.pukan.metroprague (pass extra adb logcat flags)
  adb [args...]  Run adb with the resolved Android SDK platform-tools on PATH
  env            Print resolved ANDROID_HOME and adb path
  help           Show this message

Note: Launch, interact with, and screenshot emulators through T3 device tools
(device_open / agent-device), not via adb.
EOF
}

cmd="${1:-help}"
if [[ $# -gt 0 ]]; then
    shift
fi

case "${cmd}" in
    build)
        configure_sdk_env
        exec "${ANDROID_DIR}/gradlew" -p "${ANDROID_DIR}" assembleDebug "$@"
        ;;
    test)
        configure_sdk_env
        exec "${ANDROID_DIR}/gradlew" -p "${ANDROID_DIR}" test "$@"
        ;;
    android-test)
        configure_sdk_env
        exec "${ANDROID_DIR}/gradlew" -p "${ANDROID_DIR}" connectedAndroidTest "$@"
        ;;
    install)
        configure_sdk_env
        exec "${ANDROID_DIR}/gradlew" -p "${ANDROID_DIR}" installDebug "$@"
        ;;
    clean)
        configure_sdk_env
        exec "${ANDROID_DIR}/gradlew" -p "${ANDROID_DIR}" clean "$@"
        ;;
    logs)
        require_adb
        pid="$(adb shell pidof -s "${APP_ID}" 2>/dev/null | tr -d '\r' || true)"
        if [[ -n "${pid}" ]]; then
            exec adb logcat --pid="${pid}" "$@"
        else
            echo "Note: ${APP_ID} is not currently running; streaming filtered logcat." >&2
            exec adb logcat "${APP_ID}:V" AndroidRuntime:E '*:S' "$@"
        fi
        ;;
    adb)
        require_adb
        exec adb "$@"
        ;;
    env)
        configure_sdk_env
        echo "ANDROID_HOME=${ANDROID_HOME:-<unset>}"
        echo "adb=$(command -v adb 2>/dev/null || echo '<not found>')"
        echo "APP_ID=${APP_ID}"
        ;;
    help|-h|--help)
        usage
        ;;
    *)
        echo "Unknown command: ${cmd}" >&2
        usage >&2
        exit 2
        ;;
esac
