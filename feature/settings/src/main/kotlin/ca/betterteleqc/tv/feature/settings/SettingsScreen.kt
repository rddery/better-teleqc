package ca.betterteleqc.tv.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.FocusMemory
import ca.betterteleqc.tv.core.designsystem.RestoreFocus
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.designsystem.TvSafeArea
import ca.betterteleqc.tv.core.designsystem.focusMemory
import ca.betterteleqc.tv.core.designsystem.rememberFocusMemory

/** The entries of the list, top to bottom; [PlaybackLab] only exists in debug builds. */
enum class SettingsItem { About, Licenses, ClearHistory, ClearFavorites, PlaybackLab }

object SettingsTestTags {
    const val PANEL = "settings_panel"
    const val DONE = "settings_done"

    fun item(item: SettingsItem) = "settings_item_${item.name}"
}

private val ListWidth = 300.dp
private val PanelShape = RoundedCornerShape(12.dp)

private fun SettingsItem.action(): ClearAction? =
    when (this) {
        SettingsItem.ClearHistory -> ClearAction.History
        SettingsItem.ClearFavorites -> ClearAction.Favorites
        else -> null
    }

/** List on the left, the focused entry's content on the right. Stateless. */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    appVersion: String,
    onClear: (ClearAction) -> Unit,
    onReset: () -> Unit,
    onOpenPlaybackLab: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val memory = rememberFocusMemory()
    var selected by rememberSaveable { mutableStateOf(SettingsItem.About) }
    val items = SettingsItem.entries.filter { it != SettingsItem.PlaybackLab || onOpenPlaybackLab != null }
    // Moving to another entry abandons a pending confirmation.
    LaunchedEffect(selected) { onReset() }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Row(
            modifier =
                modifier
                    .fillMaxSize()
                    .padding(horizontal = TvSafeArea.horizontal, vertical = TvSafeArea.vertical),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            Column(Modifier.width(ListWidth), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                items.forEach { item ->
                    SettingsEntry(
                        item = item,
                        selected = item == selected,
                        pending = state.pending != null && state.pending == item.action(),
                        memory = memory,
                        onFocused = { selected = item },
                        onClick = {
                            val action = item.action()
                            when {
                                action != null -> onClear(action)
                                item == SettingsItem.PlaybackLab -> onOpenPlaybackLab?.invoke()
                            }
                        },
                    )
                }
            }
            DetailPanel(selected, state, appVersion, Modifier.weight(1f))
        }
    }
    RestoreFocus(memory, ready = true, fallbackKey = SettingsItem.About.name)
}

@Composable
private fun SettingsEntry(
    item: SettingsItem,
    selected: Boolean,
    pending: Boolean,
    memory: FocusMemory,
    onFocused: () -> Unit,
    onClick: () -> Unit,
) {
    ListItem(
        selected = selected,
        onClick = onClick,
        headlineContent = {
            if (pending) {
                Text(stringResource(R.string.settings_confirm), color = MaterialTheme.colorScheme.error)
            } else {
                Text(item.label(), maxLines = 1)
            }
        },
        supportingContent = if (pending) ({ Text(item.label(), maxLines = 1) }) else null,
        colors = ListItemDefaults.colors(selectedContainerColor = MaterialTheme.colorScheme.surface),
        modifier =
            Modifier
                .focusMemory(memory, item.name)
                .onFocusChanged { if (it.isFocused) onFocused() }
                .testTag(SettingsTestTags.item(item)),
    )
}

@Composable
private fun SettingsItem.label(): String =
    stringResource(
        when (this) {
            SettingsItem.About -> R.string.settings_about
            SettingsItem.Licenses -> R.string.settings_licenses
            SettingsItem.ClearHistory -> R.string.settings_clear_history
            SettingsItem.ClearFavorites -> R.string.settings_clear_favorites
            SettingsItem.PlaybackLab -> R.string.settings_playback_lab
        },
    )

@Composable
private fun DetailPanel(
    selected: SettingsItem,
    state: SettingsUiState,
    appVersion: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surface, PanelShape)
                .padding(Spacing.xl)
                .testTag(SettingsTestTags.PANEL),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Text(selected.label(), style = MaterialTheme.typography.headlineSmall)
        when (selected) {
            SettingsItem.About -> AboutContent(appVersion)
            SettingsItem.Licenses -> LicensesContent()
            SettingsItem.ClearHistory -> ClearContent(ClearAction.History, state)
            SettingsItem.ClearFavorites -> ClearContent(ClearAction.Favorites, state)
            SettingsItem.PlaybackLab -> Body(stringResource(R.string.settings_playback_lab_description))
        }
    }
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun AboutContent(appVersion: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Text(stringResource(R.string.settings_about_name), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.settings_about_version, appVersion), style = MaterialTheme.typography.titleMedium)
        Body(stringResource(R.string.settings_about_description))
    }
}

@Composable
private fun LicensesContent() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Body(stringResource(R.string.settings_licenses_intro))
        stringArrayResource(R.array.settings_licenses_libraries).forEach { library ->
            Text("•  $library", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ClearContent(
    action: ClearAction,
    state: SettingsUiState,
) {
    val isHistory = action == ClearAction.History
    val description =
        if (isHistory) R.string.settings_clear_history_description else R.string.settings_clear_favorites_description
    val cleared = if (isHistory) R.string.settings_history_cleared else R.string.settings_favorites_cleared
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Body(stringResource(description))
        when {
            state.pending == action ->
                Text(
                    stringResource(R.string.settings_confirm_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            state.done == action ->
                Text(
                    stringResource(cleared),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag(SettingsTestTags.DONE),
                )
        }
    }
}
