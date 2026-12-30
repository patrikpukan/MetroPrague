#!/usr/bin/env bash
# Root helper for building, testing, installing, and inspecting the Android app.
# Works from the repository root (or any directory) and resolves ANDROID_HOME
# automatically from android/local.properties when unset in the shell.
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd -- "${SCRIPT_DIR}/.." && pwd)"
ANDROID_DIR="${REPO_ROOT}/android"
APP_ID="dev.pukan.metroprague"
KEYSTORE_PROPERTIES="${ANDROID_DIR}/keystore.properties"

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

# Creates the key that signs uploads to Google Play, outside the repository, and the gitignored
# file that tells Gradle where it is. Never replaces an existing key.
create_upload_key() {
    local key_file="${HOME}/.android/metroprague-upload.jks" key_alias="upload" password repeated
    if [[ -e "${key_file}" || -e "${KEYSTORE_PROPERTIES}" ]]; then
        echo "An upload key is already set up (${key_file} or ${KEYSTORE_PROPERTIES} exists)." >&2
        exit 1
    fi
    if ! command -v keytool >/dev/null 2>&1; then
        echo "keytool not found. Install a JDK or add its bin directory to PATH." >&2
        exit 1
    fi
    read -r -s -p "New upload key password (at least 12 characters): " password
    echo
    read -r -s -p "Repeat the password: " repeated
    echo
    if [[ "${password}" != "${repeated}" ]]; then
        echo "The passwords do not match." >&2
        exit 1
    fi
    if [[ ! "${password}" =~ ^[[:graph:]]{12,}$ ]]; then
        echo "Use at least 12 characters, without spaces." >&2
        exit 1
    fi

    umask 077
    mkdir -p "$(dirname -- "${key_file}")"
    # Passed through the environment, so the password does not show up in the process list.
    UPLOAD_KEY_PASSWORD="${password}" keytool -genkeypair -storetype PKCS12 \
        -keystore "${key_file}" -alias "${key_alias}" -keyalg RSA -keysize 4096 -validity 10000 \
        -dname "CN=MetroPrague" -storepass:env UPLOAD_KEY_PASSWORD
    # A backslash is an escape character in properties files.
    {
        printf 'storeFile=%s\n' "${key_file}"
        printf 'storePassword=%s\n' "${password//\\/\\\\}"
        printf 'keyAlias=%s\n' "${key_alias}"
        printf 'keyPassword=%s\n' "${password//\\/\\\\}"
    } > "${KEYSTORE_PROPERTIES}"
    echo "Created ${key_file}"
    echo "Created ${KEYSTORE_PROPERTIES}"
    echo "Back up the key file and its password somewhere safe, such as a password manager."
}

build_signed_bundle() {
    local module bundle verification
    if [[ ! -f "${KEYSTORE_PROPERTIES}" ]]; then
        echo "No upload key. Run scripts/android.sh create-upload-key first." >&2
        exit 1
    fi
    configure_sdk_env
    "${ANDROID_DIR}/gradlew" -p "${ANDROID_DIR}" bundleRelease "$@"
    for module in app wear; do
        bundle="${ANDROID_DIR}/${module}/build/outputs/bundle/release/${module}-release.aab"
        # jarsigner succeeds for unsigned files too, so check what it says.
        verification="$(LC_ALL=C jarsigner -J-Duser.language=en -verify "${bundle}")"
        if [[ "${verification}" != *"jar verified."* ]]; then
            echo "The bundle is not signed: ${bundle}" >&2
            exit 1
        fi
        echo "Signed bundle: ${bundle}"
    done
}

usage() {
    cat <<'EOF'
Usage: scripts/android.sh <command> [args...]

Commands:
  build          Compile the phone and watch debug APKs (assembleDebug)
  test           Run JVM unit tests
  android-test   Run the phone app's instrumentation tests on a connected/emulated phone
  android-test-wear
                 Run the watch app's instrumentation tests on a connected/emulated watch
  install        Build and install the phone debug APK
  install-wear   Build and install the watch debug APK
  create-upload-key
                 Create the Google Play upload key (once; asks for a password)
  bundle         Build the signed phone and watch release bundles for Google Play
  clean          Remove Gradle build outputs
  logs           Stream logcat for dev.pukan.metroprague (pass extra adb logcat flags)
  adb [args...]  Run adb with the resolved Android SDK platform-tools on PATH
  env            Print resolved ANDROID_HOME and adb path
  help           Show this message

With a phone and a watch connected, choose one by setting ANDROID_SERIAL.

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
        exec "${ANDROID_DIR}/gradlew" -p "${ANDROID_DIR}" :app:connectedAndroidTest "$@"
        ;;
    android-test-wear)
        configure_sdk_env
        exec "${ANDROID_DIR}/gradlew" -p "${ANDROID_DIR}" :wear:connectedAndroidTest "$@"
        ;;
    install)
        configure_sdk_env
        exec "${ANDROID_DIR}/gradlew" -p "${ANDROID_DIR}" :app:installDebug "$@"
        ;;
    install-wear)
        configure_sdk_env
        exec "${ANDROID_DIR}/gradlew" -p "${ANDROID_DIR}" :wear:installDebug "$@"
        ;;
    create-upload-key)
        create_upload_key
        ;;
    bundle)
        build_signed_bundle "$@"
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
