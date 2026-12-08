# Télé-Québec Zapp config — google_play 4.0.9

## Screen data sources
- [general_content] Jeunesse / grid-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product-set/grid?slug={{slug}}
- [general_content] Menu Legal Corpo / list-qb: https://mocki.io/v1/d7f3e29f-424c-4536-b929-3ec9cd513d4e
- [general_content] Search Fallback / group-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product-set/grid?slug=succes-quebecois
- [qb_search_screen] Search in nav top / <screen>: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/search?q={{query}}
- [qb_search_screen] Search in nav top / group-qb: https://api-qa.pc-cms.tele.quebec/api/applicaster/v1/tv/search?q={{query}}
- [general_content] Parcourir (smart screen) / quick-brick-smart-component: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/parcourir
- [quick-brick-tabs] Sections onglet entete / <screen>: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/showcase/product-sets?slug={{slug}}
- [quick-brick-tabs] Sections onglet entete / hero-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/showcase/banner?slug={{slug}}
- [general_content] Jeunesse vedette / quick-brick-smart-component: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/showcase?slug=jeunesse
- [general_content] Sections vedette / quick-brick-smart-component: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/showcase?slug={{slug}}
- [quick-brick-tabs] Jeunesse onglets et entete / <screen>: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/showcase/product-sets?slug=jeunesse
- [quick-brick-tabs] Jeunesse onglets et entete / hero-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/showcase/banner?slug=jeunesse
- [general_content] En direct / group-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/schedule/telequebec
- [general_content] En direct / list-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/schedule/telequebec
- [general_content] En direct / group-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/schedule/jeunesse
- [general_content] En direct / list-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/schedule/jeunesse
- [general_content] Saison contenu / list-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product/seasons/{{seasonNumber}}/episodes?rootProductSlug={{rootProductSlug}}
- [general_content] Saison contenu / group-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product/recommendations?rootProductSlug={{rootProductSlug}}
- [general_content] Saison contenu / group-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product/informations?rootProductSlug={{rootProductSlug}}
- [general_content] Saison contenu / group-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product/informations?rootProductSlug={{rootProductSlug}}
- [general_content] Saison contenu / group-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product/informations?rootProductSlug={{rootProductSlug}}
- [general_content] Produit unique page / group-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product/banner?rootProductSlug={{rootProductSlug}}
- [general_content] Produit unique page / group-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product/recommendations?rootProductSlug={{rootProductSlug}}
- [general_content] Produit unique page / group-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product/informations?rootProductSlug={{rootProductSlug}}
- [general_content] Produit unique page / group-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product/informations?rootProductSlug={{rootProductSlug}}
- [general_content] Produit unique page / group-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product/informations?rootProductSlug={{rootProductSlug}}
- [general_content] Home smart / horizontal_list_qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/home/promotional-banner
- [general_content] Home smart / quick-brick-smart-component: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/home
- [general_content] Message – Mise à jour / group-qb: https://static.web-prod.telequebec.tv/applicaster/mobile-message-maj.json
- [general_content] Sections contenu des onglets / grid-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product-set/grid?slug={{slug}}
- [quick-brick-tabs] Saison onglet entete / <screen>: https://api.pc-cms.tele.quebec/api/applicaster/v1/product/seasons?rootProductSlug={{root_product_slug}}
- [quick-brick-tabs] Saison onglet entete / group-qb: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product/banner?rootProductSlug={{rootProductSlug}}
- [general_content] Collection (smart screen) / quick-brick-smart-component: https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product-sets?slug={{slug}}

## content_types → screen
- video: 72b59b8f-e7eb-40f5-a448-464268820917
- produitunique: aaeee2a3-a391-4dc2-8339-5cc409172218
- onglet-section: d950f5e8-4a17-4249-8286-0ec71d51318b
- section: e2c175ac-6a95-4422-b82c-9edc5a23c592
- collection: 849b52fe-9363-4c9a-938e-d9861a867def
- serie: 8c9bb6b3-e12c-4f34-bd1a-23d462190d69
- saison: fdb993cc-70a7-4136-a724-9e1c21442b93
- onglet-section-en-vedette: cd421055-2e0a-4c6e-a56d-6926825d9189
- info: 5b05c4db-06ea-4662-b035-ae5f6c59b463

## Data source providers (header/context mapping)
- GET https://api-staging.pc-cms.tele.quebec/api/applicaster/v1/mobile/pages/product/seasons/1/episodes?rootProductSlug=epique  []
- GET https://applicaster.telequebec.tv/api/json/  []
- POST https://applicaster.telequebec.tv/api/Favorites/  [quick-brick-login-flow.access_token→header:x-authentication-token]
- GET https://api-qa.pc-cms.tele.quebec/api/applicaster/v1/  [platform→header:platform, languageLocale→header:languageLocale]
- GET https://static.web-prod.telequebec.tv/applicaster/  []
- GET https://api.pc-cms.tele.quebec/api/applicaster/v1/  [platform→header:platform, languageLocale→header:languageLocale, quick-brick-login-flow.access_token→header:x-authentication-token]
- GET https://api-staging.pc-cms.tele.quebec/api/applicaster/v1/tv/  [quick-brick-login-flow.access_token→header:x-authentication-token]
- GET https://api.pc-cms.tele.quebec/api/applicaster/v1/mobile/  [platform→header:platform, languageLocale→header:languageLocale, quick-brick-login-flow.access_token→header:x-authentication-token]
- GET https://api-qa.pc-cms.tele.quebec/api/applicaster/v1/tv/  [platform→header:platform, languageLocale→header:languageLocale]
- GET https://api-qa.pc-cms.tele.quebec/api/applicaster/v1/mobile/  [platform→header:platform, languageLocale→header:languageLocale]
- GET https://api-staging.pc-cms.tele.quebec/api/applicaster/v1/  [quick-brick-login-flow.access_token→header:x-authentication-token]
- GET https://api-staging.pc-cms.tele.quebec/api/applicaster/v1/mobile/  [quick-brick-login-flow.access_token→header:x-authentication-token]
- POST https://api.pc-cms.tele.quebec/api/applicaster/v1/events  [quick-brick-login-flow.access_token→header:x-authentication-token]
- GET https://sso-stag.telequebec.tv/  []
- POST https://applicasterproxy.web-stag.telequebec.tv/oauth/  []
- GET https://api-staging.pc-cms.tele.quebec/api/applicaster/v1/account/  [quick-brick-login-flow.access_token→header:x-authentication-token, user_account.profile_id→header:x-profile-id]
- POST https://api-staging.pc-cms.tele.quebec/api/applicaster/v1/events  [quick-brick-login-flow.access_token→header:x-authentication-token]
- POST https://applicasterproxy.telequebec.tv/oauth/  []
- GET https://api.pc-cms.tele.quebec/api/applicaster/v1/tv/  [platform→header:platform, languageLocale→header:languageLocale, signedDeviceInfoToken→header:signedDeviceInfoToken, quick-brick-login-flow.access_token→header:x-authentication-token]
- GET https://api-uat.pc-cms.tele.quebec/api/applicaster/v1/  []
- POST https://applicasterproxy.web-stag.telequebec.tv/logout/  []
- POST https://applicasterproxy.telequebec.tv/logout/  []

## Plugin settings
- zapp_login_plugin_oauth_2_0: {"usePKCE": true, "clientId": "LVAmSJ3CG3DZR6laLORaRyph3FEOz1Pa", "useNonce": true, "redirectUrl": "com.oauth2.telequebec://oauth", "issuer": "https://telequebec.eu.auth0.com", "extract_token_claims_to_storage": false, "extract_id_token_claims_to_storage": true}
- open-modal-bottom-sheet-cell-action: {"modal_bottom_sheet_title_data_key": "title", "modal_bottom_sheet_summary_data_key": "summary"}
- QuickBrickPlayerPlugin: {"audio_player_image_key": "image_base"}
- QuickBrickPlayNextOverlay: {"image_thumbnail_key": "image_16x9_400x225"}
- continue-watching: {"image_asset_key": "image_base"}
- offline-content-button: {"feed_image_key_name": "image_base"}
- applicaster-cmp-onetrust: {"domain_identifier": "019bd813-1a68-7de3-9f08-f951ccabb234", "sdk_url": "202409.1.0"}
- xray_logging_plugin: {"audience_tracker_url": "https://track.applicaster.com/events/v1/", "crash_tracker_url": "https://track.applicaster.com/crashes/v1/"}
- di_manager_call: {"di_server_url": "https://di.applicaster.com"}
- quick-brick-chromecast-action: {"chromecast_app_id": "F6B441DE"}
- quick-brick-player-brightcove: {"account_id": "6150020952001", "player_policy_key": "BCpkADawqM0w1m1ufE5W6Q3Wo4UPv0K45kK08VQTxOj08O2nLlz5-FayhFfHfoY2GM4pw_draCIuou9k9K14w2tK01Hr0z57SYcBR3qkHYLoOPXnsogaz0rhKr4jrXkpAXtkjWEa33-tFXUxt9Yv-dfgdhGvY2MaoNfqBQ"}
