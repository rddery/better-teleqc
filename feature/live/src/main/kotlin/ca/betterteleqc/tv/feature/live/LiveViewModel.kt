package ca.betterteleqc.tv.feature.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ca.betterteleqc.tv.core.data.catalog.LiveRepository
import ca.betterteleqc.tv.core.data.ui.RefreshableLoad
import ca.betterteleqc.tv.core.model.LiveChannel
import ca.betterteleqc.tv.core.model.LiveSchedule
import ca.betterteleqc.tv.core.model.LoadState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Each channel loads (and fails, and retries) on its own: one broken schedule does not hide the other. */
typealias LiveState = Map<LiveChannel, LoadState<LiveSchedule>>

@HiltViewModel
class LiveViewModel
    @Inject
    constructor(
        live: LiveRepository,
    ) : ViewModel() {
        private val loads =
            LiveChannel.entries.associateWith { channel ->
                RefreshableLoad(viewModelScope) { force -> live.schedule(channel, force) }
            }

        val state: StateFlow<LiveState> =
            combine(LiveChannel.entries.map { loads.getValue(it).state }) { states ->
                LiveChannel.entries.zip(states).toMap()
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                LiveChannel.entries.associateWith { LoadState.Loading },
            )

        fun retry(channel: LiveChannel) {
            loads.getValue(channel).refresh()
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
