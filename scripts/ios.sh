#!/usr/bin/env bash
# Root helper for building, testing, linting, installing, and inspecting the iOS app.
# Works from the repository root (or any directory) with derived data in ios/build.
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd -- "${SCRIPT_DIR}/.." && pwd)"
IOS_DIR="${REPO_ROOT}/ios"
PROJECT="${IOS_DIR}/MetroPrague.xcodeproj"
SCHEME="MetroPrague"
DERIVED_DATA="${IOS_DIR}/build"
APP_BUNDLE="${DERIVED_DATA}/Build/Products/Debug-iphonesimulator/MetroPrague.app"
BUNDLE_ID="dev.pukan.metroprague"

resolve_destination() {
    "${IOS_DIR}/scripts/simulator-destination.sh"
}

resolve_simulator_target() {
    if [[ -n "${SIMULATOR_UDID:-}" ]]; then
        printf '%s\n' "${SIMULATOR_UDID}"
        return 0
    fi
    if xcrun simctl list devices booted 2>/dev/null | grep -q "(Booted)"; then
        printf '%s\n' "booted"
        return 0
    fi
    local dest
    dest="$(resolve_destination)"
    printf '%s\n' "${dest#id=}"
}

usage() {
    cat <<'EOF'
Usage: scripts/ios.sh <command> [args...]

Commands:
  build          Build the MetroPrague scheme for an iOS 26+ simulator
  test           Run Swift Testing suites (pass e.g. -only-testing:MetroPragueTests/<Suite>)
  lint           Run swift-format lint --strict on MetroPrague and MetroPragueTests
  format         Run swift-format format --in-place on MetroPrague and MetroPragueTests
  install        Build (unless --no-build) and install Debug .app onto the simulator
  logs           Stream unified logs for MetroPrague from the booted simulator
  destination    Print the resolved xcodebuild -destination value
  clean          Remove ios/build derived data
  help           Show this message

Environment:
  SIMULATOR_UDID Optional UDID to target a specific iOS simulator.

Note: Boot, launch, interact with, and screenshot simulators through T3 device tools
(device_open / agent-device), not via xcrun simctl.
EOF
}

cmd="${1:-help}"
if [[ $# -gt 0 ]]; then
    shift
fi

case "${cmd}" in
    build)
        dest="$(resolve_destination)"
        exec xcodebuild build \
            -project "${PROJECT}" \
            -scheme "${SCHEME}" \
            -destination "${dest}" \
            -derivedDataPath "${DERIVED_DATA}" \
            "$@"
        ;;
    test)
        dest="$(resolve_destination)"
        exec xcodebuild test \
            -project "${PROJECT}" \
            -scheme "${SCHEME}" \
            -destination "${dest}" \
            -derivedDataPath "${DERIVED_DATA}" \
            "$@"
        ;;
    lint)
        exec xcrun swift-format lint --strict --recursive \
            "${IOS_DIR}/MetroPrague" "${IOS_DIR}/MetroPragueTests" "$@"
        ;;
    format)
        exec xcrun swift-format format --in-place --recursive \
            "${IOS_DIR}/MetroPrague" "${IOS_DIR}/MetroPragueTests" "$@"
        ;;
    install)
        skip_build=0
        build_args=()
        for arg in "$@"; do
            if [[ "${arg}" == "--no-build" ]]; then
                skip_build=1
            else
                build_args+=("${arg}")
            fi
        done

        if [[ "${skip_build}" -eq 0 ]]; then
            dest="$(resolve_destination)"
            xcodebuild build \
                -project "${PROJECT}" \
                -scheme "${SCHEME}" \
                -destination "${dest}" \
                -derivedDataPath "${DERIVED_DATA}" \
                "${build_args[@]}"
        fi

        if [[ ! -d "${APP_BUNDLE}" ]]; then
            echo "Built app not found at ${APP_BUNDLE}. Run 'scripts/ios.sh build' first." >&2
            exit 1
        fi

        target="$(resolve_simulator_target)"
        exec xcrun simctl install "${target}" "${APP_BUNDLE}"
        ;;
    logs)
        target="${SIMULATOR_UDID:-booted}"
        exec xcrun simctl spawn "${target}" log stream \
            --predicate "process == \"MetroPrague\" OR subsystem BEGINSWITH \"${BUNDLE_ID}\"" \
            "$@"
        ;;
    destination)
        exec "${IOS_DIR}/scripts/simulator-destination.sh"
        ;;
    clean)
        rm -rf "${DERIVED_DATA}"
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
