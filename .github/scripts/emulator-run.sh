#!/usr/bin/env bash
# Runs inside reactivecircus/android-emulator-runner (emulator is up).
# Usage: emulator-run.sh <api-level>
# Runs the instrumented tests, then always dumps a screenshot and logcat,
# and exits with the Gradle exit code. Dumps never fail the script.
set +e
api="${1:?api level required}"

# The AVD boots from a cached snapshot and resumes with the snapshot's clock (a day or more behind), so TLS
# certificates issued since then fail with "Chain validation failed". Set the guest clock from the runner's.
sync_clock() {
  adb root >/dev/null 2>&1 || true
  adb wait-for-device
  local now
  now="$(date -u +%m%d%H%M%Y.%S)"
  adb shell date -u "${now}" >/dev/null 2>&1 || adb shell su 0 date -u "${now}" >/dev/null 2>&1 || true
  local host guest
  host="$(date -u +%s)"
  guest="$(adb shell date -u +%s | tr -d '\r')"
  echo "Clock: runner $(date -u -d "@${host}" +%FT%TZ), emulator $(date -u -d "@${guest:-0}" +%FT%TZ)"
  if [ -z "${guest}" ] || [ $(( host > guest ? host - guest : guest - host )) -gt 300 ]; then
    echo "::warning::Emulator clock is still off by more than 5 minutes; TLS to real hosts may fail."
  fi
}
sync_clock

./gradlew connectedDebugAndroidTest --stacktrace
status=$?

adb exec-out screencap -p > "emulator-api${api}.png" || true
adb logcat -d > "logcat-api${api}.txt" || true
grep -E "LivePlaybackTest|MediaDrm|Widevine" "logcat-api${api}.txt" | tail -40 || true

exit "${status}"
