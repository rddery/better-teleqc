# Télé-Québec – backend endpoints (reverse-engineering notes)

Snapshot: 2026-12-08. Two sources were analysed:

1. **Android app `tv.telequebec` 4.0.9** (split APK bundle: `base.apk` +
   `split_config.arm64_v8a/en/fr/xxhdpi`). → §1–§5, the reference for the Fire TV app.
2. **Web app `https://telequebec.tv`** (React Router v7 SSR). → §6.

Nothing below was live-tested against the APIs yet (request/response bodies are
still to be captured) — see §7.

---

## 0. What the Android app is

- **React Native + Hermes** (`assets/main.hbc`, bytecode v96; `libreactnative.so`,
  `libhermes.so`) built on **Applicaster Zapp / "Quick Brick"** SDK
  (`ZappSdkVersion=14.1.3`, `quick_brick_version=15.1.5`).
- It is a generic shell: **screens, feeds, player and login settings are not in
  the APK** but in JSON on Applicaster's CDN, fetched at startup. URLs are baked
  into the Hermes bundle:

  ```
  https://assets-secure.applicaster.com/zapp/accounts/687e5d5ee1a8aa488017f628/apps/tv.telequebec/google_play/4.0.9/layouts/layout.json
  https://assets-secure.applicaster.com/zapp/accounts/687e5d5ee1a8aa488017f628/apps/tv.telequebec/google_play/4.0.9/plugin_configurations/plugin_configurations.json
  https://assets-secure.applicaster.com/zapp/accounts/687e5d5ee1a8aa488017f628/apps/tv.telequebec/google_play/4.0.9/remote_configurations/remote_configurations.json
  https://assets-secure.applicaster.com/zapp/accounts/687e5d5ee1a8aa488017f628/app_families/6359/data_source_providers/endpoints.json
  ```
  `assets/applicaster.properties`:
  ```
  ZappSdkVersion=14.1.3
  appFamilyId=6359
  crossDomainAccountsId=687e5d5ee1a8aa488017f628
  riversConfigurationId=18dd07d8-d055-43fb-813c-64acfab0651b
  ```
- `AndroidManifest.xml` declares **no leanback / TV feature** → phone/tablet only.
  There is no official Android TV / Fire TV build of this app.
- `tools/zapp_config.py` re-downloads and summarises these files for any version;
  output for 4.0.9 is in [`zapp/summary-4.0.9.md`](./zapp/summary-4.0.9.md),
  raw provider list in [`zapp/endpoints.json`](./zapp/endpoints.json).

## 1. Content API – REST "applicaster/v1" (used by the app)

Base: **`https://api.pc-cms.tele.quebec/api/applicaster/v1/`**
(environments: `api-qa.`, `api-staging.`, `api-uat.` pc-cms.tele.quebec)

Three flavours of the same API: `…/v1/` (shared), `…/v1/mobile/`, **`…/v1/tv/`**.
The app's `GET` requests get headers from the data-source-provider config
(`endpoints.json`):

```json
"https://api.pc-cms.tele.quebec/api/applicaster/v1/tv/": { "method": "get", "context_obj": [
  {"key": "platform",                           "type": "header"},
  {"key": "languageLocale",                     "type": "header"},
  {"key": "signedDeviceInfoToken",              "type": "header"},
  {"key": "quick-brick-login-flow.access_token","type": "header", "mapper": "x-authentication-token"}]}
```

| Header | Value |
|---|---|
| `platform` | Applicaster platform id. Values in the bundle: `android`, `android_tv`, `amazon`, `amazon_fire_tv`, `samsung_tv`, `lg_tv`, `vizio`, `ios`, `tvos`, `web`. Phone app most likely sends `android`. |
| `languageLocale` | `fr-CA` (only language) |
| `x-authentication-token` | Auth0 access token (optional, needed for personalised data) |
| `signedDeviceInfoToken` | TV flavour only – unknown origin (likely the Applicaster DI service, §5) |

### Routes used by the 4.0.9 layout (screen → feed)

| Screen | Feed |
|---|---|
| Home | `GET mobile/pages/home`, `GET mobile/pages/home/promotional-banner` |
| Parcourir (browse) | `GET mobile/pages/parcourir` |
| Search | `GET mobile/search?q={query}` (TV: `tv/search?q={query}`, seen on QA) |
| Showcase / section (e.g. `jeunesse`) | `GET mobile/pages/showcase?slug=`, `…/showcase/banner?slug=`, `…/showcase/product-sets?slug=` |
| Collection | `GET mobile/pages/product-sets?slug=` |
| Grid of a product set | `GET mobile/pages/product-set/grid?slug=` (e.g. `succes-quebecois`) |
| Series / product page | `GET mobile/pages/product/banner?rootProductSlug=`, `…/informations?rootProductSlug=`, `…/recommendations?rootProductSlug=` |
| Seasons (tabs) | `GET product/seasons?rootProductSlug=` |
| Episodes of a season | `GET mobile/pages/product/seasons/{seasonNumber}/episodes?rootProductSlug=` |
| Live / EPG | `GET schedule/telequebec`, `GET schedule/jeunesse` |
| Forced-update message | `GET https://static.web-prod.telequebec.tv/applicaster/mobile-message-maj.json` |

Declared in the family config but not used by the phone layout (probably used by
TV apps):

| Route | Notes |
|---|---|
| `POST …/v1/events` | with `x-authentication-token` – watch progress / analytics |
| `GET …/v1/account/` | with `x-authentication-token` + `x-profile-id` (profiles) |
| `POST https://applicasterproxy.telequebec.tv/oauth/`, `…/logout/` | OAuth proxy (probably TV device login) |
| `GET https://applicaster.telequebec.tv/api/json/`, `POST …/api/Favorites/` | legacy |

### 1.1 Observed contract (captured 2026-12-08, anonymous)

Fixtures: `core/network/src/test/resources/fixtures/applicaster/{tv,tv-movie}/`
(`capture-manifest.json` records URL, status and entry counts; regenerate with
`tools/capture_fixtures.py --follow --sample-blocks --max-entries 4`).

**Flavour and headers.** Use **`/v1/tv/`**. It answers 200 with only
`platform` + `languageLocale` — **`signedDeviceInfoToken` is not required** and no
route needs `x-authentication-token` (personal blocks just come back empty). The
`platform` value makes no difference: `amazon`, `android_tv` and `amazon_fire_tv`
returned byte-identical bodies (timestamps aside). Compared with `/mobile/`, the
tv flavour serves TV image sizes (`image_16x9_1920x1080` instead of `1242x699`),
drops portrait-only art and phone-only blocks (`discover_banner`).

**Pages are lists of blocks, not content.** `pages/home`, `pages/parcourir` and
`pages/showcase?slug=` return `entry[]` of `{feed_url, preset_name}`; each
`feed_url` (`…/tv/pages/{pageId}/blocks/{blockId}?…`) returns a feed with the
rail's `title` and its `entry[]`. Home has ~17 blocks, so the app fetches the
page, then the blocks (in parallel, keep order).

**Pagination (grid only).** Block feeds are complete. Only the product-set grid
pages: `pages/product-set/grid?slug=` answers **302** to
`pages/207/blocks/20?slug=…` (OkHttp follows it), and each page carries
`next` (`…?limit=20&page=2…`) until the last one (9 pages for `series`),
which has no `next`. `ApplicasterUrls.feed(next)` only accepts URLs on the API
host and base path.

**Block conventions the mappers rely on** (verified live 2026-12-09):
- A rail ends with an untitled `collection` entry that has a slug: the
  "Voir tout" link → `Rail.seeAll`, not a tile.
- `strip_featured_landscape_large_banner(_section)` (`&type=banner`) is a
  slug-less collection with 4x1 art and `boutondetails`; it is the header of
  the `…_grid(_section)` block that follows → one `Rail` with a `Banner`.
- `showcase/banner` returns one slug-less `section` (with a logo) → the
  showcase `Banner`; `showcase` product-set entries of type
  `onglet-section-en-vedette` / `onglet-section` are tabs, not tiles.
- `user_viewed_products_strip` / `user_favorite_products_strip` are empty
  without login and are skipped. The app shows its own on-device rails
  ("Continuer à regarder", then "Mes favoris", from Room) at the top of Home,
  independent of where the CMS places its personal blocks.
- `promotional_cta` is always empty: skipped.

```json
{"feed_url": "https://api.pc-cms.tele.quebec/api/applicaster/v1/tv/pages/747/blocks/350?", "preset_name": "strip_portrait"}
```

| `preset_name` (layout hint) | entry types seen |
|---|---|
| `strip_portrait`, `strip_landscape_large`, `strip_landscape_medium` (+ `_section` variants inside showcases) | `serie`, `produitunique`, `collection`, `video` |
| `editorial_strip` | `video` |
| `showcases_strip`, `showcase_and_product_set_strip` | `section`, `collection` |
| `characters_strip_section` | `serie` (with `border_color`) |
| `strip_featured_landscape_large_banner/grid_section` (same block, `&type=banner`) | `collection`, `video`, `serie` |
| `promotional_cta`, `user_viewed_products_strip`, `user_favorite_products_strip` | empty without login → hide |

**Entry.** `{id, title, summary, type: {value}, media_group[0].media_item[]: {key, src}, extensions}`.
`extensions.analyticsCustomProperties` is analytics only. Navigation per type:

| `type.value` | key | goes to |
|---|---|---|
| `serie` | `extensions.root_product_slug` | product page (banner, informations, seasons, episodes) |
| `produitunique` | `root_product_slug`, plus `extensions.brightcove` | product page; directly playable |
| `video` | `extensions.brightcove.{video_id, ad_config_id}`, `root_product_slug`, `season_number`, `episode_number` | player |
| `collection` | `extensions.slug` | `pages/product-set/grid?slug=` |
| `section` | `extensions.slug` | `pages/showcase?slug=` (+ `/banner`, `/product-sets`) |
| `saison` | `root_product_slug`, `season_number` | `product/seasons` items → `pages/product/seasons/{n}/episodes` |

**Images.** `media_item.key` is `image_{ratio}_{W}x{H}` (ratios `16x9`, `2x3`,
`5x2`, `4x1`) or `logo`, `brand_logo`, `play_icon`, `affiliate_image_*`. Every
`src` goes through `https://api.pc-cms.tele.quebec/imageproxy/pipeline?quality=…&url=<original>&operations=[extract…, resize{width,height}]`,
so any size can be requested; prefer the listed TV sizes first.

**Product types.** `pages/product/informations` → `extensions.product_type`:
`SEASON` (series) or `MOVIE`. For a `MOVIE` the banner entry is a playable
`video` (`video_id: "ref:100695672"`, `duration` in seconds), `product/seasons`
returns an empty `entry[]`, and `pages/product/seasons/1/episodes` returns
**500 `text/plain` "Internal server error"** — never call it for movies, and
treat non-JSON error bodies as errors, not parse failures.

**Episodes.** `video` entries with `extensions.duration` (s), `season_number`,
`episode_number`, `chapter_markers` (play-next at the end), `play_next_feed_url`
(`…/tv/vod-play-next/…`), `rating_icon_url`, `subtitle_icon_url`.

**Live / EPG.** `schedule/telequebec` and `schedule/jeunesse` return one entry,
`live: true`, with the channel's Brightcove id and now/next fields:

```json
"brightcove": {"video_id": "6406690553112"}, "starts_at": "2026-12-08T17:00:08Z",
"content_title": "10 jours encore sans maman", "upnext_content_title": "Jette pas ça!",
"upnext_starts_at": "2026-12-08T18:44:36Z"
```
Live ids: Télé-Québec `6406690553112`, Télé-Québec jeunesse `6391090845112`.

## 2. Video – Brightcove

From `plugin_configurations.json` → `quick-brick-player-brightcove`:

```json
"account_id": "6150020952001",
"player_policy_key": "BCpkADawqM0w1m1ufE5W6Q3Wo4UPv0K45kK08VQTxOj08O2nLlz5-FayhFfHfoY2GM4pw_draCIuou9k9K14w2tK01Hr0z57SYcBR3qkHYLoOPXnsogaz0rhKr4jrXkpAXtkjWEa33-tFXUxt9Yv-dfgdhGvY2MaoNfqBQ",
"viewer_id": "quick-brick-login-flow.account_token",
"enable_ima": true
```

The player reads the video id from the feed entry's Brightcove extension
(decompiled Hermes, function 13697):

```js
r12 = r11.brightcove;          // entry.extensions.brightcove
r11['video_id'] = r0;
r7['brightcove'] = Object.assign({}, r12, r11);
```

→ Native playback on Fire TV (ExoPlayer/Media3 or the Brightcove Android SDK):

```
GET https://edge.api.brightcove.com/playback/v1/accounts/6150020952001/videos/{video_id}
Accept: application/json;pk=<player_policy_key>
```
`video_id` is either a numeric id or `ref:<Product.externalKey>` (the web player uses `ref:`).
Ads: Google IMA (client-side) + Brightcove SSAI (`ad_config_id`, see web §6).

### 2.1 Playback API probe (2026-12-08, from a US cloud container)

Evidence: `docs/api/brightcove/probe-2026-12-08.json` (redacted), produced by
`tools/brightcove_probe.py`.

- **VOD is geo-blocked outside Canada**: `ref:100771740` →
  `403 ACCESS_DENIED / CLIENT_GEO, "client_geo": "us"`, with or without
  `?ad_config_id=`. VOD source format, DRM and text tracks must be checked from
  Québec (Phase 2, on a device). Show a clear "only available in Canada" message
  for this error.
- **Live needs no token and is not geo-blocked at the API**: both channel ids
  return 200 anonymously. Sources: HLS (FairPlay / Widevine / PlayReady) and
  **DASH + Widevine** (`com.widevine.alpha`, license URL
  `https://license.live.brightcove.com/lic/wv?token=…` included in the
  response). Use DASH + Widevine with Media3 on Fire TV.
- **Do not send `ad_config_id` for live**: it makes the live request fail
  with `502 VIDEO_URLS_RETRIEVE_FAILURE`.
- The live DASH manifest downloads from the US (`200 application/dash+xml`),
  is `type="dynamic"`, 6 s segments, 30 s timeshift, video 360p/540p/720p
  (avc1, 30 fps), two French AAC audio tracks (probably one is described video).
  ContentProtection uses DASH 5th-edition `refId`/`ref`; Media3 1.11.1 resolves it
  (`core/player` `LiveManifestContractTest` parses the captured manifest).


## 3. Authentication – Auth0 (OIDC, PKCE)

`zapp_login_plugin_oauth_2_0`:

```json
"issuer": "https://telequebec.eu.auth0.com",
"clientId": "LVAmSJ3CG3DZR6laLORaRyph3FEOz1Pa",
"redirectUrl": "com.oauth2.telequebec://oauth",
"usePKCE": true, "useNonce": true
```

Access token is sent as `x-authentication-token`. Login is optional (favourites,
resume, profiles). For a Fire TV remote, a device-code flow is preferable:
Auth0 supports `POST https://telequebec.eu.auth0.com/oauth/device/code` **only if
the tenant enabled it for a client** — to be tested; otherwise the
`login-flow.applicaster.com` / `applicasterproxy.telequebec.tv/oauth/` pairing
used by Applicaster TV apps is the alternative.

## 4. Other services

| Service | URL / id |
|---|---|
| Chromecast receiver app id | `F6B441DE` |
| OneTrust CMP domain | `019bd813-1a68-7de3-9f08-f951ccabb234` |
| Applicaster telemetry | `https://track.applicaster.com/events/v1/`, `…/crashes/v1/` |
| Applicaster DI (device info) | `https://di.applicaster.com` |
| Network health check | `https://assets-production.applicaster.com/zapp/network_check/health.json` |

## 5. Native code notes

- DEX contains only Applicaster/RN/Brightcove/ExoPlayer libs + `tv/telequebec/BuildConfig`;
  no Télé-Québec-specific Java/Kotlin logic or URLs.
- Hermes bundle decompiled with `hermes-dec` (`hbc-decompiler`) → ~44 MB pseudo-JS;
  it holds the generic Quick Brick runtime, not TQ-specific endpoints (those come from §0 config).

---

## 6. Web app (telequebec.tv) – GraphQL

| | |
|---|---|
| URL | `https://api.pc-cms.tele.quebec/graphql` |
| Transport | `POST {query, variables}` or APQ `GET ?extensions={"persistedQuery":{"version":1,"sha256Hash":…}}&variables=…` (POST fallback on `PersistedQueryNotFound`) |
| Headers | `Content-Type: application/json`, `x-platform-type: WEB` |

```js
buildHeaders(e){return{"Content-Type":"application/json","x-platform-type":"WEB",...}}
```

Root fields seen: `globalSearch`, `searchPage`, `channelBySlug`; page queries run
server-side. All 39 GraphQL documents shipped to the browser:
[`web-graphql-documents.graphql`](./web-graphql-documents.graphql).
Key model: `Product{id, contentId, externalKey, slug, title, duration,
seasonNumber, episodeNumber, mediaType, collection, season, viewedProgress,
nextViewableProduct, image(type,size)}`; `Channel{brightcoveAccountId,
brightcovePlayerId, brightcoveMediaId, ssaiConfigIdWeb, dailyPrograms(scheduleDate)}`.

Player (`assets/blocks-*.js`):
```js
block:{mediaId:c?.externalKey??"",playerId:v?m:d??null,ssaiConfigId:v?null:u??null,...}
a.jsx(Go,{accountId:"6150020952001",adConfigId:d,playerId:c??"",videoId:`ref:${o}`,...})
// live: videoId = channel.brightcoveMediaId + data-live-playback-token (server-generated)
```

Images: `https://api.pc-cms.tele.quebec/imageproxy/pipeline?quality=90&url=<asset>&operations=[{"params":{"width":W,"height":H}}]`.

Web BFF routes (cookie session, web-only): `/api/strip-products`,
`/api/product-set-items`, `/api/quick-search`, `/api/update-viewed-product-position`
(`{productId,timestamp}`), `/api/favorite-toggle`, `/api/track-event`,
`/auth/{login,callback,token-exchange,logout}`.

## 7. Open items / next steps

Resolved 2026-12-08 (§1.1, §2.1): response shapes, TV flavour and headers
(`signedDeviceInfoToken` not needed, `platform` ignored), live playback without
a token, auth not needed (no-login decision).

1. VOD playback from Canada: source types, Widevine or clear, text tracks
   (WebVTT?), described-video audio, SSAI behaviour (Phase 2, real Fire TV in Québec).
2. Which of the two live audio tracks is described video (labels/roles in the
   manifest or the HLS variant).
3. ~~`play_next_feed_url` / `trailer_feed_url` mapping~~ — done in Phase 3
   (`CatalogRepository.playNext` / `trailer`; chapter `play_next` gives the
   up-next time).
