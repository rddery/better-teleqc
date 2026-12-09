package ca.betterteleqc.tv.feature.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.Backdrop
import ca.betterteleqc.tv.core.designsystem.BackdropTitle
import ca.betterteleqc.tv.core.designsystem.Badge
import ca.betterteleqc.tv.core.designsystem.FocusMemory
import ca.betterteleqc.tv.core.designsystem.FocusStyle
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.focusMemory
import ca.betterteleqc.tv.core.designsystem.urlFor
import ca.betterteleqc.tv.core.model.AspectRatio
import ca.betterteleqc.tv.core.model.Playable
import ca.betterteleqc.tv.core.model.Product

/** Backdrop with the logo or title, the metadata line, the synopsis and the Play / Favourite buttons. */
@Composable
internal fun DetailsHeader(
    content: DetailsContent,
    memory: FocusMemory,
    onPlay: (Playable) -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val product = content.product
    Backdrop(product.hero.artwork.urlFor(AspectRatio.Landscape, BackdropWidth), modifier) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
            BackdropTitle(title = product.title, logoUrl = product.hero.artwork.logo, summary = null) {
                MetadataLine(product)
                product.summary?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = SUMMARY_LINES,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    content.primary?.let { primary -> PlayButton(primary, memory, onPlay) }
                    FavoriteButton(content.isFavorite, memory, onToggleFavorite)
                }
            }
        }
    }
}

/** Year · genres · rating, with a badge when the video has a description track. */
@Composable
private fun MetadataLine(product: Product) {
    val info = product.info
    val line =
        listOfNotNull(
            info.productionYear?.toString(),
            info.genres.takeIf { it.isNotEmpty() }?.joinToString(", "),
            info.rating,
        ).joinToString(" · ")
    if (line.isEmpty() && !info.hasDescribedVideo) return
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
        if (line.isNotEmpty()) {
            Text(
                text = line,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(DetailsTags.META),
            )
        }
        if (info.hasDescribedVideo) Badge(stringResource(R.string.details_described_video))
    }
}

@Composable
private fun PlayButton(
    primary: PrimaryAction,
    memory: FocusMemory,
    onPlay: (Playable) -> Unit,
) {
    val label =
        when {
            primary.resume == null -> primary.heroLabel ?: stringResource(R.string.details_watch)
            primary.resume.seasonNumber != null && primary.resume.episodeNumber != null ->
                stringResource(
                    R.string.details_resume_episode,
                    primary.resume.seasonNumber,
                    primary.resume.episodeNumber,
                )
            else -> stringResource(R.string.details_resume)
        }
    Button(
        onClick = { onPlay(primary.playable) },
        scale = ButtonDefaults.scale(focusedScale = FocusStyle.BUTTON_SCALE),
        modifier = Modifier.focusMemory(memory, DetailsKeys.PLAY).testTag(DetailsKeys.PLAY),
    ) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun FavoriteButton(
    isFavorite: Boolean,
    memory: FocusMemory,
    onToggle: () -> Unit,
) {
    val label = if (isFavorite) R.string.details_favorite_remove else R.string.details_favorite_add
    OutlinedButton(
        onClick = onToggle,
        scale = ButtonDefaults.scale(focusedScale = FocusStyle.BUTTON_SCALE),
        modifier = Modifier.focusMemory(memory, DetailsKeys.FAVORITE).testTag(DetailsKeys.FAVORITE),
    ) {
        Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val BackdropWidth = 960.dp
private const val SUMMARY_LINES = 3
