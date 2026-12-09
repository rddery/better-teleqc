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

Use the **`/v1/tv/`** flavour with headers `platform: amazon` and
`languageLocale: fr-CA` (verified 2026-12-08: the server ignores `platform`, and
`signedDeviceInfoToken` is not needed). Pages return blocks (`feed_url` +
`preset_name`), not content: see ENDPOINTS.md §1.1 for the observed contract. The app
has no login, so it never sends `x-authentication-token`. Keep these in one OkHttp
interceptor (`core/network`) so a change is a one-line fix.

## Workflows

**Refresh the official app's remote config** (cheap; static public CDN files):
```bash
python3 -I tools/zapp_config.py --version <x.y.z> --out <scratchpad>/zapp-<x.y.z>
```
Diff its output against `docs/api/zapp/summary-*.md` to spot new routes or keys.

**Capture fixtures** (live API calls; the user approved them on 2026-12-08 for
Phase 1; ask again before a new kind of probing):
```bash
F=core/network/src/test/resources/fixtures/applicaster
python3 -I tools/capture_fixtures.py --follow --sample-blocks --max-entries 4 --out $F/tv
python3 -I tools/capture_fixtures.py --series le-prince-des-marees --max-entries 4 \
  --only product-banner product-informations product-seasons product-season-1-episodes --out $F/tv-movie
python3 -I tools/capture_fixtures.py --follow --out <scratchpad>/full   # untrimmed, all blocks, for analysis
```
`--series/--section/--collection` pick the sample slugs. Page files are never trimmed.

**Probe Brightcove** (writes raw responses with signed URLs to `--out`; only the
redacted `summary.json` may be committed):
```bash
python3 -I tools/brightcove_probe.py 6406690553112 6391090845112 ref:100771740 --out <scratchpad>/bc
```
Then:
- Check `capture-manifest.json` for non-200 routes.
- Review the JSON for anything personal before committing; anonymous captures should contain none.
- Update the Kotlin models and the parsing tests that load these files.

If live calls stay blocked, ask the user to run the script on their machine and
commit the output, or to export a HAR from the official app through a proxy
(mitmproxy / HTTP Toolkit) and hand it over.

## Things that bite

- **Geo-blocking**: VOD is restricted to Canada (`403 ACCESS_DENIED`,
  `error_subcode: CLIENT_GEO`, `client_geo: "us"` from this container). Live is
  not. VOD end-to-end checks belong on a device in Québec.
- **Live + `ad_config_id`** = `502 VIDEO_URLS_RETRIEVE_FAILURE`. Send it for VOD only.
- **Movies** (`product_type: MOVIE`) have no seasons; `seasons/1/episodes`
  returns a plain-text 500.
- **Feed format**: confirmed Applicaster feeds (`entry[]`, `type.value`,
  `extensions.brightcove.video_id`, `media_group[0].media_item[]`). Many
  extension fields are `null` or absent per type; parse defensively
  (`ignoreUnknownKeys`, nullable fields) and pin shapes with fixture tests.
- **Live streams** need no token in the app: the Playback API returns DASH +
  Widevine with the license URL inline (the web's `livePlaybackToken` is web-only).
- **Rail conventions** (mapped in `core/data/.../catalog/`, rules in `EntryType.kt`):
  a trailing untitled `collection` with a slug is the "Voir tout" link
  (`Rail.seeAll`), a `strip_featured_*_banner` block is the header of the next
  `*_grid` block, showcase `onglet-section*` entries are tabs, personal
  `user_*_strip` blocks are empty and skipped (the app puts its own on-device
  Continue watching / Favourites rails at the top of Home). Only the
  product-set grid paginates (`next`, 302 from `pages/product-set/grid`).
- Data-layer tests serve fixtures by URL through `FixtureBackend`
  (`core/data/src/test/.../catalog/TestDoubles.kt`), built from both
  `capture-manifest.json` files: re-capture fixtures and the repository tests
  follow.
- Never commit user tokens, cookies or HARs containing `Authorization` /
  `x-authentication-token`. Public client values (Brightcove policy key, Auth0
  client id) are fine; they ship inside the official app.
