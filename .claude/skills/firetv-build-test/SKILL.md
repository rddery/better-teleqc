---
name: firetv-build-test
description: Build, test and run the better-teleqc Fire TV app (Kotlin, Compose for TV, Media3) — Gradle tasks, JVM and Robolectric tests with D-pad focus checks, Roborazzi TV screenshots, the CI Android TV emulator matrix, baseline profiles, and driving a real Fire TV or emulator over adb (install, remote keys, screenshots, logs). Use it for any "build the app", "run the tests", "it fails on the emulator", "try it on my Fire Stick", "update screenshots" or "why is CI red" request, and before declaring an app change done.
---

# Build & test the Fire TV app

Read `docs/PLAN.md` §5 (tests) and §6 (build) for the why. This file covers the how.

## 0. Environment

In the cloud container, run the `android-sdk-setup` skill first (SDK, about 15 s).
There is no `/dev/kvm` here, so **anything that needs an emulator runs in CI or on
the user's machine**. Do not try to boot an emulator in the container.

## 1. The loop before every commit

```bash
./gradlew ciCheck    # the full pre-commit check, and the single CI entry point
```
`ciCheck` runs assemble debug + unit/Robolectric tests + Roborazzi verify + lint +
ktlint + detekt. For a quick build only: `./gradlew :app:assembleDebug`
(`app/build/outputs/apk/debug/app-debug.apk`).

Iterate on the affected module (`./gradlew :feature:home:testDebugUnitTest --tests '*Focus*'`,
`./gradlew :feature:home:verifyRoborazziDebug`), then run `./gradlew ciCheck` at the
end. A change is done only once `ciCheck` is green.
Say which lanes you couldn't run (emulator, device) instead of implying they passed.

## 2. Test lanes: what goes where

| Lane | Runs on | Put here |
|---|---|---|
| Unit (JVM) | container, CI | Parsing against fixtures in `core/network/src/test/resources/fixtures/`, repositories with fakes, ViewModels (`kotlinx-coroutines-test` + Turbine), Brightcove source selection, EPG time maths |
| HTTP contract | container, CI | MockWebServer: headers sent (`platform`, `languageLocale`; no auth header, the app has no login), error mapping, retries |
| Robolectric UI | container, CI | Compose screens under `@Config(qualifiers = TvTesting.QUALIFIERS, sdk = [35])` + `@GraphicsMode(NATIVE)` (`"w960dp-h540dp-land-television-xhdpi"`; order matters). Use the **v2** rules `androidx.compose.ui.test.junit4.v2.createComposeRule` (v1 is deprecated, warnings are errors). Drive focus with `pressDpadDown()` etc. from `:core:testing` and assert `assertIsFocused()`. Every screen needs an initial-focus test and a "back returns focus to the originating card" test |
| Screenshots | container, CI | Roborazzi goldens at 1080p TV size: focused and unfocused cards, empty, error and loading states. `recordRoborazziDebug` after an intended UI change; commit the PNGs |
| Instrumented | CI emulator (`./gradlew connectedDebugAndroidTest`, all modules) | Navigation smoke; `core/player` `LivePlaybackTest` plays both live channels end to end (real Brightcove API, Widevine; skipped when the image has no Widevine, logs `securityLevel`); `LocalStreamPlaybackTest` and `feature/player` `PlayerEndToEndTest` play the bundled 14 s clear DASH stream (`core/testing` `TestStream`, served to OkHttp by `installed.interceptor`, no network): remote keys via `instrumentation.sendKeyDownUpSync`, track picker, preferences, stop/resume. With the v2 compose rule, call `waitForIdle()` while polling so effect coroutines run; process death, deep links |
| Macrobenchmark / baseline profile | CI emulator, real device | Cold start, rail scroll jank; `:app:generateBaselineProfile` before releases |
| Live smoke | manual / nightly, opt-in | `TQ_LIVE=1 ./gradlew :core:network:liveTest`: real feeds still parse. Needs the user's go-ahead (see the `teleqc-api` skill) |
| Device | user's Fire TV | `docs/testing/device-checklist.md` before each release |

Test rules that keep this suite trustworthy:
- No live network in normal tests; fixtures only.
- Fakes over mocks for repositories.
- Never `@Ignore` a failing test to get green; fix it or report it.

### Writing screen tests (Phase 4 conventions)
- Screens are stateless composables driven by `LoadState`; test them with the fakes in `:core:testing`
  (`FakeCatalogRepository`, `FakeLiveRepository`, progress/favourites fakes, `SampleData`), never with mocks.
- Add `@get:Rule val images = FakeImagesRule()`: Coil draws each URL as a flat colour, no network.
- TV cards and buttons ignore touch: focus them with the D-pad and press `pressDpadCenter()`; `performClick()`
  does nothing. Cards are tagged on their container (image + title), so assert with `assertFocusWithin()`.
- Focus restoration: tag focusables with `Modifier.focusMemory(memory, key)` and call `RestoreFocus`; test it with
  `StateRestorationTester.emulateSavedInstanceStateRestore()`.
- No infinite animations or timers in UI (skeletons are static): Compose tests would never become idle.
- App-level tests (`app/src/test`) are `@HiltAndroidTest` with the real repositories and Room; only
  `ApplicasterModule` is replaced (`FixtureNetworkModule`, captured feeds via `FixtureBackend`). Repository work
  runs on real dispatchers, so wait with `composeRule.waitUntil { … }` rather than `waitForIdle()`.
- `testDebugUnitTest` alone does **not** compare goldens; `verifyRoborazziDebug` (part of `ciCheck`) does. After a
  theme or design-system change, run `ciCheck`, open each `build/outputs/roborazzi/*_compare.png`, and re-record
  with `recordRoborazziDebug` only when the new image is the intended one.
- Scrolling to focus is set once in `TeleQcTheme` (`MarginBringIntoViewSpec`, 32 dp from the edge); add
  `bringIntoViewOnFocus()` to a block whose label sits outside its focusables instead of hand-scrolling.

## 3. CI emulator matrix

`.github/workflows/emulator.yml` (matrix API 28/30/34) uses `reactivecircus/android-emulator-runner`
(KVM enabled on `ubuntu-latest`) with `target: android-tv`, `arch: x86`:

| API | Stands in for |
|---|---|
| 28 | Fire OS 7 (lowest supported; Fire TV Stick Lite, 1 GB RAM, is the low-memory reference: run a 1 GB AVD here) |
| 30 | Fire OS 8 (most current sticks); also used for baseline profiles |
| 34 | Fire OS 14 (2026 TVs) |

The emulators cold-boot (`-no-snapshot`): a resumed AVD snapshot keeps the clock it was saved with, and TLS to
Brightcove then fails with `SSLHandshakeException: Chain validation failed` (seen on API 28/34; the API 34
android-tv image cannot be rooted to reset the clock). `emulator-run.sh` prints `Clock: runner …, emulator …`.
The workflow runs on PRs, nightly and by hand:
`gh api -X POST repos/rddery/better-teleqc/actions/workflows/emulator.yml/dispatches -f ref=main`.

Amazon ships no Fire OS emulator; Android TV images are the closest stand-in.
Fire-only behaviour (Amazon launcher, `amazon.hardware.fire_tv` feature, VoiceView,
the remote's menu key) is checked on a real device. Vega OS sticks (Fire TV Stick 4K
Select / HD) cannot run Android apps at all.

Brightcove playback may be geo-blocked outside Canada, so CI playback tests use
a bundled or local test stream; real Télé-Québec streams are checked on a device.

## 4. Real Fire TV or local emulator over adb

```bash
S=.claude/skills/firetv-build-test/scripts/tv.sh
$S connect 192.168.1.50        # Fire TV: Settings > My Fire TV > Developer options > ADB debugging
$S install && $S launch
$S keys down down right ok     # up/down/left/right/ok/back/home/menu/play/rew/ff
$S shot screenshots/home.png   # then read the PNG to check the screen
$S log                         # logcat for the app process only
$S info                        # model, Android/Fire OS version, resolution
```
The user runs these on their own machine (the container cannot reach their LAN).
Give them the commands, and ask for the screenshots or logs back when you need evidence.

## 5. Release build

```bash
TQ_KEYSTORE=… TQ_KEYSTORE_PASSWORD=… TQ_KEY_ALIAS=… TQ_KEY_PASSWORD=… ./gradlew :app:assembleRelease
```
Signing values come from environment variables or CI secrets, never from the repo.
Tag `vX.Y.Z` to have `release.yml` build, sign and attach the APK to a GitHub
release. Distribution is sideload only (GitHub Releases, no store); the in-app
updater reads that release feed.

## Build gotchas (seen in this project)

- `ksp.incremental=false` in `gradle.properties` is deliberate: incremental KSP 2.3.15 fails with "Number of loaded
  files in snapshots differs" after a file is added or removed in a Hilt module. Do not re-enable without re-testing
  that sequence.
- Use `--max-workers=2` in small containers: parallel Robolectric + R8 runs were OOM-killed.
- Media3 `@UnstableApi` needs `@OptIn(UnstableApi::class)` (`androidx.annotation.OptIn`) or lint fails.
- `hiltViewModel` comes from `androidx.hilt.lifecycle.viewmodel.compose` (the navigation one is deprecated).
- AGP drops test resources whose name starts with `_` (no error, the file is just missing at runtime):
  fixture manifests are `capture-manifest.json`, not `_index.json`.
- Coverage: modules with `id("teleqc.coverage")` (Kover) fail `ciCheck` below 80 % line coverage
  (`koverVerifyDebug`); see `koverHtmlReportDebug` for the uncovered lines. Generated Hilt/Room/serializer
  classes are excluded in `CoverageConventionPlugin`.
- `app` runs Dagger with `dagger.fullBindingGraphValidation=ERROR`, so a Hilt module in a library breaks
  `:app:assembleDebug` even before a screen injects it.
- Live position: `player.currentPosition` is relative to the live window start and jumps back ~6 s (one
  segment) when the 30 s timeshift window slides. Use `window.windowStartTimeMs + currentPosition` to measure
  live progress. The CI `android-tv` emulator images have Widevine L3, so DRM live playback runs there.

