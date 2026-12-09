package ca.betterteleqc.tv.feature.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ca.betterteleqc.tv.core.designsystem.FocusMemory
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TileRail
import ca.betterteleqc.tv.core.designsystem.TvSafeArea
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.Rail

/** A page that is just rails, in a column that scrolls and keeps its position across back navigation. */
@Composable
internal fun RailsList(
    rails: List<Rail>,
    onOpen: (Destination) -> Unit,
    memory: FocusMemory,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = rememberLazyListState(),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = TvSafeArea.vertical),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        railItems(rails, onOpen, memory)
    }
}

internal fun LazyListScope.railItems(
    rails: List<Rail>,
    onOpen: (Destination) -> Unit,
    memory: FocusMemory,
) {
    items(rails, key = { it.id }, contentType = { "rail" }) { rail ->
        TileRail(
            rail = rail,
            onTileClick = { onOpen(it.destination) },
            onSeeAll = onOpen,
            focusMemory = memory,
        )
    }
}
