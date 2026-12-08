---
name: android-sdk-setup
description: Install the Android SDK (cmdline-tools, platform-tools, platform 37.2, build-tools 37.0.0) in this Claude Code cloud container or any Linux box so Gradle can build and unit-test the better-teleqc Fire TV app. Use it before the first `./gradlew` call of a session, whenever Gradle says "SDK location not found", ANDROID_HOME is empty, `adb`/`sdkmanager` is missing, or someone asks how to build the app here.
---

# Android SDK setup

The cloud container ships JDK 21 and Gradle but no Android SDK, and it is
reset between sessions, so install the SDK at the start of any session that
builds the app. It takes about 15 seconds.

```bash
bash .claude/skills/android-sdk-setup/scripts/setup-android-sdk.sh
export ANDROID_HOME=$HOME/android-sdk
export PATH=$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH
echo "sdk.dir=$ANDROID_HOME" > local.properties   # git-ignored
```

The script is idempotent and resolves the current `cmdline-tools;latest`
archive from Google's repository index, so it does not go stale. Override the
packages with `TQ_PLATFORM` / `TQ_BUILD_TOOLS` when `compileSdk` changes, and
keep them in sync with `gradle/libs.versions.toml`.

## What this container can and cannot do

| Works here | Does not work here |
|---|---|
| `./gradlew assembleDebug`, `assembleRelease` | Android emulator: there is no `/dev/kvm`, and x86 system images refuse to boot without acceleration |
| JVM unit tests, Robolectric Compose UI tests, Roborazzi screenshots | `connectedAndroidTest`, macrobenchmarks, baseline-profile generation |
| `lint`, `detekt`, `ktlint` | Talking to a real Fire TV (no route to the user's LAN) |

Emulator-backed work runs in CI (`.github/workflows/emulator.yml`) or on the
user's machine; see the `firetv-build-test` skill. Pass `--with-emulator 30` to
the script only on a machine that has `/dev/kvm`.

## Troubleshooting

- **TLS / PKIX errors from Gradle or sdkmanager**: the agent proxy CA must be
  trusted; `JAVA_TOOL_OPTIONS` already points at the right truststore. Read
  `/root/.ccr/README.md` rather than disabling verification.
- **HTTP 429 from repo.maven.apache.org**: Maven Central rate-limits (HTTP 429)
  the cloud container proxy. `settings.gradle.kts` already lists Google's Maven
  Central mirror `https://maven-central.storage-download.googleapis.com/maven2/`
  first, with `mavenCentral()` as fallback, so this should not occur. If it does,
  check that both `pluginManagement` and `dependencyResolutionManagement`
  repositories keep the mirror first (and any plugin or buildscript repositories
  too), then re-run; the Gradle cache keeps what was already fetched.
- **"Failed to install the following SDK components"**: the package name changed;
  list valid names with `sdkmanager --list | grep -E 'platforms;|build-tools;'`.
