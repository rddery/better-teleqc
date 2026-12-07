# Télé-Québec – backend endpoints (reverse-engineering notes)

Snapshot: 2026-12-07. Source: static analysis of the public web app
`https://telequebec.tv` (React Router v7 / Remix SSR, build manifest
`/assets/manifest-4081fd9a.js`). The Android app (`tv.telequebec`, current
Play Store version 4.0.9) has **not** been decompiled yet — see "Open items".

Both clients are backed by the same CMS (`pc-cms.tele.quebec`) and the same
Brightcove account, so everything below is expected to apply to a Fire TV
client, modulo the `x-platform-type` header and per-platform SSAI config ids.

## 1. Content API – GraphQL

| | |
|---|---|
| URL | `https://api.pc-cms.tele.quebec/graphql` |
| Transport | `POST {query, variables, extensions}` **or** Automatic Persisted Queries via `GET ?extensions={"persistedQuery":{"version":1,"sha256Hash":"<sha256(query)>"}}&variables=…` (falls back to POST on `PersistedQueryNotFound`) |
| Headers | `Content-Type: application/json`, `x-platform-type: WEB` (Android app presumably sends another value) |
| CDN | CloudFront (client logs `x-amz-cf-id`, `x-cache`, `x-request-id`) |

Client implementation (from `assets/client-BYPPY9Ms.js`):

```js
buildHeaders(e){return{"Content-Type":"application/json","x-platform-type":"WEB",...}}
executePersistedQueryRequest(e,t,r){const a=await u(e),n={persistedQuery:{version:p,sha256Hash:a}};...
  return s.errors?.[0]?.message==="PersistedQueryNotFound" ? this.executeStandardRequest(...) : ...
```

### Known root fields

| Root field | Used by | Notes |
|---|---|---|
| `globalSearch(query, resultDefinitions:[{resultsType: ROOT_PRODUCTS\|PLAYABLE_EPISODES, size}])` | `WebQuickGlobalSearch` | returns `Product` / `ProductSet` entries + pagination `metadata` |
| `searchPage(keywords, resultDefinitions)` | `WebSearchPage` | page made of blocks |
| `channelBySlug(slug)` | `WebChannelListItem` | live channels |
| page queries (home, `/parcourir`, `/contenu/:slug`, player…) | server-side loaders | query text not shipped to browser; only their fragments are (below) |

Full query/fragment text (39 documents) extracted verbatim:
[`web-graphql-documents.graphql`](./web-graphql-documents.graphql).

### Domain model (from fragments)

- **Page → `blocks[]`** (“Artisan blocks”), each with `id`, `blockType`,
  `blockConfiguration`. Block types seen: `PROMOTIONAL_BANNER`, `STRIP`,
  `SHOWCASES_STRIP`, `EDITORIAL_STRIP`, `TOPS`, `USER_FAVORITE_PRODUCTS_STRIP`,
  `USER_VIEWED_PRODUCTS_STRIP`, `PROMOTIONAL_CTA`, `DYNAMIC_ADS`,
  `PAGE_META_DATA`, plus `ArtisanBlocksVideoPlayer`, `ArtisanBlocksLivePlayer`,
  `ArtisanBlocksSchedule`, `ProductSetGrid`, `ProductBanner`, …
- **Product**: `id, contentId, externalKey, slug, title, summary, duration,
  seasonNumber, episodeNumber, mediaType (EPISODE/MOVIE/EXTRA/TRAILER/PODCAST),
  productType, brand (TELEQUEBEC/JEUNESSE/LAFAB…), collection{slug,title},
  season, rating, genres, persons(feature: ACTOR|DIRECTOR|…),
  viewedProgress{timestamp}, nextViewableProduct, available,
  availableSubtitleLanguagesForVod, videoDescriptionAvailableForVod`
- **Images**: `image(type: LANDSCAPE_WITHOUT_LOGO_IMAGE|LANDSCAPE_IMAGE|…, size:{width})`
  → `{url, alternateText}`; URLs go through the image proxy (§3).
- **Channel**: `brightcoveAccountId, brightcovePlayerId, brightcoveMediaId,
  ssaiConfigIdWeb, activeLinearProgram{startsAt,endsAt,product}`,
  `dailyPrograms(scheduleDate, hoursOffset)` = EPG.

## 2. Video – Brightcove

Account id is hard-coded: **`6150020952001`**.

**VOD** (`ArtisanBlocksVideoPlayer`, `assets/blocks-Cm47mFyX.js`):

```js
block:{mediaId:c?.externalKey??"",playerId:v?m:d??null,ssaiConfigId:v?null:u??null,...}
a.jsx(Go,{accountId:"6150020952001",adConfigId:d??void 0,playerId:c??"",videoId:`ref:${o}`, ...})
```

→ Brightcove video = `ref:<Product.externalKey>`, player =
`blockConfiguration.playerId` (`podcastPlayerId` for podcasts), SSAI ad config
= `blockConfiguration.ssaiConfigId`. Playback API for a native player:
`https://edge.api.brightcove.com/playback/v1/accounts/6150020952001/videos/ref:<externalKey>[?ad_config_id=…]`
with the player's `policyKey` (from `https://players.brightcove.net/6150020952001/<playerId>_default/config.json`).
*(Native-player URL pattern is standard Brightcove — not yet verified live.)*

**Live** (`ArtisanBlocksLivePlayer`, route `/en-direct/:channelSlug?`):

```js
p=f=>a.jsx(Go,{videoId:i /*brightcoveMediaId*/,accountId:r,playerId:s,adConfigId:o /*ssaiConfigIdWeb*/,livePlaybackToken:f, ...})
v=T=>{r&&T.setAttribute("data-live-playback-token",r)}
```

→ the live stream needs a `livePlaybackToken`, produced by the **server-side**
route loader (not visible in the client bundle). How the Android app gets it is
a key open question.

## 3. Image proxy

`https://api.pc-cms.tele.quebec/imageproxy/pipeline?quality=90&url=<encoded asset url>&operations=[{"params":{"width":W,"height":H},...}]`
Source assets: `https://uploaded-assets.pc-cms.tele.quebec/...`

## 4. Web BFF routes (telequebec.tv, cookie session — web only)

Useful to see behaviour; a Fire TV app would call the GraphQL API directly instead.

| Route | Method | Params / body |
|---|---|---|
| `/api/strip-products` | GET | `strategy`, `slug` or `id` → `{entries}` |
| `/api/product-set-items` | GET | `page`, `limit`, `slug` or `id` → `{paginatedItems:{entries,metadata}}` |
| `/api/quick-search` | GET | `query` |
| `/api/update-viewed-product-position` | POST json | `{productId, timestamp}` (resume points) |
| `/api/favorite-toggle` | POST form | `productId`, `intent=create\|delete` |
| `/api/favorite-product-ids`, `/api/product-favorited`, `/api/favorites-grid` | GET | favourites |
| `/api/user-viewed-products-strip`, `/api/user-favorite-products-strip` | GET | personalised strips |
| `/api/track-event` | POST json | `{eventName, payload}` analytics |
| `/api/update-last-interaction` | POST | heartbeat every 30 s |
| `/api/locales/:lang` | GET | i18n strings |
| `/auth/login`, `/auth/callback`, `/auth/token-exchange`, `/auth/logout`, `/auth/back-channel-logout` | | OIDC flow; account flags show **Auth0** (`isAuth0Account`) plus a migration banner to a new provider |

Page routes: `/`, `/parcourir`, `/favoris`, `/en-direct/:channelSlug?`,
`/recherche?keywords=`, `/contenu/:rootProductSlug`, `/jouer/:rootProductSlug`,
`/qui-regarde` (profiles), `/mon-compte/...`, `sitemap-index.xml`, `/sitemaps/:file`.

## 5. Open items

1. **Get the Android APK** (`tv.telequebec` 4.0.9) and decompile it (jadx) to confirm:
   - `x-platform-type` value(s) for ANDROID / ANDROID_TV and the platform-specific SSAI field (`ssaiConfigIdAndroid…`?)
   - how the app gets `livePlaybackToken` and auth tokens (Auth0 device flow?)
   - the persisted-query hashes / full page queries the app uses (e.g. home page by slug)
2. Live-test the GraphQL API (introspection may be disabled; APQ hashes may be allow-listed).
