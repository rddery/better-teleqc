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

Responses are expected to be standard Applicaster feeds (JSON Feed-like:
`entry[]` with `id`, `title`, `type.value` → one of the `content_types` below,
`media_group` images, `content`, `extensions`) — inferred from the Quick Brick
runtime, not yet observed. Content types → screens: `video`, `serie`, `saison`,
`collection`, `section`, `onglet-section`, `onglet-section-en-vedette`,
`produitunique`, `info`.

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

1. Capture real responses of `applicaster/v1/tv/*` and `mobile/*` (shape of
   `entry`, `extensions.brightcove`, images, pagination) and of `schedule/*`.
2. Confirm the `platform` header value expected for TV (`amazon` / `android_tv`)
   and whether `signedDeviceInfoToken` is required.
3. Check whether the live channels need a playback token (web: `livePlaybackToken`)
   and where the app gets it.
4. Decide auth for Fire TV (Auth0 device flow vs Applicaster pairing).
