package ca.betterteleqc.tv.feature.settings

import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** "Réglages". */
@Serializable
data object SettingsRoute

/** [onOpenPlaybackLab] is non-null in debug builds only: it adds the "Labo de lecture" entry. */
fun NavGraphBuilder.settingsScreen(
    appVersion: String,
    onOpenPlaybackLab: (() -> Unit)?,
) {
    composable<SettingsRoute> {
        val viewModel: SettingsViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        SettingsScreen(
            state = state,
            appVersion = appVersion,
            onClear = viewModel::onClear,
            onReset = viewModel::reset,
            onCyclePreference = viewModel::onCyclePreference,
            onOpenPlaybackLab = onOpenPlaybackLab,
        )
    }
}
