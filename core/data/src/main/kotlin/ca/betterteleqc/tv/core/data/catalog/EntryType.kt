package ca.betterteleqc.tv.core.data.catalog

/*
 * Applicaster DTOs → domain, split by subject (TileMappers, ArtworkMappers, RailMappers, ProductMappers,
 * LiveMappers). Rules (see docs/api/ENDPOINTS.md §1.1):
 * - an entry the app cannot navigate from (unknown type, missing slug/video id, no title) is dropped, not fatal;
 * - CMS strings are trimmed and blanks become null ("Parcourir ", " En vedette");
 * - an untitled collection ending a rail is its "Voir tout" link (Rail.seeAll), not a card;
 * - showcase tabs (`onglet-section*`) are ShowcaseTabs, never cards;
 * - nothing here is localised: numbers stay numbers, the UI formats "S2 Épisode 3".
 */

/** CMS entry types (`type.value`). */
internal object EntryType {
    const val SERIES = "serie"
    const val MOVIE = "produitunique"
    const val VIDEO = "video"
    const val COLLECTION = "collection"
    const val SECTION = "section"
    const val SEASON = "saison"
    const val TAB = "onglet-section"
    const val FEATURED_TAB = "onglet-section-en-vedette"
}

/** Trimmed, or null when blank. */
internal fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
