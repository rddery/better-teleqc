#!/usr/bin/env bash
# Install a headless Android SDK (no emulator) for building / unit-testing the
# Fire TV app inside a Claude Code cloud container (or any Linux box).
#
#   bash .claude/skills/android-sdk-setup/scripts/setup-android-sdk.sh [--with-emulator API]
#
# Idempotent: re-running only installs what is missing. Prints the env vars to
# export at the end. Override the location with ANDROID_HOME.
set -euo pipefail

ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
PLATFORM="${TQ_PLATFORM:-platforms;android-37.2}"
BUILD_TOOLS="${TQ_BUILD_TOOLS:-build-tools;37.0.0}"
REPO_XML="https://dl.google.com/android/repository/repository2-3.xml"
EMULATOR_API=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --with-emulator) EMULATOR_API="$2"; shift 2 ;;
    *) echo "unknown arg: $1" >&2; exit 2 ;;
  esac
done

mkdir -p "$ANDROID_HOME/cmdline-tools"
SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"

if [[ ! -x "$SDKMANAGER" ]]; then
  # Resolve the current "cmdline-tools;latest" archive from Google's repository index
  # instead of hard-coding a build number that goes stale.
  zip_name="$(curl -fsSL "$REPO_XML" | python3 -I -c '
import sys, xml.etree.ElementTree as ET
root = ET.fromstring(sys.stdin.read())
for p in root.iter("remotePackage"):
    if p.get("path") == "cmdline-tools;latest":
        for a in p.iter("archive"):
            os_ = a.find("host-os")
            if os_ is not None and os_.text == "linux":
                print(a.find("complete/url").text); break
')"
  [[ -n "$zip_name" ]] || { echo "could not resolve cmdline-tools archive" >&2; exit 1; }
  tmp="$(mktemp -d)"
  echo ">> downloading $zip_name"
  curl -fsSL -o "$tmp/cmdline-tools.zip" "https://dl.google.com/android/repository/$zip_name"
  unzip -q "$tmp/cmdline-tools.zip" -d "$tmp"
  rm -rf "$ANDROID_HOME/cmdline-tools/latest"
  mv "$tmp/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
  rm -rf "$tmp"
fi

export ANDROID_HOME ANDROID_SDK_ROOT="$ANDROID_HOME"
yes | "$SDKMANAGER" --licenses >/dev/null 2>&1 || true

packages=("platform-tools" "$PLATFORM" "$BUILD_TOOLS")
if [[ -n "$EMULATOR_API" ]]; then
  # Only useful where /dev/kvm exists (CI runners, a workstation) — not in the cloud container.
  packages+=("emulator" "system-images;android-${EMULATOR_API};android-tv;x86")
fi
echo ">> sdkmanager ${packages[*]}"
"$SDKMANAGER" --install "${packages[@]}" >/dev/null

cat <<EOF

Android SDK ready in $ANDROID_HOME
Add to your shell (or each Bash call):
  export ANDROID_HOME=$ANDROID_HOME
  export PATH=\$ANDROID_HOME/cmdline-tools/latest/bin:\$ANDROID_HOME/platform-tools:\$PATH
Gradle also reads sdk.dir from local.properties:
  echo "sdk.dir=$ANDROID_HOME" > local.properties
EOF
"$SDKMANAGER" --list_installed 2>/dev/null | sed -n '1,20p'
