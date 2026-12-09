package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.model.Credit
import ca.betterteleqc.tv.core.model.ProductInfo
import ca.betterteleqc.tv.core.model.ProductKind
import ca.betterteleqc.tv.core.model.Season
import ca.betterteleqc.tv.core.network.applicaster.EntryDto
import ca.betterteleqc.tv.core.network.applicaster.FeedDto
import ca.betterteleqc.tv.core.network.applicaster.InformationExtensionsDto

/** Seasons in ascending order (the CMS lists the latest first). */
internal fun FeedDto<EntryDto>.toSeasons(): List<Season> =
    entry
        .filter { it.type?.value == EntryType.SEASON }
        .mapNotNull { season ->
            season.extensions.seasonNumber?.let { number ->
                Season(
                    number = number,
                    title =
                        season.title.clean() ?: "Saison $number",
                )
            }
        }.distinctBy { it.number }
        .sortedBy { it.number }

internal fun InformationExtensionsDto.productKind(): ProductKind? =
    when (productType.clean()?.uppercase()) {
        "MOVIE" -> ProductKind.Movie
        "SEASON" -> ProductKind.Series
        else -> null
    }

/**
 * Credits arrive pre-labelled ("Réalisation : Brian Desgagné"); empty ones are "". The banner's genres, rating
 * and year are structured, so they win over the display strings.
 */
internal fun InformationExtensionsDto.toProductInfo(
    bannerGenres: List<String>,
    bannerRating: String?,
    bannerYear: Int?,
): ProductInfo {
    val credits =
        listOf(
            hosts,
            directors,
            actors,
            screenwriters,
            producers,
            productionCompany,
            productionCountry,
            target,
            themes,
            adviceSupplements,
        ).mapNotNull { it?.toCredit() }
    return ProductInfo(
        credits = credits,
        genres =
            bannerGenres.ifEmpty {
                genres
                    ?.toCredit()
                    ?.value
                    ?.split(',')
                    ?.mapNotNull { it.clean() }
                    .orEmpty()
            },
        rating = bannerRating.clean() ?: rating?.toCredit()?.value,
        productionYear = bannerYear ?: productionYear?.toCredit()?.value?.toIntOrNull(),
        hasDescribedVideo = describedVideoAvailable == true,
    )
}

private fun String.toCredit(): Credit? {
    val label = substringBefore(':', missingDelimiterValue = "").clean()
    val value = substringAfter(':', missingDelimiterValue = this).clean() ?: return null
    return Credit(label = label.orEmpty(), value = value)
}
