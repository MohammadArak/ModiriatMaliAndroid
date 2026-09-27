#!/usr/bin/env bash
set -Eeuo pipefail

readonly CMDLINE_TOOLS_ID="15859902"
readonly CMDLINE_TOOLS_SHA256="4e4c464f145a7512b57d088ac6c278c03c9eea610886b35a5e0804e74eedf583"
readonly SDK_PLATFORM="platforms;android-37.0"
readonly BUILD_TOOLS="build-tools;36.0.0"
readonly EMULATOR_IMAGE="system-images;android-35;google_apis;x86_64"

with_emulator=false
if [[ "${1:-}" == "--with-emulator" ]]; then
    with_emulator=true
elif [[ $# -gt 0 ]]; then
    echo "Usage: $0 [--with-emulator]" >&2
    exit 2
fi

if [[ "$(uname -s)" != "Linux" || "$(uname -m)" != "x86_64" ]]; then
    echo "This setup script supports Ubuntu Linux x86_64 only." >&2
    exit 1
fi

if ! command -v sudo >/dev/null 2>&1; then
    echo "sudo is required for installing Ubuntu packages." >&2
    exit 1
fi

echo "Installing Ubuntu build dependencies..."
sudo apt-get update
sudo DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    ca-certificates curl git jq unzip zip \
    openjdk-17-jdk-headless \
    python3 python3-pip python3-venv

if $with_emulator; then
    sudo DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
        qemu-kvm libvirt-daemon-system libgl1 libpulse0
    sudo usermod -aG kvm "${USER:?Current user is not available}"
fi

runner_home="${HOME:?Home directory is not available}"
android_sdk_root="${ANDROID_SDK_ROOT:-${runner_home}/Android/Sdk}"
cmdline_tools_dir="${android_sdk_root}/cmdline-tools/latest"

if [[ ! -x "${cmdline_tools_dir}/bin/sdkmanager" ]]; then
    temp_dir="$(mktemp -d)"
    trap 'rm -rf -- "${temp_dir}"' EXIT
    archive="${temp_dir}/commandlinetools.zip"
    extract_dir="${temp_dir}/extract"

    echo "Downloading verified Android command-line tools..."
    curl --fail --location --retry 3 \
        "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_ID}_latest.zip" \
        --output "${archive}"
    printf '%s  %s\n' "${CMDLINE_TOOLS_SHA256}" "${archive}" | sha256sum --check --status

    mkdir -p "${extract_dir}" "${android_sdk_root}/cmdline-tools"
    unzip -q "${archive}" -d "${extract_dir}"
    rm -rf -- "${cmdline_tools_dir}"
    mv "${extract_dir}/cmdline-tools" "${cmdline_tools_dir}"
fi

sdkmanager="${cmdline_tools_dir}/bin/sdkmanager"
yes | "${sdkmanager}" --sdk_root="${android_sdk_root}" --licenses >/dev/null || true

packages=(
    "platform-tools"
    "${SDK_PLATFORM}"
    "${BUILD_TOOLS}"
)

if $with_emulator; then
    packages+=("emulator" "${EMULATOR_IMAGE}")
fi

"${sdkmanager}" --sdk_root="${android_sdk_root}" "${packages[@]}"

java_home="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"

echo
echo "Setup completed. Configure the GitHub runner service with:"
echo "JAVA_HOME=${java_home}"
echo "ANDROID_SDK_ROOT=${android_sdk_root}"
echo "ANDROID_HOME=${android_sdk_root}"
if $with_emulator; then
    echo "Log out and back in (or restart the runner host) so kvm group membership takes effect."
fi

