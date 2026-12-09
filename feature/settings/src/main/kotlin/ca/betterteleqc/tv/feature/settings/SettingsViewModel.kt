package ca.betterteleqc.tv.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ca.betterteleqc.tv.core.data.personal.FavoritesRepository
import ca.betterteleqc.tv.core.data.personal.ProgressRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The two destructive actions, each asked twice (inline confirmation, no dialog). */
enum class ClearAction { History, Favorites }

/** [pending]: the action waiting for its second press; [done]: the one that just ran. */
data class SettingsUiState(
    val pending: ClearAction? = null,
    val done: ClearAction? = null,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val progress: ProgressRepository,
        private val favorites: FavoritesRepository,
    ) : ViewModel() {
        private val _state = MutableStateFlow(SettingsUiState())
        val state: StateFlow<SettingsUiState> = _state.asStateFlow()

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
