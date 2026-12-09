package ca.betterteleqc.tv

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Tab
import androidx.tv.material3.TabRow
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TvSafeArea

/**
 * Tabs across the top of top-level screens. A tab opens on centre press (not on focus), so moving along the bar
 * does not load every screen on the way. Entering the bar from the content lands on the current tab.
 */
@Composable
internal fun TopNavigationBar(
    current: TopLevelTab,
    onSelect: (TopLevelTab) -> Unit,
    currentTabFocus: FocusRequester,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    TabRow(
        selectedTabIndex = current.ordinal,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(
                    start = TvSafeArea.horizontal,
                    end = TvSafeArea.horizontal,
                    top = Spacing.l,
                    bottom = Spacing.s,
                ).focusRestorer(currentTabFocus)
                .onFocusChanged { onFocusChange(it.hasFocus) }
                .testTag(AppTestTags.NAV_BAR),
    ) {
        TopLevelTab.entries.forEach { tab ->
            Tab(
                selected = tab == current,
                onFocus = {},
                onClick = { onSelect(tab) },
                modifier =
                    (if (tab == current) Modifier.focusRequester(currentTabFocus) else Modifier)
                        .testTag(AppTestTags.tab(tab)),
            ) {
                Text(
                    text = stringResource(tab.label),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = Spacing.l, vertical = 6.dp),
                )
            }
        }
    }
}

internal object AppTestTags {
    const val NAV_BAR = "app_nav_bar"

    fun tab(tab: TopLevelTab) = "app_tab_${tab.name}"
}
