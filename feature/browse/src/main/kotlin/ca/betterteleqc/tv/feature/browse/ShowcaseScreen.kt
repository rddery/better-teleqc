package ca.betterteleqc.tv.feature.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Tab
import androidx.tv.material3.TabRow
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.BannerHeader
import ca.betterteleqc.tv.core.designsystem.ErrorView
import ca.betterteleqc.tv.core.designsystem.FocusMemory
import ca.betterteleqc.tv.core.designsystem.LoadStateContent
import ca.betterteleqc.tv.core.designsystem.RailKeys
import ca.betterteleqc.tv.core.designsystem.RestoreFocus
import ca.betterteleqc.tv.core.designsystem.SkeletonRails
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TvSafeArea
import ca.betterteleqc.tv.core.designsystem.focusMemory
import ca.betterteleqc.tv.core.designsystem.rememberFocusMemory
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.Rail
import ca.betterteleqc.tv.core.model.ShowcaseContent
import ca.betterteleqc.tv.core.model.ShowcaseTab

private const val MIN_TABS_SHOWN = 2
private val TabErrorHeight = 260.dp

/**
 * A section page: the banner, a tab row (only with two tabs or more) and the rails of the selected tab. The
 * banner and tabs of the parent page stay while another tab loads. Stateless; [ShowcaseViewModel] feeds it.
 */
@Composable
fun ShowcaseScreen(
    state: ShowcaseUiState,
    onOpen: (Destination) -> Unit,
    onSelectTab: (ShowcaseTab) -> Unit,
    onRetry: () -> Unit,
    onRetryTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val memory = rememberFocusMemory()
    LoadStateContent(state.page, onRetry, modifier) { content ->
        ShowcaseList(content, state, onOpen, onSelectTab, onRetryTab, memory)
    }
    val content = (state.page as? LoadState.Ready)?.value
    if (content != null) {
        RestoreFocus(memory, ready = true, fallbackKey = initialKey(content, state))
    }
}

private fun initialKey(
    content: ShowcaseContent,
    state: ShowcaseUiState,
): String? =
    if (content.tabs.size >= MIN_TABS_SHOWN) {
        content.tabs.firstOrNull { it.isSelected(state.selectedTab) }?.let { tabKey(it) }
    } else {
        content.rails.firstOrNull { it.tiles.isNotEmpty() }?.let(RailKeys::first)
    }

private fun tabKey(tab: ShowcaseTab) = "showcase/tab/${tab.slug}"

private fun ShowcaseTab.isSelected(selected: String?) = if (selected == null) isFeatured else slug == selected

@Composable
private fun ShowcaseList(
    content: ShowcaseContent,
    state: ShowcaseUiState,
    onOpen: (Destination) -> Unit,
    onSelectTab: (ShowcaseTab) -> Unit,
    onRetryTab: () -> Unit,
    memory: FocusMemory,
) {
    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = TvSafeArea.vertical),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        content.banner?.let { banner ->
            item(key = "banner", contentType = "banner") {
                BannerHeader(
                    banner,
                    Modifier.padding(horizontal = TvSafeArea.horizontal).testTag(ShowcaseTestTags.BANNER),
                )
            }
        }
        if (content.tabs.size >= MIN_TABS_SHOWN) {
            item(key = "tabs", contentType = "tabs") {
                ShowcaseTabs(content.tabs, state.selectedTab, onSelectTab, memory)
            }
        }
        tabContent(content, state, onOpen, onRetryTab, memory)
    }
}

private fun LazyListScope.tabContent(
    content: ShowcaseContent,
    state: ShowcaseUiState,
    onOpen: (Destination) -> Unit,
    onRetryTab: () -> Unit,
    memory: FocusMemory,
) {
    val tab = state.tab
    when {
        state.selectedTab == null -> railItems(content.rails.nonEmpty(), onOpen, memory)
        tab is LoadState.Ready -> railItems(tab.value.rails.nonEmpty(), onOpen, memory)
        tab is LoadState.Failed ->
            item(key = "tab-error") {
                Box(Modifier.fillMaxWidth().height(TabErrorHeight), contentAlignment = Alignment.Center) {
                    ErrorView(tab.error, onRetryTab)
                }
            }
        else -> item(key = "tab-loading") { SkeletonRails(rows = 2) }
    }
}

private fun List<Rail>.nonEmpty() = filter { it.tiles.isNotEmpty() }

@Composable
private fun ShowcaseTabs(
    tabs: List<ShowcaseTab>,
    selected: String?,
    onSelectTab: (ShowcaseTab) -> Unit,
    memory: FocusMemory,
) {
    val selectedIndex = tabs.indexOfFirst { it.isSelected(selected) }.coerceAtLeast(0)
    TabRow(
        selectedTabIndex = selectedIndex,
        modifier = Modifier.padding(horizontal = TvSafeArea.horizontal).testTag(ShowcaseTestTags.TABS),
    ) {
        tabs.forEachIndexed { index, tab ->
            // Selection happens on click (centre key), not on focus: see ShowcaseViewModel.
            Tab(
                selected = index == selectedIndex,
                onFocus = {},
                onClick = { onSelectTab(tab) },
                modifier = Modifier.focusMemory(memory, tabKey(tab)).testTag(ShowcaseTestTags.tab(tab.slug)),
            ) {
                Text(tab.title, modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s))
            }
        }
    }
}
