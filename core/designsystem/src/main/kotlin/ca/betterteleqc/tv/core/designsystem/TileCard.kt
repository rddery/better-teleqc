package ca.betterteleqc.tv.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.StandardCardContainer
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.model.AspectRatio
import ca.betterteleqc.tv.core.model.Tile
import kotlin.math.roundToInt

/**
 * The card for any [Tile]: image (cropped for [format]), focus scale and border, optional badge and progress
 * bar, title and subtitle underneath. The whole card is one focus target; its accessibility label is the title.
 */
@Composable
fun TileCard(
    tile: Tile,
    format: TileFormat,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
) {
    val shape = format.shape()
    StandardCardContainer(
        // The focus target is the image card; scrolling the whole container into view keeps the title under a
        // focused card visible at the bottom of the screen.
        modifier = modifier.width(format.width).bringIntoViewOnFocus(),
        imageCard = { interactionSource ->
            Card(
                onClick = onClick,
                interactionSource = interactionSource,
                shape = CardDefaults.shape(shape),
                scale = CardDefaults.scale(focusedScale = FocusStyle.CARD_SCALE),
                border = tileBorder(shape, tile.accentColor?.toColorOrNull()),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(format.aspect)
                        .semantics { contentDescription = tile.accessibilityLabel() },
            ) {
                TileArtwork(tile, format)
            }
        },
        title = {
            if (showTitle) {
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (format == TileFormat.Character) TextAlign.Center else TextAlign.Start,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.s),
                )
            }
        },
        subtitle = {
            val subtitle = tile.subtitle
            if (showTitle && subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (format == TileFormat.Character) TextAlign.Center else TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    )
}

/** Last card of a rail that has more: same size as its neighbours, opens the full grid. */
@Composable
fun SeeAllCard(
    format: TileFormat,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = format.shape()
    Card(
        onClick = onClick,
        shape = CardDefaults.shape(shape),
        scale = CardDefaults.scale(focusedScale = FocusStyle.CARD_SCALE),
        border = tileBorder(shape, accent = null),
        colors =
            CardDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedContainerColor = MaterialTheme.colorScheme.primary,
            ),
        modifier = modifier.width(format.width).aspectRatio(format.aspect),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = stringResource(R.string.ds_see_all), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun TileArtwork(
    tile: Tile,
    format: TileFormat,
) {
    Box(Modifier.fillMaxSize()) {
        val url = tile.artwork.urlFor(format.ratio ?: AspectRatio.Landscape, format.width)
        RemoteImage(
            url = if (format == TileFormat.Character) tile.artwork.square ?: url else url,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        tile.badge?.let { badge -> Badge(badge, Modifier.align(Alignment.TopStart).padding(Spacing.s)) }
        tile.progress?.let { progress -> ProgressBar(progress, Modifier.align(Alignment.BottomStart)) }
    }
}

/** Small label on top of the image ("Nouveau"). */
@Composable
fun Badge(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
        maxLines = 1,
        modifier =
            modifier
                .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall)
                .padding(horizontal = Spacing.s, vertical = 2.dp),
    )
}

/** Watched fraction along the bottom edge of a card. */
@Composable
fun ProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val fraction = progress.coerceIn(0f, 1f)
    val label = stringResource(R.string.ds_progress, (fraction * PERCENT).roundToInt())
    Box(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .background(TeleQcPalette.Scrim)
            .semantics { contentDescription = label },
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

private const val PERCENT = 100

@Composable
private fun TileFormat.shape(): Shape = if (this == TileFormat.Character) CircleShape else MaterialTheme.shapes.medium

@Composable
private fun tileBorder(
    shape: Shape,
    accent: Color?,
) = CardDefaults.border(
    border =
        accent?.let { Border(BorderStroke(2.dp, it), shape = shape) }
            ?: Border.None,
    focusedBorder = Border(BorderStroke(FocusStyle.borderWidth, TeleQcPalette.Focus), shape = shape),
)

private fun Tile.accessibilityLabel(): String = listOfNotNull(title, subtitle).joinToString(", ")

/** `#7A59DA` → colour; null for anything else. */
internal fun String.toColorOrNull(): Color? =
    removePrefix("#")
        .takeIf { it.length == RGB_HEX_LENGTH }
        ?.toLongOrNull(HEX)
        ?.let { Color(OPAQUE or it) }

private const val RGB_HEX_LENGTH = 6
private const val HEX = 16
private const val OPAQUE = 0xFF000000
