package ca.betterteleqc.tv.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ca.betterteleqc.tv.core.designsystem.EmptyView
import ca.betterteleqc.tv.core.designsystem.FocusMemory
import ca.betterteleqc.tv.core.designsystem.LoadStateContent
import ca.betterteleqc.tv.core.designsystem.RailKeys
import ca.betterteleqc.tv.core.designsystem.RestoreFocus
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TileRail
import ca.betterteleqc.tv.core.designsystem.TvSafeArea
import ca.betterteleqc.tv.core.designsystem.rememberFocusMemory
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.HomeContent
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.Rail
import ca.betterteleqc.tv.core.model.Tile

/** Accueil: the hero, then every rail in CMS order. Stateless; [HomeViewModel] feeds it. */
@Composable
fun HomeScreen(
    state: LoadState<HomeContent>,
    onOpen: (Destination) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val memory = rememberFocusMemory()
    LoadStateContent(state, onRetry, modifier) { content ->
        val rails = content.rails.filter { it.tiles.isNotEmpty() }
        if (content.hero.isEmpty() && rails.isEmpty()) {
            EmptyView(
                title = stringResource(R.string.home_empty_title),
                message = stringResource(R.string.home_empty_message),
            )
        } else {
            HomeContentList(content.hero, rails, onOpen, memory)
        }
    }
    val ready = (state as? LoadState.Ready)?.value
    if (ready != null) {
        val firstRail = ready.rails.firstOrNull { it.tiles.isNotEmpty() }
        RestoreFocus(
            memory = memory,
            ready = true,
            fallbackKey = if (ready.hero.isNotEmpty()) HERO_KEY else firstRail?.let(RailKeys::first),
        )
    }
}

@Composable
private fun HomeContentList(
    hero: List<Tile>,
    rails: List<Rail>,
    onOpen: (Destination) -> Unit,
    memory: FocusMemory,
) {
    var heroIndex by rememberSaveable { mutableIntStateOf(0) }
    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = TvSafeArea.vertical),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        if (hero.isNotEmpty()) {
            item(key = HERO_KEY, contentType = "hero") {
                HomeHero(hero, heroIndex, { heroIndex = it }, onOpen, memory)
            }
        }
        items(rails, key = { it.id }, contentType = { "rail" }) { rail ->
            TileRail(
                rail = rail,
                onTileClick = { onOpen(it.destination) },
                onSeeAll = onOpen,
                focusMemory = memory,
            )
        }
    }
}
