# better-teleqc — project plan

A native Fire TV app for Télé-Québec content: fast, built for the remote, with
live TV, a TV guide and resume. Written 2026-12-08 after analysing the official
Android app 4.0.9 and telequebec.tv (see `docs/api/ENDPOINTS.md`).

Contents:
1. Goals and scope
2. Key decisions
3. Architecture
4. Phases and tasks
5. Test plan
6. Emulators, simulators and devices
7. Build, CI and release
8. Claude Code skills
9. Risks
10. Decisions log

---

## 1. Goals and scope

**Why "better"**: the official app (`tv.telequebec`) is phone/tablet only. Its
manifest declares no `android.software.leanback`, so there is no proper Fire TV
experience. It is also a generic Applicaster React Native shell with a heavy
startup.

**Must have (v1.0)**
- Home, Browse (*Parcourir*), sections (incl. *Jeunesse*), series → seasons → episodes, movies, search.
- VOD playback: resume, next-episode autoplay, subtitles, described video / audio tracks where available.
- Live channels (Télé-Québec, Jeunesse) with a now/next guide.
- No login, no account: continue watching and favourites are kept locally (Room) and shown as app-owned rails at the top of Home; the CMS login-only blocks are skipped.
- Fully D-pad driven, French (fr-CA) UI, readable from 3 m, starts in under 2 s on a Fire TV Stick 4K.
- Server-side ads are kept as delivered. The app is a better client, not an ad blocker.

**Should have (v1.x)**: seek thumbnails; deep links; in-app update check (the
update check is already planned for Phase 9).

**Won't do**: sign-in, server sync and profiles (decision 2026-12-08), Amazon Appstore distribution, Vega OS devices (Fire TV Stick 4K Select / HD run Vega, which cannot
run Android apps), downloads/offline, phone/tablet layouts, Chromecast sender.

## 2. Key decisions (recommended; alternatives noted)

| Topic | Decision | Why / alternative |
|---|---|---|
| Platform | **Fire OS (Android)** native app | Fire OS 7, 8 and 14 (API 28+) are supported. Vega would need a separate React Native for Vega app (possible later). |
| Language / UI | **Kotlin + Jetpack Compose for TV** (`androidx.tv:tv-material` 1.1.0, stable May 2026) | Leanback is legacy. React Native would repeat the official app's weight. |
| Player | **Media3 ExoPlayer** + **Brightcove Playback API** called directly (account `6150020952001`, policy key from Zapp config) | Smaller and fully controllable. Fallback: Brightcove Android SDK (ExoPlayer-based, `repo.brightcove.com` reachable) if SSAI/DRM needs its plumbing. |
| Ads | Media3 IMA extension for client-side IMA. Brightcove SSAI streams play as-is. | Matches the official app (`enable_ima: true`). |
| API | **`applicaster/v1/tv/`** feeds if they answer for our `platform`, else `applicaster/v1/mobile/`. Web GraphQL as a third option. | REST feeds are what the official app uses and are page-shaped already. Decided in Phase 1. |
| Networking | OkHttp + Retrofit + kotlinx.serialization (`ignoreUnknownKeys`) | Mature on Android. One interceptor owns the `platform` / `languageLocale` / token headers. |
| DI / images / storage | Hilt · Coil 3 · DataStore (settings) + Room (local progress, favourites, EPG cache) | Standard, testable. |
| SDK levels | `minSdk 28` (Fire OS 7), `targetSdk 35`, `compileSdk 37.2` (AndroidX requires 37.1+) | Decided 2026-12-08. Fire OS 6 / API 25 dropped. Fire TV Stick Lite (Fire OS 7, 1 GB RAM) is the low-memory reference device. |
| ABI | Pure Kotlin, so one universal APK | Most Fire sticks run 32-bit userspace; avoid native libs. |
| Package id | `ca.betterteleqc.tv` (`.debug` suffix for debug) | Must not look official (open decision, assumed OK; see §10). |
| Distribution | **Sideload only**: signed APK on GitHub Releases + in-app update check; install via adb or the *Downloader* app | Decided 2026-12-08. No Amazon Appstore. |
| Accounts | **None.** No Auth0 sign-in, no server sync, no profiles | Decided 2026-12-08. Auth stays documented in `docs/api/ENDPOINTS.md` §3 as reference only. |
| Toolchain (verified 2026-12-08) | AGP 9.5.3, Gradle 9.9.3 (wrapper), Kotlin 2.5.0, KSP 2.3.15, Compose BOM 2026.12.00, `tv-material` 1.1.0, Media3 1.11.1, Hilt 2.61, Robolectric 4.18.1, Roborazzi 1.81.0, JDK 21 | Pinned in `gradle/libs.versions.toml` and the wrapper. |

## 3. Architecture

```
app/                      Application, MainActivity, NavHost, Hilt setup, updater
build-logic/              Gradle convention plugins (android-library, compose, hilt, test)
core/model/               Pure Kotlin domain: Page, Rail, Card, Series, Season, Episode, Channel, Program, Playable
core/network/             Retrofit APIs: ApplicasterApi, BrightcovePlaybackApi; DTOs; header interceptor
core/data/                Repositories (FeedRepository, CatalogRepository, LiveRepository, ProgressRepository, FavoritesRepository), Room, DataStore
core/designsystem/        TV theme (GuillonTQc + fallback fonts), cards, rails, focus indication, skeletons, error views
core/player/              Media3 setup, Brightcove source resolver, IMA, track selection, resume, playback state
core/testing/             Fixtures loader, fakes, MainDispatcherRule, Compose TV test helpers
feature/home/             Home + promo banner + rails
feature/browse/           Parcourir, sections, showcases, collections, grids
feature/details/          Series/movie details, seasons tabs, episode list, recommendations
feature/search/           On-screen keyboard search, results
feature/player/           Player screen: controls, seek, up-next, tracks
feature/live/             Live channels, guide (now/next, day grid)
feature/settings/         About, licences, update check, playback prefs (default subtitles, quality cap)
benchmark/                Macrobenchmark + baseline profile generator (deferred to Phase 8)
```

Data flow: Feed JSON → DTO → mapper → `core/model` → `StateFlow<UiState>` in the
ViewModel → Compose. Screens never see DTOs, so if the API changes, only
`core/network` mappers change.

Navigation (Compose Navigation, type-safe routes): `Home`, `Browse`,
`Section(slug)`, `Collection(slug)`, `Details(rootProductSlug)`,
`Player(playableId, startMs)`, `Live(channelSlug)`, `Search`, `Settings`. Back
always returns focus to the card that opened the screen (saved focus keys).

Endpoint mapping (from `docs/api/zapp/summary-4.0.9.md`):

| Screen | Feed |
|---|---|
| Home | `pages/home`, `pages/home/promotional-banner` |
| Browse | `pages/parcourir` |
| Section / Jeunesse | `pages/showcase?slug=`, `/banner`, `/product-sets` |
| Collection / grid | `pages/product-sets?slug=`, `pages/product-set/grid?slug=` |
| Details | `pages/product/{banner,informations,recommendations}?rootProductSlug=`, `product/seasons`, `pages/product/seasons/{n}/episodes` |
| Live | `schedule/telequebec`, `schedule/jeunesse` + Brightcove live media |
| Search | `search?q=` |

## 4. Phases and tasks

Sizes: S ≈ one session, M ≈ 2–3 sessions, L ≈ a week of sessions.
**Exit criteria** gate the next phase.

### Phase 0 — Bootstrap (M) — **in progress** (started 2026-12-08)
- [x] API reverse engineering, docs, `tools/zapp_config.py`, `tools/capture_fixtures.py`, project skills
- [x] Gradle skeleton: version catalog, `build-logic` conventions, modules above except `benchmark/` (deferred to Phase 8), versions per §2 (AGP 9.5.3, Gradle 9.9.3, Kotlin 2.5.0), JDK 21 toolchain; `settings.gradle.kts` uses Google's Maven Central mirror first (§9)
- [x] Fire TV manifest: `LEANBACK_LAUNCHER`, `android:banner` (320×180), `uses-feature leanback required=false`, `touchscreen required=false`; `minSdk 28`
- [x] Static analysis: Android Lint (`abortOnError`, Slack compose-lint 1.6.1), detekt 2.0.0-alpha.7, ktlint; `.editorconfig`
- [x] Test infrastructure: JUnit 4, kotlinx-coroutines-test, Turbine, Robolectric (TV qualifiers, D-pad helpers), Roborazzi goldens in `src/test/screenshots`, Compose UI test (v2 rules); `core/testing`. MockWebServer moves to Phase 3 with `core/network`
- [x] CI: `ci.yml` (runs `./gradlew ciCheck`, uploads APK artifact) and `emulator.yml` (matrix, §6), with Gradle cache; `ciCheck` = assemble debug + unit/Robolectric tests + Roborazzi verify + lint + ktlint + detekt
- [x] `docs/testing/device-checklist.md`
- [x] README with sideload instructions
- [x] Release build: R8 + shrinkResources, unsigned APK 1.6 MB without `TQ_*` signing env vars
- [x] Verify `emulator.yml` on GitHub (manual run on `main`, 2026-12-08: API 28/30/34 images all boot and run instrumented tests)
- [ ] Add the `TQ_KEYSTORE_*` release secrets

Exit: `./gradlew ciCheck` is green in the container and CI; a "hello TV" screen runs on the CI emulator and shows a screenshot artifact.

### Phase 1 — API contract (S) — done 2026-12-08
- [x] Capture fixtures with `tools/capture_fixtures.py` for `mobile` and `tv` flavours and `platform` = `android`, `amazon`, `android_tv`, `amazon_fire_tv`
- [x] Decide flavour/platform: **`/v1/tv/` + `platform: amazon`**; `platform` is ignored by the server, `signedDeviceInfoToken` not required (ENDPOINTS.md §1.1)
- [x] Document the real feed shape (pages → blocks → entries, types, navigation keys, images, product types, no pagination); fixtures trimmed (`--max-entries 4 --sample-blocks`) and committed under `core/network/src/test/resources/fixtures/applicaster/`
- [x] Brightcove (`tools/brightcove_probe.py`): VOD geo-blocked outside Canada (`403 CLIENT_GEO`); live plays anonymously, DASH + Widevine, no token; `ad_config_id` breaks live (ENDPOINTS.md §2.1)
- [x] Live DASH manifest committed and parsed by Media3 in a contract test (`core/player` `LiveManifestContractTest`: Widevine on every track, 720p max)

Exit met: every route captured (200, except the documented 500 for movie episodes); ENDPOINTS.md §7 rewritten with what is still open (VOD from Canada, described-video track, play-next/trailer mapping).

Consequences for later phases:
- Phase 2: live is testable from anywhere (DASH + Widevine); VOD needs a device in Canada. Never send `ad_config_id` for live.
- Phase 3: pages need a two-step load (page → blocks, parallel, ordered); branch on `product_type` (`MOVIE` has no seasons); non-JSON 500 bodies are errors; hide empty personal blocks.
- Phase 4+: map `preset_name` to rail styles; use the image proxy for exact TV sizes.

### Phase 2 — Playback spike (M) — **go / no-go** — ✅ GO (device test passed 2026-12-09)
Highest-risk item, so do it before building screens.
- [x] `core/player`: Brightcove Playback API (`BrightcovePlaybackResolver`) → `SourceSelector` (clear DASH/HLS > DASH+Widevine > HLS+Widevine > MP4; https only) → Media3 `MediaItem` with Widevine license and sidecar WebVTT captions; typed errors (geo, not found, no playable source, network, server, unexpected response)
- [x] SSAI: with `ad_config_id` the selected source's `vmap` is fetched and its `bc:contenturi` (stitched session manifest) is played; ad break offsets kept for Phase 5; falls back to `src` if the VMAP can't be read. Never sent for live.
- [x] `PlayerFactory`: stock Media3, OkHttp for manifests/segments/licenses, decoder fallback, smaller buffers for the 1 GB stick (to tune), audio focus
- [x] `feature/player`: `PlayerViewModel` (player released on stop, recreated at the same position on start; live re-joins the edge on `BEHIND_LIVE_WINDOW`), `PlayerView` controls + `MediaSession` (remote media keys), French error screen with retry; debug-only **Labo de lecture**
- [x] Live plays without a token (Playback API, from the US). On-device playback: `LivePlaybackTest` (emulator CI, skipped if the image has no Widevine) and the device checklist
- [x] `LivePlaybackTest` passes end to end on the CI emulators (Google `android-tv` x86 images have **Widevine L3**): both live channels resolve, license, decode and advance ≥ 2.5 s of programme time. Live progress is measured as window start + position: `currentPosition` alone is relative to the 30 s timeshift window and drops ~6 s when the window slides one segment.
- [x] **Test on a real Fire TV in Québec** (2026-12-09): CI debug APK sideloads and installs, D-pad navigation works, and every *Labo de lecture* line plays: both live channels, Épique S1E1 with the SSAI ad configuration and without it, and the film
- [ ] Not yet confirmed on device, carried to Phase 5: seek, captions (CC), whether the SSAI ad break is visible, resume after Home, Wi-Fi-off error and retry, device model and Fire OS version, behaviour on a 1 GB Stick Lite
- [x] ~~Fallback trial: Brightcove Android SDK~~ — not needed: stock Media3 plays VOD, SSAI and live on device

Exit: a VOD episode and both live channels play on a Fire TV Stick (Fire OS 7 or 8) with captions. If not achievable, stop and re-plan (e.g. SDK route, or a WebView player as last resort).

### Phase 3 — Data layer (M) — ✅ done 2026-12-09
- [x] DTOs + mappers for every fixture; parsing tests for each fixture file (including "unknown entry type is skipped, not fatal")
- [x] `ApplicasterApi` with header interceptor; MockWebServer tests for headers, 4xx/5xx and timeouts
- [x] Repositories with in-memory + Room caching (stale-while-revalidate, 5–15 min TTL per feed type)
- [x] `ProgressRepository` (local Room), `FavoritesRepository` (local)
- [x] Image URL sizing helper (request card-size images, never originals; 1 GB RAM devices)

Exit: ≥ 80 % line coverage on `core/network` + `core/data`; all fixtures parse.
Result: Kover line coverage `core/network` 82.8 %, `core/data` 99.4 % (gated by `koverVerifyDebug` in
`ciCheck`); every fixture in both capture manifests parses and maps.

### Phase 4 — UI shell and browsing (L) — ✅ done 2026-12-09
- [x] Design system (`core/designsystem`): dark palette, typography, spacing and TV safe area; tile formats per rail
  style (landscape, large landscape, 2:3 poster, editorial, round character); focus scale + border; rail headers,
  banners, backdrop; skeleton loaders, error (retry focused), empty and stale-data views; `RemoteImage` with
  card-size URLs; `FocusMemory` + `RestoreFocus` (per back-stack entry, survives process death);
  TV scrolling that keeps the focused card, its title and the next row's header on screen (`MarginBringIntoViewSpec`)
- [x] Top navigation: Accueil · Parcourir · En direct · Jeunesse · Recherche · Réglages (`app/TeleQcApp.kt`). Tabs
  keep their state; Back goes content → tab bar → Accueil → exit; the bar is hidden on details, grids and player
- [x] Home: hero + rails, on-device "Continuer à regarder" and "Mes favoris" first, lazy rails, focus restoration
- [x] Browse, sections (`showcase`, tabbed), collections and grids (`product-set`) with paging and load-more retry
- [x] Details: hero, synopsis, metadata (year, genres, rating, described video), seasons tabs, episodes with progress
  bars, recommendations, Play / Resume / Favourite; films without seasons
- [x] Search: on-screen TV keyboard, 300 ms debounce, results grid, empty / error states
- [x] En direct: both channels with now/next (the full guide is Phase 6); Réglages: about, clear history,
  clear favourites, debug-only Labo de lecture
- [x] Robolectric focus tests + Roborazzi goldens for every screen and state (44 goldens across
  `core/designsystem` and the features); app-level navigation tests run the whole app on the captured feeds
  (`app/AppNavigationTest`, real repositories and Room, network replaced by `FixtureNetworkModule`)

Exit: every screen is navigable with the D-pad only, back stack restores focus, goldens committed, CI green on API 28/30/34.
Result: 335 JVM tests green in `ciCheck`; the instrumented `MainActivityTest` (Back → tab bar → D-pad along it)
runs on the CI emulator matrix. Still to check on a real Fire TV: browsing speed and image memory on a 1 GB stick
(Phase 8 measures it).

### Phase 5 — Player UX (M) — ✅ done in code 2026-12-09 (device checklist pending)
- [x] Custom Compose TV controls (`feature/player`): play/pause, ±10 s, hold-to-scrub (speeds up after 1.5 s / 3 s,
  time bubble), progress bar with buffered range and ad-break markers, title overlay, live badge, auto-hide after 5 s
- [x] Remote keys: play/pause/play/pause, rewind, fast-forward (also ◀ / ▶ while hidden), Back (closes picker → hides
  controls → "Quitter ?" during ads → leaves), Menu → track picker
- [x] Track picker: subtitles (incl. off), audio / described video (`ROLE_FLAG_DESCRIBES_VIDEO`), quality cap
  (auto / 720p / 480p). Choices saved to `PlaybackPreferencesRepository` (DataStore) and editable in
  Réglages → Lecture (subtitles, described video, quality, autoplay); applied when the next stream starts
- [x] Resume: saved every 10 s, on pause/stop and at the end; restarts 5 s before the saved position; ≥ 95 % or the
  last 2 min = watched. Up Next card 30 s before the end (or at the feed's play-next mark) with a 10 s countdown;
  autoplay replaces the player with the next episode (`NextEpisodeFinder`, same season then next season)
- [x] `MediaSession` on the player (Alexa / media keys), keep screen on while playing, audio focus (`PlayerFactory`);
  the engine is released on stop (Fire TV decoders) and recreated at the same position on start
- [x] Error mapping: geo-blocked, not found, not available / expired, no playable source, network, DRM, other — each
  with Réessayer. The Brightcove codes for "not available yet / expired" are guesses (`VIDEO_NOT_PLAYABLE`,
  `NOT_AVAILABLE`, `VIDEO_EXPIRED`, `SCHEDULED`); confirm on device
- [x] Tests: engine seam (`PlaybackEngine`) so the ViewModel is tested on the JVM; `ExoPlaybackEngine` against Media3
  test utils; Robolectric control/focus tests and 10 player goldens. A bundled 14 s clear DASH stream
  (`core/testing` `TestStream`: 360p + 720p, French audio + described video, French WebVTT; `tools/make-test-stream.sh`)
  drives the instrumented `LocalStreamPlaybackTest` (core/player) and `PlayerEndToEndTest` (feature/player: real
  ViewModel + ExoPlayer, remote keys through the window: pause / seek / play to the end, Menu → picker,
  saved preferences at start, stop → resume)
- [ ] Device checklist player section on a real Fire TV (`docs/testing/device-checklist.md`), including the Phase 2
  carry-overs: captions, the SSAI ad break, resume after Home, Wi-Fi-off retry, 1 GB Stick Lite

Exit: instrumented tests with a local test stream pass on the emulator; device checklist player section passes on a real Fire TV.
Result: 447 JVM tests and 55 goldens (11 for the player) green in `ciCheck`; on the CI emulator matrix
(API 28/30/34) `PlayerEndToEndTest` (4), `LocalStreamPlaybackTest` (6) and `LivePlaybackTest` (2) pass. Remaining for
the exit: the device checklist player section on a real Fire TV.

### Phase 6 — Live TV and guide (M)
- [ ] Channels row (Télé-Québec, Jeunesse) with now/next from `schedule/*`
- [ ] Live player: "live" badge, current program title, guide overlay on D-pad up
- [ ] Day guide grid (time axis, ±1 day) with links to on-demand episodes when available
- [ ] Time handling: America/Toronto, DST edges (unit-tested), refresh at program boundaries

Exit: guide correct across a DST change (unit tests) and on device for a full evening.

### Phase 7 — Account and sync — **Dropped (decision 2026-12-08)**
No login. Auth0 sign-in, server sync and profiles are out of scope. Continue watching and favourites stay local-only (Room, Phase 3). The settings screen (`feature/settings`: about, licences, update check, playback prefs) is built with Phases 4–5 and 8–9. Phase numbers are kept unchanged so references stay valid.

### Phase 8 — Quality pass (M)
- [ ] Performance: create `benchmark/` module, baseline profile, startup < 2 s on a 4K stick, scroll ≥ 55 fps, memory < 200 MB on the Fire TV Stick Lite (1 GB); image cache bounds
- [ ] Accessibility: VoiceView/TalkBack labels on every focusable, caption styling respects system settings, focus visible at 3 m, no colour-only state
- [ ] Resilience: offline screen, retry with backoff, process-death restore, low-memory trim
- [ ] Crash/ANR reporting: local log export only (no third-party trackers by default)
- [ ] fr-CA copy review; licences screen (in `feature/settings`)

### Phase 9 — Release (S)
- [ ] Release signing via env/CI secrets; R8 with keep rules for kotlinx.serialization/Retrofit; reproducible versioning from git tags
- [ ] `release.yml`: tag → build → test → sign → GitHub Release with APK + checksum + changelog
- [ ] In-app updater (the only distribution channel besides manual install): check the latest release, show changelog, download the APK, hand it to the package installer (`REQUEST_INSTALL_PACKAGES`)
- [ ] README: install via the *Downloader* app or `adb install`; supported devices list (Fire OS 7+, not Vega)

### Phase 10 — Maintenance (ongoing)
- [ ] `nightly.yml`: `tools/zapp_config.py` for the newest official version → diff against docs → open an issue on drift; opt-in live fixture smoke test
- [ ] New official APK → `apk-analysis` skill
- [ ] Renovate/Dependabot for Gradle deps; monthly dependency review

## 5. Test plan

### 5.1 Pyramid and tools

| Level | Tooling | Runs where | Gate |
|---|---|---|---|
| Unit | JUnit 4, kotlinx-coroutines-test, Turbine, Truth | container, every CI push | required |
| Fixture/contract | committed JSON fixtures + MockWebServer | container, CI | required |
| UI (JVM) | Compose UI test on Robolectric, TV qualifiers, key-event focus tests | container, CI | required |
| Screenshot | Roborazzi goldens (1920×1080 TV) | container, CI (`verifyRoborazziDebug`, part of `ciCheck`) | required |
| Instrumented | AndroidX Test + Compose test on Android TV emulators | CI matrix | required on PRs to `main` |
| Performance | Macrobenchmark, baseline profile | CI emulator (API 30) and device before release | release |
| Live smoke | `TQ_LIVE=1 :core:network:liveTest` + `capture_fixtures.py` diff | nightly / manual (with permission) | informational |
| Device | `docs/testing/device-checklist.md` | your Fire TV(s) | release |

### 5.2 What must be tested (acceptance per area)
- **Parsing**: every fixture parses; unknown entry types, missing images and null fields degrade gracefully; a golden mapping test per screen feed.
- **Headers**: every applicaster call carries `platform` and `languageLocale`; no auth token is sent (no login).
- **Focus**: initial focus on each screen, D-pad edges don't trap focus, back restores focus, long rails keep the focused card visible.
- **Player**: source selection (HLS > DASH, DRM only when required), resume position, next-episode logic, ad-break rules (no seeking past mid-roll if SSAI marks it), error mapping.
- **Live/EPG**: now/next at boundaries, DST transitions, day roll-over, empty schedule.
- **Persistence**: progress and favourites survive process death and app update (Room migration tests).
- **Updater**: version comparison, corrupt download, user cancels.

### 5.3 Coverage and flakiness policy
- Kover report in CI. Floors: 80 % `core/*`, 60 % `feature/*` ViewModels (UI covered by focus/screenshot tests rather than line coverage).
- Flaky tests are fixed or quarantined with an issue within a day, never silently ignored. Emulator jobs retry once, and a retry that passes is reported.

## 6. Emulators, simulators and devices

| Environment | Status | Use |
|---|---|---|
| Claude Code cloud container | JDK 21, Gradle 9.9.3 (wrapper), Android SDK in 13 s (`android-sdk-setup`); **no `/dev/kvm`, so no emulator** | Build, unit, Robolectric, Roborazzi, lint |
| GitHub Actions `ubuntu-latest` | KVM available; `reactivecircus/android-emulator-runner` | Instrumented tests, baseline profiles |
| Local machine (yours) | Android Studio or cmdline `emulator` | Manual UI checks before a device is at hand |
| Real Fire TV | adb over Wi-Fi (`tv.sh connect`) | Playback, DRM, geo, remote, VoiceView, performance |

**CI emulator matrix** (all `android-tv;x86`, images confirmed in Google's repository index):

| API | System image | Represents |
|---|---|---|
| 28 | `system-images;android-28;android-tv;x86` | Fire OS 7 (Stick 3rd gen / Lite / 4K) — lowest supported |
| 30 | `system-images;android-30;android-tv;x86` | Fire OS 8 (4K Max 2nd gen, 4K Plus 2025) |
| 34 | `system-images;android-34;android-tv;x86` | Fire OS 14 (2026 Fire TV-licensed TVs) |

Emulator profile: `tv_1080p` device, 2 GB RAM (and a 1 GB run on API 28 to mimic the Stick Lite and catch memory issues), animations off for tests.

Local emulator on your machine:
```bash
sdkmanager "emulator" "system-images;android-30;android-tv;x86"
avdmanager create avd -n firetv30 -k "system-images;android-30;android-tv;x86" -d tv_1080p
emulator -avd firetv30
```

**No official Fire OS emulator exists**; Amazon points Fire TV developers at
Android TV AVDs. The *Vega Virtual Device* simulator exists only for Vega apps and
is irrelevant to this Android app.

**Real devices to cover** (minimum): one Fire OS 7 stick (Lite or 3rd gen) and
one Fire OS 8 stick (4K Max/Plus). The Fire TV Stick Lite (Fire OS 7, 1 GB RAM) is the low-memory reference device.

## 7. Build, CI and release

- **Gradle**: wrapper pinned (9.9.3), Kotlin DSL, `gradle/libs.versions.toml`, convention plugins in `build-logic/`, configuration cache + build cache on, JDK 21 toolchain.
- **Variants**: `debug` (`.debug` suffix, StrictMode, verbose network logs with the token redacted, debug menu to override `platform`/API flavour) and `release` (R8 full mode, shrink resources, signing from env).
- **Versioning**: `versionName` from the git tag (`v1.2.3`), `versionCode = major*10000 + minor*100 + patch`.
- **Workflows**:
  - `ci.yml` (push/PR): single entry point `./gradlew ciCheck` (assemble debug + unit/Robolectric tests + Roborazzi verify + lint + ktlint + detekt), plus Kover; upload the debug APK and screenshot diffs on failure.
  - `emulator.yml` (PR to main, nightly): API 28/30/34 matrix, `connectedDebugAndroidTest`, upload screenshots and logcat.
  - `nightly.yml`: Zapp config drift + optional live fixture smoke; opens an issue on change.
  - `release.yml` (tag): full test, signed release APK, SHA-256, GitHub Release.
- **Secrets**: keystore base64 + passwords in GitHub Actions secrets; nothing signing-related in the repo.

## 8. Claude Code skills (in `.claude/skills/`)

| Skill | Purpose | Verified |
|---|---|---|
| `android-sdk-setup` | Install the SDK in the container; what can and cannot run here | ✅ ran (13 s) |
| `firetv-build-test` | `./gradlew ciCheck` loop, test lanes, CI emulator matrix, `tv.sh` to drive emulator/Fire TV (connect, install, keys, screenshots, logs) | script syntax-checked; Gradle tasks arrive in Phase 0 |
| `teleqc-api` | Endpoint map, headers, refresh config, capture fixtures, pitfalls (geo, tokens; Auth0 is reference only) | `zapp_config.py` ✅; `capture_fixtures.py` not run yet (needs permission) |
| `apk-analysis` | Re-analyse a new official APK and diff the remote config | ✅ ran on 4.0.9 |

To add later if useful: `release` (cut a version end to end) once `release.yml` exists.

## 9. Risks

| Risk | Impact | Mitigation |
|---|---|---|
| Playback geo-blocked outside Canada | CI/cloud can't verify real streams | Local test streams in CI; real-stream checks on a device in Québec |
| Live streams need a token we can't obtain | No live TV | Phase 2 spike first; decompile the token path; fallback: link out to the web player |
| `tv/` feeds require `signedDeviceInfoToken` | Can't use TV feeds | Use `mobile/` feeds (no token) with our own TV layouts |
| Widevine/DRM issues on old sticks | Some titles fail | Test on the Fire OS 7 Stick Lite early |
| API changes without notice | App breaks | Fixture contract tests, nightly drift job, defensive parsing, remote-config-free design |
| Terms of use / trademarks | Takedown | Personal/unofficial use, keep ads, no DRM circumvention, distinct name/icon, any store listing would need Télé-Québec's permission (out of scope) |
| Vega OS replacing Fire OS on new sticks | Shrinking audience | Out of scope now; revisit with React Native for Vega if needed |
| Maven Central 429 (rate limit) via the cloud container proxy | Slow/failed builds in the container | **Mitigated**: `settings.gradle.kts` lists Google's Maven Central mirror `https://maven-central.storage-download.googleapis.com/maven2/` first, then `mavenCentral()` as fallback; Gradle cache |

## 10. Decisions log

| # | Decision | Date | Consequence |
|---|---|---|---|
| 1 | Lowest device: **Fire OS 7** (`minSdk 28`); Fire OS 6 / API 25 dropped | 2026-12-08 | CI matrix API 28/30/34; Fire TV Stick Lite (1 GB) is the low-memory reference |
| 2 | Distribution: **sideload only** (signed APKs on GitHub Releases + in-app update check) | 2026-12-08 | No Amazon Appstore work |
| 3 | **No login**: no Auth0, no sync, no profiles; Phase 7 dropped; `feature/account` replaced by `feature/settings` | 2026-12-08 | Progress and favourites local-only (Room) |

Still open:

| # | Question | Status |
|---|---|---|
| 4 | Name / package / icon: `better-teleqc` / `ca.betterteleqc.tv`, no Télé-Québec logo | Assumed OK until told otherwise |
| 5 | Live API calls from these sessions for fixture capture (Phase 1): approve, or run `tools/capture_fixtures.py` yourself and commit the output | Open |
| 6 | Test hardware: which Fire TV model(s) and Fire OS versions you have | Open |
