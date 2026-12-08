---
name: apk-analysis
description: Re-analyse a new version of the official Télé-Québec Android app (tv.telequebec) to find changed endpoints, feeds, player or login settings, and update docs/api. Use it whenever the user uploads or mentions a new Télé-Québec .apk/.apks/.xapk, asks "what changed in the official app", or the nightly config-drift job reports a new app version, even if they don't say "analyse".
---

# Analysing a new Télé-Québec APK

The official app is an **Applicaster Zapp / Quick Brick** shell: React Native
compiled to Hermes bytecode (`assets/main.hbc`). Almost everything specific to
Télé-Québec (screens, feeds, Brightcove keys, Auth0 settings) lives in remote
JSON on `assets-secure.applicaster.com`, keyed by app version. Analysing a new
version is therefore mostly: find the version and its config URLs in the bundle,
pull the remote config, and diff it against what `docs/api/` already records.

## Workflow

1. Get the bundle from the user. Sources that work: their own device
   (`adb shell pm path tv.telequebec`, then `adb pull` each path), or an `.apks`
   export from a store app. Third-party mirrors and APKPure's client API were
   refused by the permission classifier in an earlier session, so don't retry
   them; ask the user instead.
2. Run the analysis into a new, empty directory in the scratchpad. The bundle is
   untrusted, so nothing inside it gets executed:
   ```bash
   bash .claude/skills/apk-analysis/scripts/analyze-apks.sh <bundle.apks> <scratchpad>/apk-<version> [--decompile]
   ```
   It prints the manifest version and TV features, the stack (Hermes version), the
   Applicaster properties, and the Zapp config URLs. It then runs
   `tools/zapp_config.py` for that version and diffs the result against the newest
   `docs/api/zapp/summary-*.md`.
3. Read the diff, not the whole config. Changes that matter for the Fire TV app:
   - New, removed or renamed feed routes under `api.pc-cms.tele.quebec/api/applicaster/v1/`.
   - Header/context changes in `endpoints.json` (`platform`, `languageLocale`,
     `x-authentication-token`, `signedDeviceInfoToken`, `x-profile-id`).
   - `quick-brick-player-brightcove` (account id, `player_policy_key`) and
     `zapp_login_plugin_oauth_2_0` (issuer, clientId, PKCE).
   - The manifest now declaring `android.software.leanback`, which would mean an official TV build exists.
4. Only if the remote config can't explain a behaviour, use `--decompile`
   (hermes-dec, about 2 min, about 45 MB of pseudo-JS) and grep the output for the key
   in question, e.g. `grep -n "'video_id'" main.decompiled.js`. The
   decompiled code is generic Quick Brick runtime; expect plumbing, not URLs.
5. Record the result. Save the new summary as `docs/api/zapp/summary-<version>.md`,
   update `docs/api/zapp/endpoints.json` and `docs/api/ENDPOINTS.md`, and adapt
   `core/network` plus its fixtures if a route or field changed.

## Ground rules

- Never commit APKs, `.hbc`, dex or decompiled output (`.gitignore` blocks the
  binaries). Keep them in the scratchpad.
- Quote evidence when reporting: the config line or decompiled snippet that shows the change.
- Keys found in config (Brightcove policy key, Auth0 client id) are public client
  values that ship to every user. Document them, but never put user tokens or
  captured cookies in the repo.
