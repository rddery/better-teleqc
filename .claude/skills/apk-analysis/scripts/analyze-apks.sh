#!/usr/bin/env bash
# Re-analyse a new version of the official Télé-Québec Android app.
#
#   bash .claude/skills/apk-analysis/scripts/analyze-apks.sh <file.apks|file.apk|file.xapk> <empty-work-dir> [--decompile]
#
# Steps: unpack split bundle -> identify stack -> read Applicaster properties ->
# extract Zapp config URLs from the Hermes bundle -> summarise remote config with
# tools/zapp_config.py -> (optional) decompile Hermes with hermes-dec.
# The input is untrusted: everything is unpacked into the work dir, nothing in it
# is executed, and Python runs with -I.
set -euo pipefail

IN="${1:?usage: analyze-apks.sh <bundle> <work-dir> [--decompile]}"
WORK="${2:?work dir required}"
DECOMPILE="${3:-}"
REPO="$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"

mkdir -p "$WORK"
[[ -z "$(ls -A "$WORK")" ]] || { echo "work dir must be empty: $WORK" >&2; exit 1; }
mkdir -p "$WORK/bundle" "$WORK/base" "$WORK/report"

case "$IN" in
  *.apks|*.xapk) unzip -q "$IN" -d "$WORK/bundle" ;;
  *.apk)         cp "$IN" "$WORK/bundle/base.apk" ;;
  *) echo "unsupported input: $IN" >&2; exit 1 ;;
esac
echo ">> bundle:"; ls -la "$WORK/bundle"
unzip -q -o "$WORK/bundle/base.apk" -d "$WORK/base"

R="$WORK/report/summary.txt"
{
  echo "# APK analysis of $(basename "$IN")"
  echo
  echo "## Manifest strings (version, package, TV features)"
  python3 -I - "$WORK/base/AndroidManifest.xml" <<'EOF'
import re, sys
b = open(sys.argv[1], 'rb').read()
strs = {m.group(0).decode('utf-16le') for m in re.finditer(rb'(?:[\x20-\x7e]\x00){3,}', b)}
for s in sorted(strs):
    if re.search(r'^\d+\.\d+(\.\d+)?$|leanback|touchscreen|fire_tv|^tv\.|scheme|oauth', s, re.I):
        print('  ', s)
EOF
  echo
  echo "## Stack"
  [[ -f "$WORK/base/assets/main.hbc" ]] && python3 -I -c "import struct,sys;b=open(sys.argv[1],'rb').read(12);print('  React Native + Hermes bytecode v%d (assets/main.hbc)'%struct.unpack('<I',b[8:12])[0])" "$WORK/base/assets/main.hbc"
  [[ -f "$WORK/base/assets/index.android.bundle" ]] && echo "  React Native, plain JS bundle (assets/index.android.bundle)"
  ls "$WORK/base"/classes*.dex | sed 's/^/  dex: /'
  echo
  echo "## Applicaster properties"
  sed 's/^/  /' "$WORK/base/assets/applicaster.properties" 2>/dev/null | grep -v '=$' || echo "  (none — not an Applicaster app any more?)"
  echo
  echo "## Zapp / API URLs in the JS bundle"
  for f in "$WORK/base/assets/main.hbc" "$WORK/base/assets/index.android.bundle"; do
    [[ -f "$f" ]] || continue
    # Hermes packs strings back to back, so cut each URL at the first ".json"
    # (or at a non-URL byte) instead of trusting string boundaries.
    python3 -I - "$f" <<'EOF'
import re, sys
b = open(sys.argv[1], 'rb').read()
pat = rb'https://[A-Za-z0-9.-]*(?:applicaster\.com/zapp/accounts|pc-cms\.tele\.quebec|telequebec\.tv)[A-Za-z0-9._~/?=&%{}-]*?(?:\.json|(?=[^A-Za-z0-9._~/?=&%{}-]))'
for u in sorted({m.group(0).decode() for m in re.finditer(pat, b)}):
    print('  ', u)
EOF
  done
} | tee "$R"

version="$(grep -oE '/google_play/[0-9.]+/' "$R" | head -1 | tr -d / | sed 's/google_play//')"
if [[ -n "$version" ]]; then
  echo ">> remote Zapp config for $version"
  python3 -I "$REPO/tools/zapp_config.py" --version "$version" --out "$WORK/report/zapp-$version" > "$WORK/report/zapp-summary-$version.md"
  echo "   -> $WORK/report/zapp-summary-$version.md"
  if [[ -f "$REPO/docs/api/zapp/summary-$version.md" ]]; then
    echo "   (already documented)"
  else
    latest="$(ls "$REPO"/docs/api/zapp/summary-*.md | sort -V | tail -1)"
    echo ">> diff against $(basename "$latest"):"
    diff <(sort "$latest") <(sort "$WORK/report/zapp-summary-$version.md") || true
  fi
fi

if [[ "$DECOMPILE" == "--decompile" && -f "$WORK/base/assets/main.hbc" ]]; then
  venv="${TQ_HERMES_VENV:-/tmp/hermes-dec-venv}"
  [[ -x "$venv/bin/hbc-decompiler" ]] || { python3 -m venv "$venv" && "$venv/bin/pip" install -q hermes-dec; }
  echo ">> decompiling Hermes (~2 min, ~45 MB output)"
  "$venv/bin/hbc-decompiler" "$WORK/base/assets/main.hbc" "$WORK/report/main.decompiled.js" > "$WORK/report/decompile.log" 2>&1
  echo "   -> $WORK/report/main.decompiled.js"
fi
