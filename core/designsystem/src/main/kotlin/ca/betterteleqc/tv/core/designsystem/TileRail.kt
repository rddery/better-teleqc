package ca.betterteleqc.tv.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.Rail
import ca.betterteleqc.tv.core.model.Sponsor
import ca.betterteleqc.tv.core.model.Tile

/**
 * One horizontal rail: title (and sponsor), the featured banner when there is one, then the cards and a
 * "Voir tout" card. Entering the rail from above or below returns to the card that last had focus in it.
 *
 * With [focusMemory], each card is restorable under [RailKeys.tile]; test tags follow the same keys.
 */
@Composable
fun TileRail(
    rail: Rail,
    onTileClick: (Tile) -> Unit,
    onSeeAll: (Destination.ProductSet) -> Unit,
    modifier: Modifier = Modifier,
    focusMemory: FocusMemory? = null,
) {
    val format = TileFormat.of(rail.style)
    Column(modifier.testTag(RailKeys.rail(rail)).bringIntoViewOnFocus()) {
        RailHeader(rail.title, rail.sponsor)
        rail.header?.let { banner ->
            BannerHeader(banner, Modifier.padding(horizontal = TvSafeArea.horizontal, vertical = Spacing.s))
        }
        LazyRow(
            state = rememberLazyListState(),
            contentPadding = TvSafeArea.rowPadding,
            horizontalArrangement = Arrangement.spacedBy(Spacing.l),
            modifier = Modifier.focusRestorer(),
        ) {
            itemsIndexed(rail.tiles, key = { index, tile -> RailKeys.tile(rail, index, tile) }) { index, tile ->
                val key = RailKeys.tile(rail, index, tile)
                TileCard(
                    tile = tile,
                    format = format,
                    onClick = { onTileClick(tile) },
                    modifier = (focusMemory?.let { Modifier.focusMemory(it, key) } ?: Modifier).testTag(key),
                )
            }
            rail.seeAll?.let { destination ->
                item(key = RailKeys.seeAll(rail)) {
                    val key = RailKeys.seeAll(rail)
                    SeeAllCard(
                        format = format,
                        onClick = { onSeeAll(destination) },
                        modifier = (focusMemory?.let { Modifier.focusMemory(it, key) } ?: Modifier).testTag(key),
                    )
                }
            }
        }
    }
}

/** Stable keys for rail items: focus memory, lazy-list keys and test tags. */
object RailKeys {
    fun rail(rail: Rail): String = "rail/${rail.id}"

    fun tile(
        rail: Rail,
        index: Int,
        tile: Tile,
    ): String = "rail/${rail.id}/$index/${tile.id}"

    fun seeAll(rail: Rail): String = "rail/${rail.id}/see-all"

    /** Key of the first card of [rail], for initial focus. */
    fun first(rail: Rail): String? = rail.tiles.firstOrNull()?.let { tile(rail, 0, it) }
}

/** Rail title, with the partner's label and logo on the right when the block is sponsored. */
@Composable
fun RailHeader(
    title: String,
    sponsor: Sponsor?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(horizontal = TvSafeArea.horizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (sponsor != null) {
            Text(
                text = sponsor.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            sponsor.logos.firstOrNull()?.let { logo ->
                RemoteImage(
                    url = logo.url,
                    contentDescription = sponsor.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(SponsorLogoHeight).width(SponsorLogoHeight * logo.aspect()),
                )
            }
        }
    }
}

private val SponsorLogoHeight = 24.dp

private fun ca.betterteleqc.tv.core.model.Image.aspect(): Float =
    if (width > 0 && height > 0) width.toFloat() / height else DEFAULT_LOGO_ASPECT

private const val DEFAULT_LOGO_ASPECT = 3f
