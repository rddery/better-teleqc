package ca.betterteleqc.tv.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.Backdrop
import ca.betterteleqc.tv.core.designsystem.BackdropTitle
import ca.betterteleqc.tv.core.designsystem.FocusMemory
import ca.betterteleqc.tv.core.designsystem.FocusStyle
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.focusMemory
import ca.betterteleqc.tv.core.designsystem.urlFor
import ca.betterteleqc.tv.core.model.AspectRatio
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.Tile

/** Focus-memory key of the hero button, the screen's initial focus when there is a hero. */
internal const val HERO_KEY = "home/hero"

private val HeroHeight = 300.dp
private val HeroImageWidth = 960.dp

/**
 * The featured tile with its play button. Left/Right on the button switch between hero tiles (no timer, the
 * viewer decides); at either end the key is left alone so focus is not trapped.
 */
@Composable
internal fun HomeHero(
    tiles: List<Tile>,
    index: Int,
    onIndexChange: (Int) -> Unit,
    onOpen: (Destination) -> Unit,
    memory: FocusMemory,
    modifier: Modifier = Modifier,
) {
    val tile = tiles[index.coerceIn(tiles.indices)]
    Backdrop(
        imageUrl = tile.artwork.urlFor(AspectRatio.Landscape, HeroImageWidth),
        modifier = modifier.height(HeroHeight).testTag(HomeTestTags.HERO),
    ) {
        BackdropTitle(
            title = tile.title,
            logoUrl = tile.artwork.logo,
            summary = tile.summary,
            actions = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
                ) {
                    HeroButton(tile, index, tiles.size, onIndexChange, onOpen, memory)
                    if (tiles.size > 1) {
                        Text(
                            text = stringResource(R.string.home_hero_position, index + 1, tiles.size),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag(HomeTestTags.HERO_POSITION),
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun HeroButton(
    tile: Tile,
    index: Int,
    count: Int,
    onIndexChange: (Int) -> Unit,
    onOpen: (Destination) -> Unit,
    memory: FocusMemory,
) {
    Button(
        onClick = { onOpen(tile.destination) },
        scale = ButtonDefaults.scale(focusedScale = FocusStyle.BUTTON_SCALE),
        modifier =
            Modifier
                .focusMemory(memory, HERO_KEY)
                .testTag(HomeTestTags.HERO_BUTTON)
                .onPreviewKeyEvent { event ->
                    val target =
                        when (event.key) {
                            Key.DirectionLeft -> index - 1
                            Key.DirectionRight -> index + 1
                            else -> return@onPreviewKeyEvent false
                        }
                    if (target !in 0 until count) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyDown) onIndexChange(target)
                    true
                },
    ) {
        Text(tile.heroLabel())
    }
}

@Composable
private fun Tile.heroLabel(): String =
    playLabel
        ?: when (destination) {
            is Destination.Play -> stringResource(R.string.home_watch)
            is Destination.Product -> stringResource(R.string.home_view_show)
            else -> stringResource(R.string.home_view)
        }
