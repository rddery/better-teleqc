package ca.betterteleqc.tv.core.model

/** Aspect ratios the CMS crops images to (`image_{ratio}_{W}x{H}` keys). */
enum class AspectRatio(
    val key: String,
) {
    Landscape("16x9"),
    Poster("2x3"),
    Wide("5x2"),
    Banner("4x1"),
    ;

    val width: Int get() = key.substringBefore('x').toInt()
    val height: Int get() = key.substringAfter('x').toInt()

    companion object {
        fun fromKey(key: String): AspectRatio? = entries.firstOrNull { it.key == key }
    }
}

/** One rendition the CMS lists for an image. [url] usually goes through the resizing image proxy. */
data class Image(
    val url: String,
    val width: Int,
    val height: Int,
)

/**
 * All the images of a card, show or section. [renditions] lists, per ratio, the sizes the CMS offers,
 * smallest first. [square] is the unsized `image` key used by character tiles.
 */
data class Artwork(
    val renditions: Map<AspectRatio, List<Image>> = emptyMap(),
    val logo: String? = null,
    val brandLogo: String? = null,
    val square: String? = null,
) {
    val isEmpty: Boolean get() = renditions.isEmpty() && logo == null && brandLogo == null && square == null

    companion object {
        val None = Artwork()
    }
}
