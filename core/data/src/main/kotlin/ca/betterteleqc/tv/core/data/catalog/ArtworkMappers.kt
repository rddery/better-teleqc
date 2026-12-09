package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.model.Artwork
import ca.betterteleqc.tv.core.model.AspectRatio
import ca.betterteleqc.tv.core.model.Image
import ca.betterteleqc.tv.core.network.applicaster.MediaGroupDto

private val SizedImageKey = Regex("""image_(\d+x\d+)_(\d+)x(\d+)""")
private val AffiliateKey = Regex("""affiliate_image_(\d+)x(\d+)""")

/** `image_{ratio}_{W}x{H}` renditions grouped by ratio, smallest first; `image`, `logo` and `brand_logo` as is. */
internal fun List<MediaGroupDto>.toArtwork(): Artwork {
    val items = flatMap { it.mediaItem }.filter { !it.key.isNullOrBlank() && !it.src.isNullOrBlank() }
    val renditions =
        items
            .mapNotNull { item ->
                val (ratioKey, width, height) =
                    SizedImageKey.matchEntire(item.key.orEmpty())?.destructured
                        ?: return@mapNotNull null
                AspectRatio.fromKey(ratioKey)?.let { it to Image(item.src.orEmpty(), width.toInt(), height.toInt()) }
            }.groupBy({ it.first }, { it.second })
            .mapValues { (_, images) -> images.sortedBy { it.width } }

    fun src(key: String) = items.firstOrNull { it.key == key }?.src
    return Artwork(renditions = renditions, logo = src("logo"), brandLogo = src("brand_logo"), square = src("image"))
}

/** Sponsor logos of a rail (`affiliate_image_{W}x{H}`), smallest first. */
internal fun List<MediaGroupDto>.affiliateLogos(): List<Image> =
    flatMap { it.mediaItem }
        .mapNotNull { item ->
            val (width, height) = AffiliateKey.matchEntire(item.key.orEmpty())?.destructured ?: return@mapNotNull null
            item.src.clean()?.let { Image(it, width.toInt(), height.toInt()) }
        }.sortedBy { it.width }
