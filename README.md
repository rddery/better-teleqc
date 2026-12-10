# better-teleqc

*Télé-Québec sur Fire TV, pensé pour la télécommande.*

An unofficial native Fire TV app (Kotlin, Jetpack Compose for TV, Media3) for
Télé-Québec content: built for the remote, with live TV, a TV guide and resume.

**Not affiliated with Télé-Québec.** It is a personal-use project. Ads are kept
as delivered (it is a better client, not an ad blocker), and there is no login:
continue watching and favourites are stored locally on the device.

## Status

**Phase 0 (bootstrap) is in progress**: Gradle project, CI and test
infrastructure are being set up. There is no installable release yet. See
[docs/PLAN.md](docs/PLAN.md) for the phases.

## Supported devices

- Fire TV devices running Android-based Fire OS **7, 8 and 14** (`minSdk 28`).
- Fire TV Stick Lite (Fire OS 7, 1 GB RAM) is the low-memory reference device.
- **Not supported**: Vega OS devices (Fire TV Stick 4K Select, Fire TV Stick HD
  with Vega), which cannot run Android apps. Fire OS 6 is no longer supported.

## Install (sideload)

Distribution is sideload only, via signed APKs on GitHub Releases. The app also
has an in-app update check.

**Unlock Developer options** (hidden by default on recent Fire OS):
**Settings → My Fire TV → About**, then press **Select** on the device name
7 times until "You are now a developer" appears. **Developer options** then
shows up under **Settings → My Fire TV**.

**a) Downloader app** (no computer needed)
1. Search for *Downloader* (by AFTVnews) in the Fire TV search and install it.
   This is the only thing installed from the Amazon Appstore.
2. Allow it to install APKs: **Settings → My Fire TV → Developer options →
   Install unknown apps → Downloader → On**. (Fire OS 7+ grants this per app;
   there is no global "unknown sources" switch any more.)
3. In Downloader, enter the APK URL from the latest GitHub Release
   (`better-teleqc-X.Y.Z.apk`) and follow the install prompts.

**b) adb** (from a computer on the same network)
1. Turn on **Settings → My Fire TV → Developer options → ADB debugging**.
2. Find the IP under **Settings → My Fire TV → About → Network**, then:
```bash
adb connect <ip>:5555
adb install -r better-teleqc-X.Y.Z.apk
```
Accept the "Allow USB debugging?" prompt on the TV the first time.

Updates: the app checks GitHub Releases at startup and offers to download the
new APK; Android keeps your settings as long as the APK is signed with the same
key (always the case for official releases).

## Build from source

Requirements: JDK 21 and the Android SDK. In a Linux box or cloud container, install
the SDK with the project script (see `.claude/skills/android-sdk-setup/SKILL.md`):

```bash
bash .claude/skills/android-sdk-setup/scripts/setup-android-sdk.sh
export ANDROID_HOME=$HOME/android-sdk
echo "sdk.dir=$ANDROID_HOME" > local.properties
```

Then:

```bash
./gradlew :app:assembleDebug   # debug APK in app/build/outputs/apk/debug/
./gradlew ciCheck              # full check: assemble debug, unit/Robolectric tests,
                               # Roborazzi verify, lint, ktlint, detekt
```

Emulator tests (`connectedAndroidTest`) need KVM and run in CI (API 28/30/34).

## Project layout

```
app/                 Application, MainActivity, navigation, updater
build-logic/         Gradle convention plugins
core/model/          Pure Kotlin domain models
core/network/        Retrofit APIs (applicaster feeds, Brightcove), DTOs
core/data/           Repositories, Room, DataStore
core/designsystem/   TV theme, cards, rails, focus indication
core/player/         Media3 setup, Brightcove source resolver, resume
core/testing/        Fixtures loader, fakes, test helpers
feature/home/        Home and promo banner
feature/browse/      Browse, sections, collections
feature/details/     Series/movie details, seasons, episodes
feature/search/      Search
feature/player/      Player screen and controls
feature/live/        Live channels and guide
feature/settings/    About, licences, update check, playback prefs
benchmark/           Macrobenchmark and baseline profile (added in Phase 8)
```

## Documentation

- [docs/PLAN.md](docs/PLAN.md): goals, architecture, phases, test plan, decisions log
- [docs/api/ENDPOINTS.md](docs/api/ENDPOINTS.md): Télé-Québec backend notes (reverse engineering)
- [docs/testing/device-checklist.md](docs/testing/device-checklist.md): manual checks on a real Fire TV before each release

## Licence

The source code is licensed under the [Apache License 2.0](LICENSE), copyright 2026 rddery (see [NOTICE](NOTICE)).

The licence covers this repository's code only. The Télé-Québec name, logos, programmes, images and video
streams belong to Télé-Québec and their respective owners; this project is not affiliated with or endorsed by
Télé-Québec. Third-party libraries (AndroidX, Media3, OkHttp, Hilt, Coil, …) keep their own licences.
