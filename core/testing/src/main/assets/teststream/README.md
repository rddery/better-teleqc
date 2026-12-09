# Local test stream

Clear (no DRM) DASH VOD, 14 s: `testsrc2` video at 640x360 and 1280x720 (H.264 main, 2 s segments, 24 fps), two
French audio tracks (440 Hz and 880 Hz sine; the second one is marked as audio description with
`Role description` + `Accessibility AudioPurposeCS:2007 value=1`), and a sidecar French WebVTT (`subtitles-fr.vtt`,
one cue every 2 s).

Regenerate with `tools/make-test-stream.sh` (needs ffmpeg with libx264 and python3). The ffmpeg command is in that
script; its last step inserts the Role/Accessibility elements into the second audio AdaptationSet of `manifest.mpd`.
