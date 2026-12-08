---
name: teleqc-api
description: Reference and workflows for the Télé-Québec backend used by the better-teleqc Fire TV app — the applicaster/v1 REST feeds on api.pc-cms.tele.quebec, Brightcove playback (account 6150020952001), Auth0 login (reference only, not used by the app), live schedule, the web GraphQL API — plus refreshing the remote Zapp config and capturing JSON fixtures. Use it whenever code touches core/network, models, repositories, playback URLs or auth, when a feed returns something unexpected, when writing parsing/contract tests, or when someone asks which endpoint serves a screen.
---

# Télé-Québec API

The source of truth is `docs/api/ENDPOINTS.md`. Read the section you need
rather than relying on memory, because it records the evidence for each claim
and which claims are still unverified.

## Quick map

| Need | Where |
|---|---|
| Home, browse, sections, series, seasons, episodes, search | `GET https://api.pc-cms.tele.quebec/api/applicaster/v1/{mobile\|tv}/…` (ENDPOINTS.md §1) |
| Live TV guide | `GET …/v1/schedule/{telequebec\|jeunesse}` |
| Play a video | Brightcove Playback API, account `6150020952001`, policy key from the `quick-brick-player-brightcove` plugin config (§2) |
| Login | **Not used by the app (no-login decision).** Auth0 `https://telequebec.eu.auth0.com`, client `LVAmSJ3CG3DZR6laLORaRyph3FEOz1Pa`, PKCE; token sent as `x-authentication-token` (§3, reference only) |
| Web-only extras (GraphQL, image proxy, EPG fields) | §6, `docs/api/web-graphql-documents.graphql` |
| Which feed each official screen uses | `docs/api/zapp/summary-<version>.md` |

Headers for feed calls: `platform` (phone app: likely `android`; TV value to be
confirmed, candidates `amazon`, `android_tv`), `languageLocale: fr-CA`. The app
has no login, so it never sends `x-authentication-token`. Keep these in one OkHttp
interceptor (`core/network`) so a change is a one-line fix.

## Workflows

**Refresh the official app's remote config** (cheap; static public CDN files):
```bash
python3 -I tools/zapp_config.py --version <x.y.z> --out <scratchpad>/zapp-<x.y.z>
```
Diff its output against `docs/api/zapp/summary-*.md` to spot new routes or keys.

**Capture fixtures** (live API calls; ask the user first, because the session's
permission classifier blocked direct API probing before):
```bash
python3 -I tools/capture_fixtures.py --out core/network/src/test/resources/fixtures/applicaster
python3 -I tools/capture_fixtures.py --flavour tv --platform amazon --out <scratchpad>/tv-probe
```
Then:
- Check `_index.json` for non-200 routes.
- Review the JSON for anything personal before committing; anonymous captures should contain none.
- Update the Kotlin models and the parsing tests that load these files.

If live calls stay blocked, ask the user to run the script on their machine and
commit the output, or to export a HAR from the official app through a proxy
(mitmproxy / HTTP Toolkit) and hand it over.

## Things that bite

- **Geo-blocking**: Brightcove may restrict playback to Canada. A playback
  failure from the cloud container or a US CI runner can mean "wrong country", not
  "bug". Playback end-to-end checks belong on a device in Québec.
- **Feed format**: responses are assumed to be Applicaster feeds (`entry[]`,
  `type.value`, `extensions.brightcove.video_id`, `media_group`) until fixtures
  prove it. Parse defensively (`ignoreUnknownKeys`, nullable fields) and let
  fixture tests pin the real shape.
- **Live streams** on the web need a server-generated `livePlaybackToken`; the
  app's mechanism is still unknown (ENDPOINTS.md §7).
- Never commit user tokens, cookies or HARs containing `Authorization` /
  `x-authentication-token`. Public client values (Brightcove policy key, Auth0
  client id) are fine; they ship inside the official app.
