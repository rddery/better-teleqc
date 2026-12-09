package ca.betterteleqc.tv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.MaterialTheme
import ca.betterteleqc.tv.core.model.Artwork
import ca.betterteleqc.tv.core.model.AspectRatio
import ca.betterteleqc.tv.core.model.url
import coil3.compose.AsyncImage

/**
 * A network image on a neutral placeholder (also what shows when [url] is null or fails). Loading goes through
 * the app's singleton Coil loader; tests swap it for a fake (see `FakeImagesRule` in `:core:testing`).
 */
@Composable
fun RemoteImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

/**
 * The URL to load for a slot [width] wide in [ratio], sized for the screen density (never the 1920 px original
 * for a card). Falls back to another crop when the CMS has none in [ratio]: a poster slot shows the landscape
 * image rather than nothing.
 */
@Composable
fun Artwork.urlFor(
    ratio: AspectRatio,
    width: Dp,
): String? {
    val px = with(LocalDensity.current) { width.roundToPx() }
    return url(ratio, px)
        ?: FallbackOrder.firstNotNullOfOrNull { other -> url(other, px) }
        ?: square
}

private val FallbackOrder = listOf(AspectRatio.Landscape, AspectRatio.Wide, AspectRatio.Poster, AspectRatio.Banner)
