# Device checklist (real Fire TV)

Run before every release on at least one Fire OS 7 and one Fire OS 8 device.
Record model, Fire OS version (`tv.sh info`), app version and result in the
release notes. Attach screenshots (`tv.sh shot`) for any failure.

## Install and launch
- [ ] `tv.sh install` (or `adb install -r`) over an older version keeps progress and favourites
- [ ] In-app update check finds a newer GitHub Release, downloads it and hands it to the installer (sideload only, no store)
- [ ] App appears in *Your Apps & Channels* with the banner, not a stretched icon
- [ ] Cold start to interactive home < 2 s (4K stick), < 4 s (Fire TV Stick Lite)
- [ ] No touch-only UI anywhere; every element reachable with the D-pad

## Navigation (remote only)
- [ ] Initial focus visible on every screen
- [ ] Focus never lost or trapped at rail/grid edges
- [ ] Back from details/player returns focus to the card that opened it
- [ ] Back on Home asks to exit (or exits) consistently
- [ ] Menu key opens the expected options (player tracks, card actions)
- [ ] Long rails scroll smoothly (no visible jank) with key repeat held

## Playback (VOD)
- [ ] Episode starts in < 3 s on good Wi-Fi; pre-roll ads play and can't be skipped
- [ ] Play/pause, rewind, fast-forward keys work; hold-to-scrub works
- [ ] Subtitles on/off; styling follows system caption settings
- [ ] Described video / alternate audio selectable when offered
- [ ] Resume from the saved position after leaving mid-episode
- [ ] Up Next appears at credits; autoplay to next episode works and can be cancelled
- [ ] Unplug network mid-playback → clear error + retry recovers
- [ ] Geo/availability errors show a readable message (not a stack trace)

## Live TV
- [ ] Télé-Québec and Jeunesse channels play
- [ ] Now/next correct; changes at program boundaries without restart
- [ ] Guide overlay opens/closes; selecting a past program with VOD opens its details

## Accessibility
- [ ] VoiceView reads every focusable (title + type + state)
- [ ] Text readable from 3 m at 720p output

## Stability
- [ ] 2 h continuous playback without crash or memory growth (`adb shell dumpsys meminfo <pkg>`)
- [ ] Home button → back into the app restores state
- [ ] Fire TV Stick Lite (1 GB RAM, low-memory reference): browse all main screens without being killed
