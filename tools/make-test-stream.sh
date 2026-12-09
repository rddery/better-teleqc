#!/usr/bin/env bash
# Regenerates the clear (no DRM) DASH test stream used by the instrumented playback tests.
# Output: core/testing/src/main/assets/teststream/ (14 s, 2 video sizes, 2 French audio tracks, French WebVTT).
# The audio-description role is added to the second audio adaptation set afterwards (ffmpeg cannot write it).
set -euo pipefail
out="$(cd "$(dirname "$0")/.." && pwd)/core/testing/src/main/assets/teststream"
rm -rf "$out"
mkdir -p "$out"
cd "$out"

# Sidecar captions: one cue every 2 s.
{
  echo "WEBVTT"
  echo
  for i in 1 2 3 4 5 6 7; do
    s=$(( (i - 1) * 2 ))
    printf '%d\n00:00:%02d.000 --> 00:00:%02d.800\nSous-titre %d\n\n' "$i" "$s" "$s" "$i"
  done
} > subtitles-fr.vtt

ffmpeg -hide_banner -loglevel error -y \
  -f lavfi -i "testsrc2=size=1280x720:rate=24:duration=14" \
  -f lavfi -i "sine=frequency=440:sample_rate=32000:duration=14" \
  -f lavfi -i "sine=frequency=880:sample_rate=32000:duration=14" \
  -map 0:v -map 0:v -map 1:a -map 2:a \
  -c:v libx264 -profile:v main -preset veryslow -pix_fmt yuv420p -g 48 -keyint_min 48 -sc_threshold 0 \
  -c:a aac -b:a 24k -ac 1 \
  -b:v:0 120k -maxrate:v:0 150k -bufsize:v:0 300k -s:v:0 640x360 \
  -b:v:1 350k -maxrate:v:1 450k -bufsize:v:1 900k -s:v:1 1280x720 \
  -metadata:s:a:0 language=fra -metadata:s:a:1 language=fra \
  -f dash -seg_duration 2 -use_template 1 -use_timeline 1 -streaming 0 \
  -init_seg_name 'init-$RepresentationID$.m4s' -media_seg_name 'chunk-$RepresentationID$-$Number%05d$.m4s' \
  -adaptation_sets "id=0,streams=0,1 id=1,streams=2 id=2,streams=3" \
  manifest.mpd

# Mark the second audio adaptation set as audio description ("Vidéodescription").
python3 - <<'PY'
import pathlib
mpd = pathlib.Path("manifest.mpd")
text = mpd.read_text()
marker = '<AdaptationSet id="2"'
start = text.index(marker)
end = text.index(">", start) + 1
extra = (
    '\n\t\t\t<Role schemeIdUri="urn:mpeg:dash:role:2011" value="description" />'
    '\n\t\t\t<Accessibility schemeIdUri="urn:tva:metadata:cs:AudioPurposeCS:2007" value="1" />'
)
mpd.write_text(text[:end] + extra + text[end:])
PY
