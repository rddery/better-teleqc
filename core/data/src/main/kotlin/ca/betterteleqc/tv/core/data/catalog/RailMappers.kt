package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.model.Banner
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.Rail
import ca.betterteleqc.tv.core.model.RailStyle
import ca.betterteleqc.tv.core.model.ShowcaseTab
import ca.betterteleqc.tv.core.model.Sponsor
import ca.betterteleqc.tv.core.model.TilePage
import ca.betterteleqc.tv.core.network.applicaster.EntryDto
import ca.betterteleqc.tv.core.network.applicaster.FeedDto

/**
 * `preset_name` → style; null means "do not show this block". The promotional CTA and the personal blocks
 * (`user_viewed_products_strip`, `user_favorite_products_strip`) only have content for a logged-in account; the
 * app has no login and shows its own on-device rails instead (see [localRails]).
 */
internal fun railStyleOf(preset: String?): RailStyle? {
    val name = preset.orEmpty().removeSuffix("_section")
    return when {
        name in LoginOnlyPresets -> null
        name.startsWith("strip_featured") -> RailStyle.Featured
        name == "strip_portrait" -> RailStyle.Posters
        name == "strip_landscape_large" -> RailStyle.LandscapeLarge
        name == "editorial_strip" -> RailStyle.Editorial
        name == "showcases_strip" || name == "showcase_and_product_set_strip" -> RailStyle.Sections
        name.startsWith("characters_strip") -> RailStyle.Characters
        // strip_landscape_medium and any preset the app does not know yet: a plain landscape rail.
        else -> RailStyle.LandscapeMedium
    }
}

private val LoginOnlyPresets = setOf("promotional_cta", "user_viewed_products_strip", "user_favorite_products_strip")

/** A rail, or null if none of its entries is a card. */
internal fun FeedDto<EntryDto>.toRail(
    fallbackId: String,
    style: RailStyle,
    header: Banner? = null,
): Rail? {
    val tiles = toTiles()
    if (tiles.isEmpty()) return null
    return Rail(
        id = id.clean() ?: fallbackId,
        title = title.clean().orEmpty(),
        style = style,
        tiles = tiles,
        header = header,
        sponsor = sponsor(),
        seeAll = seeAll(),
    )
}

private fun FeedDto<EntryDto>.sponsor(): Sponsor? {
    val label = extensions?.affiliateLabel.clean()
    val logos = mediaGroup.affiliateLogos()
    return if (label != null && logos.isNotEmpty()) Sponsor(label, logos) else null
}

private fun FeedDto<EntryDto>.seeAll(): Destination.ProductSet? =
    entry
        .firstOrNull { it.type?.value == EntryType.COLLECTION && it.title.clean() == null }
        ?.extensions
        ?.slug
        .clean()
        ?.let(Destination::ProductSet)

/**
 * First entry of a banner feed: the `&type=banner` half of a featured block (a collection without slug that heads
 * the grid below it) or `pages/showcase/banner` (the section itself, with its logo).
 */
internal fun FeedDto<EntryDto>.toBanner(): Banner? {
    val banner = entry.firstOrNull()
    val bannerTitle = banner?.title.clean() ?: title.clean()
    if (banner == null || bannerTitle == null) return null
    return Banner(
        title = bannerTitle,
        summary = banner.summary.clean(),
        artwork = banner.mediaGroup.toArtwork(),
        actionLabel = banner.extensions.detailsButtonLabel.clean(),
    )
}

internal fun FeedDto<EntryDto>.toTilePage(): TilePage =
    TilePage(title = title.clean().orEmpty(), tiles = toTiles(), nextUrl = next.clean())

private val TabTypes = setOf(EntryType.TAB, EntryType.FEATURED_TAB)

internal fun FeedDto<EntryDto>.toShowcaseTabs(): List<ShowcaseTab> =
    entry.mapNotNull { tab ->
        val kind = tab.type?.value
        val slug = tab.extensions.slug.clean()
        val title = tab.title.clean()
        if (kind in TabTypes && slug != null && title != null) {
            ShowcaseTab(title = title, slug = slug, isFeatured = kind == EntryType.FEATURED_TAB)
        } else {
            null
        }
    }
