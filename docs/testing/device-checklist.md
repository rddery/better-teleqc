# Device checklist (real Fire TV)

Run before every release on at least one Fire OS 7 and one Fire OS 8 device.
Record model, Fire OS version (`tv.sh info`), app version and result in the
release notes. Attach screenshots (`tv.sh shot`) for any failure.

## Phase 2 — playback lab (go / no-go)

Debug build only. Install the `debug-apk` artifact from the latest CI run (or `./gradlew :app:assembleDebug`),
open the app, press **OK** on **Labo de lecture**, then try each line. Test from **Québec** (VOD is
geo-blocked outside Canada). Note the device model and Fire OS version
(*Settings → My Fire TV → About*).

**2026-12-09: GO.** CI debug APK installed, navigation and playback work for every line. Seek, captions,
ad visibility and the resume/Wi-Fi checks below were not reported yet and are re-checked in Phase 5.

| Line | Expect | Result |
|---|---|---|
| Télé-Québec en direct | Video within ~5 s, sound, no error; play/pause key works | Plays (2026-12-09) |
| Télé-Québec jeunesse en direct | Same | Plays (2026-12-09) |
| Épique · S1 Épisode 1 | Pre-roll ad (SSAI) then the episode; seek works; captions offered in the controls (CC) | Plays (2026-12-09) |
| Épique · S1 Épisode 1 (diagnostic) | Same episode without the ad configuration (to tell an SSAI problem from a playback problem) | Plays (2026-12-09) |
| Le prince des marées (film) | Film plays with ads | Plays (2026-12-09) |

Also check: Home button then back into the app resumes (VOD at the same position, live at the live edge);
**Back** leaves the player; with Wi-Fi off, an error message with *Réessayer* appears and recovers.

If something fails, capture logs while reproducing (computer on the same network):
```bash
.claude/skills/firetv-build-test/scripts/tv.sh connect <fire-tv-ip>
.claude/skills/firetv-build-test/scripts/tv.sh log > playback.log
```
and note the message shown on screen (it includes the error code).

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

## Playback (VOD) — Phase 5 player
Open an episode from Accueil or a details page (not the Labo). Note the device model and Fire OS version.

Controls and keys
- [ ] Episode starts in < 3 s on good Wi-Fi; the title overlay shows the show and "S1 Épisode 1"
- [ ] Controls hide after 5 s of no key while playing; any D-pad key brings them back on play/pause
- [ ] Remote play/pause key pauses and resumes, with or without the controls on screen
- [ ] Rewind / fast-forward keys jump 10 s; with the controls hidden, ◀ / ▶ also jump 10 s
- [ ] Holding ◀ / ▶ on the progress bar scrubs, faster after 1.5 s and 3 s; the time bubble follows; OK or release seeks
- [ ] Ad breaks (SSAI episodes) show as markers on the progress bar; during an ad seeking is off and "Publicité" shows
- [ ] Back during an ad asks "Quitter pendant la publicité ?"; *Continuer à regarder* keeps playing, *Quitter* leaves
- [ ] Back with the controls up hides them; Back again leaves the player and focus returns to the card / Play button

Tracks (Menu key ☰, or the tracks button)
- [ ] Sous-titres: Désactivés / Français; captions follow Fire OS caption style (Settings → Accessibility → Captions)
- [ ] Audio: Vidéodescription is listed when the episode offers it and switches without restarting
- [ ] Qualité: Automatique / 720p maximum / 480p maximum; 480p visibly drops resolution
- [ ] The choice is remembered: Réglages → Lecture shows it, and the next episode starts with it

Resume, Up Next, background
- [ ] Leave mid-episode, reopen: "Reprendre" starts ~5 s before where you left; Continuer à regarder lists it
- [ ] Watch to ≥ 95 % (or the last 2 min): the episode counts as watched (no resume, progress bar full)
- [ ] The Up Next card appears 30 s before the end (or at the credits mark); it counts down 10 s and plays the next
      episode; *Regarder maintenant* plays it at once; *Annuler* dismisses it and the player closes at the end
- [ ] Réglages → Lecture → Lecture automatique off: the card shows without a countdown
- [ ] Home button mid-episode, then back to the app: playback resumes at the same position; the screen never
      sleeps while playing; another app's audio (e.g. Alexa) pauses or ducks us
- [ ] Alexa "pause" / "resume" and the remote media keys work (MediaSession)

Errors
- [ ] Wi-Fi off mid-playback → "Problème de connexion…" + Réessayer; Wi-Fi on + Réessayer resumes near the same spot
- [ ] An expired or not-yet-available episode shows "Cette vidéo n'est pas offerte en ce moment." If it shows
      "La vidéo n'a pas pu être lue (CODE)" instead, write down CODE: the not-available Brightcove codes are guesses
      (core/player `PlaybackError.NotAvailable`)
- [ ] Geo-blocked (VPN outside Canada) shows "Cette vidéo est offerte seulement au Canada.", not a stack trace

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
