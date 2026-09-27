#!/usr/bin/env bash
set -Eeuo pipefail

fail() {
    echo "Self-hosted runner preflight failed: $*" >&2
    exit 1
}

[[ "$(uname -s)" == "Linux" ]] || fail "Linux is required."
[[ "$(uname -m)" == "x86_64" ]] || fail "x86_64 is required."

for command_name in bash git python3; do
    command -v "${command_name}" >/dev/null 2>&1 || fail "Missing command: ${command_name}"
done

jdk_bin=""
if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/javac" ]]; then
    jdk_bin="${JAVA_HOME}/bin"
elif command -v javac >/dev/null 2>&1; then
    jdk_bin="$(dirname "$(readlink -f "$(command -v javac)")")"
else
    fail "JDK 17 was not found."
fi

for command_name in java javac keytool jarsigner; do
    [[ -x "${jdk_bin}/${command_name}" ]] || fail "Missing JDK command: ${command_name}"
done

javac_version="$(env -u JAVA_TOOL_OPTIONS "${jdk_bin}/javac" -version 2>&1 | awk '$1 == "javac" {print $2}')"
[[ "${javac_version}" == 17.* ]] || fail "JDK 17 is required; found javac ${javac_version}."

java_home="$(dirname "${jdk_bin}")"

sdk_candidates=(
    "${ANDROID_SDK_ROOT:-}"
    "${ANDROID_HOME:-}"
    "${HOME:?}/Android/Sdk"
    "/opt/android-sdk"
)

android_sdk_root=""
for candidate in "${sdk_candidates[@]}"; do
    if [[ -n "${candidate}" && -f "${candidate}/platforms/android-37.0/android.jar" ]]; then
        android_sdk_root="${candidate}"
        break
    fi
done

[[ -n "${android_sdk_root}" ]] || fail "Android SDK Platform 37 was not found. Run scripts/setup-self-hosted-runner-ubuntu.sh first."
[[ -x "${android_sdk_root}/build-tools/36.0.0/apksigner" ]] || fail "Android Build Tools 36.0.0 are missing."
[[ -x "${android_sdk_root}/platform-tools/adb" ]] || fail "Android platform-tools are missing."

if [[ "${RUN_MIGRATION_TEST:-false}" == "true" ]]; then
    [[ -e /dev/kvm ]] || fail "/dev/kvm is required for the migration emulator test."
    [[ -r /dev/kvm && -w /dev/kvm ]] || fail "The runner user needs read/write access to /dev/kvm."
    [[ -x "${android_sdk_root}/emulator/emulator" ]] || fail "Android Emulator is missing."
    [[ -x "${android_sdk_root}/cmdline-tools/latest/bin/avdmanager" ]] || command -v avdmanager >/dev/null 2>&1 || fail "avdmanager is missing."
    [[ -d "${android_sdk_root}/system-images/android-35/google_apis/x86_64" ]] || fail "The API 35 Google APIs x86_64 image is missing."
fi

if [[ -n "${GITHUB_ENV:-}" && -n "${GITHUB_PATH:-}" ]]; then
    {
        echo "JAVA_HOME=${java_home}"
        echo "ANDROID_HOME=${android_sdk_root}"
        echo "ANDROID_SDK_ROOT=${android_sdk_root}"
    } >> "${GITHUB_ENV}"
    {
        echo "${java_home}/bin"
        echo "${android_sdk_root}/platform-tools"
        echo "${android_sdk_root}/emulator"
        echo "${android_sdk_root}/cmdline-tools/latest/bin"
    } >> "${GITHUB_PATH}"
fi

echo "Preflight passed: JDK ${javac_version}, Android SDK ${android_sdk_root}"
