package ca.betterteleqc.tv.core.designsystem

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ca.betterteleqc.tv.core.model.AspectRatio
import ca.betterteleqc.tv.core.model.RailStyle

/**
 * Card sizes on the 960 dp wide canvas (864 dp inside the safe area): a rail shows ~4 landscape, ~3 large
 * landscape, ~6 posters or 2 editorial cards, with the next one peeking in to show the rail scrolls.
 */
enum class TileFormat(
    val width: Dp,
    /** Image crop; null for round character portraits. */
    val ratio: AspectRatio?,
) {
    Landscape(196.dp, AspectRatio.Landscape),
    LandscapeLarge(268.dp, AspectRatio.Landscape),
    Poster(132.dp, AspectRatio.Poster),
    Editorial(412.dp, AspectRatio.Landscape),
    Character(112.dp, null),
    ;

    /** width / height of the image card. */
    val aspect: Float get() = ratio?.let { it.width.toFloat() / it.height } ?: 1f

    val height: Dp get() = width / aspect

    companion object {
        fun of(style: RailStyle): TileFormat =
            when (style) {
                RailStyle.Posters, RailStyle.Favorites -> Poster
                RailStyle.LandscapeLarge, RailStyle.Featured -> LandscapeLarge
                RailStyle.Editorial -> Editorial
                RailStyle.Characters -> Character
                RailStyle.LandscapeMedium, RailStyle.Sections, RailStyle.ContinueWatching -> Landscape
            }
    }
}
