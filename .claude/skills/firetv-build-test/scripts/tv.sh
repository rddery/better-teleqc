#!/usr/bin/env bash
# Drive an Android TV emulator or a real Fire TV over adb.
#
#   tv.sh connect <ip>[:5555]        # real Fire TV (Settings > My Fire TV > Developer options > ADB debugging)
#   tv.sh install [apk]              # default: newest app/build/outputs/apk/debug/*.apk
#   tv.sh launch                     # start the app's launcher activity
#   tv.sh keys up down down ok back  # D-pad / remote keys, in order (0.4 s apart)
#   tv.sh shot [file.png]            # screenshot to file (default: screenshots/<timestamp>.png)
#   tv.sh log                        # logcat for the app's process only
#   tv.sh info                       # model, Fire OS / Android version, resolution, density
#
# Env: PKG (default ca.betterteleqc.tv.debug), ANDROID_SERIAL to pick a device.
set -euo pipefail

PKG="${PKG:-ca.betterteleqc.tv.debug}"
ADB="${ADB:-adb}"

keycode() {
  case "$1" in
    up) echo 19 ;; down) echo 20 ;; left) echo 21 ;; right) echo 22 ;;
    ok|center|select) echo 23 ;; back) echo 4 ;; home) echo 3 ;; menu) echo 82 ;;
    play|pause|playpause) echo 85 ;; rew|rewind) echo 89 ;; ff|fastforward) echo 90 ;;
    search) echo 84 ;; [0-9]*) echo "$1" ;;
    *) echo "unknown key: $1" >&2; exit 2 ;;
  esac
}

cmd="${1:-help}"; shift || true
case "$cmd" in
  connect)
    target="$1"; [[ "$target" == *:* ]] || target="$target:5555"
    "$ADB" connect "$target"; "$ADB" devices -l ;;
  install)
    apk="${1:-$(ls -t app/build/outputs/apk/debug/*.apk 2>/dev/null | head -1)}"
    [[ -n "$apk" ]] || { echo "no APK — run ./gradlew :app:assembleDebug" >&2; exit 1; }
    "$ADB" install -r -t "$apk" ;;
  launch)
    "$ADB" shell monkey -p "$PKG" -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1 \
      || "$ADB" shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 ;;
  keys)
    codes=(); for k in "$@"; do codes+=("$(keycode "$k")") || exit 2; done   # validate all first
    for c in "${codes[@]}"; do "$ADB" shell input keyevent "$c"; sleep 0.4; done ;;
  shot)
    out="${1:-screenshots/$(date +%Y%m%d-%H%M%S).png}"; mkdir -p "$(dirname "$out")"
    "$ADB" exec-out screencap -p > "$out"; echo "$out" ;;
  log)
    pid="$("$ADB" shell pidof "$PKG" || true)"
    [[ -n "$pid" ]] || { echo "$PKG is not running" >&2; exit 1; }
    "$ADB" logcat --pid="$pid" ;;
  info)
    for p in ro.product.model ro.build.version.release ro.build.version.sdk ro.build.version.name ro.product.cpu.abilist; do
      printf '%-28s %s\n' "$p" "$("$ADB" shell getprop "$p" | tr -d '\r')"
    done
    "$ADB" shell wm size; "$ADB" shell wm density ;;
  *)
    sed -n '2,11p' "$0" ;;
esac
