#!/usr/bin/env bash
# Runs inside reactivecircus/android-emulator-runner (emulator is up).
# Usage: emulator-run.sh <api-level>
# Runs the instrumented tests, then always dumps a screenshot and logcat,
# and exits with the Gradle exit code. Dumps never fail the script.
set +e
api="${1:?api level required}"

./gradlew connectedDebugAndroidTest --stacktrace
status=$?

adb exec-out screencap -p > "emulator-api${api}.png" || true
adb logcat -d > "logcat-api${api}.txt" || true
grep -E "LivePlaybackTest|MediaDrm|Widevine" "logcat-api${api}.txt" | tail -40 || true

exit "${status}"
