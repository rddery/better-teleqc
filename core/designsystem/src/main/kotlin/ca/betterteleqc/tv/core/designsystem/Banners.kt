package ca.betterteleqc.tv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.model.AspectRatio
import ca.betterteleqc.tv.core.model.Banner

/**
 * Full-bleed backdrop for heroes and page headers: the image fills the box and fades into the background on
 * the left and bottom so text on top stays readable. [content] is laid out inside the safe area.
 */
@Composable
fun Backdrop(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxWidth()) {
        RemoteImage(
            url = imageUrl,
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.horizontalGradient(0f to TeleQcPalette.Background, 0.65f to Color.Transparent)),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to TeleQcPalette.Background)),
        )
        Box(Modifier.padding(horizontal = TvSafeArea.horizontal, vertical = TvSafeArea.vertical)) { content() }
    }
}

/** Title (or logo) and synopsis over a [Backdrop]; the caller adds buttons under them via [actions]. */
@Composable
fun BackdropTitle(
    title: String,
    logoUrl: String?,
    summary: String?,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    actions: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier.width(TitleBlockWidth),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        eyebrow?.let {
            Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        if (logoUrl != null) {
            RemoteImage(
                url = logoUrl,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.height(LogoHeight).fillMaxWidth(LOGO_WIDTH_FRACTION).background(Color.Transparent),
            )
        } else {
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        summary?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        actions()
    }
}

/**
 * The wide banner above a featured rail (4:1 art) or across a section page. Not focusable: it decorates the
 * rail under it.
 */
@Composable
fun BannerHeader(
    banner: Banner,
    modifier: Modifier = Modifier,
) {
    val art = banner.artwork
    val hasStrip = art.renditions.containsKey(AspectRatio.Banner)
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(if (hasStrip) BANNER_ASPECT else WIDE_ASPECT)
            .clip(MaterialTheme.shapes.large),
    ) {
        RemoteImage(
            url = art.urlFor(if (hasStrip) AspectRatio.Banner else AspectRatio.Wide, BannerWidth),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .background(Brush.horizontalGradient(0f to TeleQcPalette.Scrim, 0.6f to Color.Transparent)),
        )
        Column(
            modifier = Modifier.align(Alignment.CenterStart).padding(Spacing.xl).width(TitleBlockWidth),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(banner.title, style = MaterialTheme.typography.headlineSmall, maxLines = 2)
            banner.summary?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private val TitleBlockWidth = 420.dp
private val LogoHeight = 96.dp
private const val LOGO_WIDTH_FRACTION = 0.8f
private val BannerWidth = 864.dp
private const val BANNER_ASPECT = 4f
private const val WIDE_ASPECT = 5f / 2f
