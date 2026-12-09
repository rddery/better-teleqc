package ca.betterteleqc.tv.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ca.betterteleqc.tv.core.data.personal.FavoritesRepository
import ca.betterteleqc.tv.core.data.personal.PlaybackPreferencesRepository
import ca.betterteleqc.tv.core.data.personal.ProgressRepository
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The two destructive actions, each asked twice (inline confirmation, no dialog). */
enum class ClearAction { History, Favorites }

/**
 * [pending]: the action waiting for its second press; [done]: the one that just ran; [preferences]: the playback
 * defaults shown in the "Lecture" section.
 */
data class SettingsUiState(
    val pending: ClearAction? = null,
    val done: ClearAction? = null,
    val preferences: PlaybackPreferences = PlaybackPreferences(),
)

/** The next value of the playback setting behind [item] (OK cycles); other entries change nothing. */
internal fun PlaybackPreferences.cycled(item: SettingsItem): PlaybackPreferences =
    when (item) {
        SettingsItem.Subtitles -> copy(subtitlesEnabled = !subtitlesEnabled)
        SettingsItem.DescribedVideo -> copy(describedVideo = !describedVideo)
        SettingsItem.Quality -> copy(quality = QualityCap.entries[(quality.ordinal + 1) % QualityCap.entries.size])
        SettingsItem.Autoplay -> copy(autoplayNext = !autoplayNext)
        else -> this
    }

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val progress: ProgressRepository,
        private val favorites: FavoritesRepository,
        private val playbackPreferences: PlaybackPreferencesRepository,
    ) : ViewModel() {
        /** The clear-confirmation part of the state; [SettingsUiState.preferences] is ignored here. */
        private val _state = MutableStateFlow(SettingsUiState())

        val state: StateFlow<SettingsUiState> =
            combine(_state, playbackPreferences.preferences) { clear, preferences ->
                clear.copy(preferences = preferences)
            }.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState())

        /** OK on a "Lecture" row: switches that setting to its next value. */
        fun onCyclePreference(item: SettingsItem) {
            viewModelScope.launch { playbackPreferences.update { it.cycled(item) } }
        }

        /** First press asks for confirmation, the second one on the same action runs it. */
        fun onClear(action: ClearAction) {
            if (_state.value.pending != action) {
                _state.value = SettingsUiState(pending = action)
                return
            }
            viewModelScope.launch {
                when (action) {
                    ClearAction.History -> progress.clear()
                    ClearAction.Favorites -> favorites.favorites().first().forEach { favorites.remove(it.productSlug) }
                }
                _state.update { SettingsUiState(done = action) }
            }
        }

        /** Focus left the action: forget the pending confirmation and the last result. */
        fun reset() {
            _state.value = SettingsUiState()
        }
    }
