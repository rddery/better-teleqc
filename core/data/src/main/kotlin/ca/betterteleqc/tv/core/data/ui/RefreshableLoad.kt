package ca.betterteleqc.tv.core.data.ui

import ca.betterteleqc.tv.core.model.LoadState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * A screen's [LoadState] for a ViewModel: subscribes to [load] while the screen is visible and re-runs it with
 * `forceRefresh = true` on [refresh] (the retry button).
 *
 * Content never goes back to [LoadState.Loading] once shown: when the screen comes back from the back stack
 * the repository flow restarts (and re-validates a stale cache), but the previous content stays on screen
 * meanwhile, so the skeleton does not flash and focus restoration has its cards to land on.
 */
class RefreshableLoad<T>(
    scope: CoroutineScope,
    private val load: (forceRefresh: Boolean) -> Flow<LoadState<T>>,
) {
    private val requests = MutableStateFlow(Request(generation = 0, forceRefresh = false))

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<LoadState<T>> =
        requests
            .flatMapLatest { request -> keepContent(load(request.forceRefresh)) }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LoadState.Loading)

    /** Loads again from the network (retry); the current content stays until the answer arrives. */
    fun refresh() {
        requests.update { Request(it.generation + 1, forceRefresh = true) }
    }

    private fun keepContent(upstream: Flow<LoadState<T>>): Flow<LoadState<T>> =
        flow {
            upstream.collect { next ->
                val current = state.value
                when {
                    next is LoadState.Loading && current is LoadState.Ready -> emit(current.copy(isRefreshing = true))
                    // A retry that fails again keeps the error screen rather than blinking through Loading.
                    next is LoadState.Loading && current is LoadState.Failed && requests.value.generation > 0 -> Unit
                    else -> emit(next)
                }
            }
        }

    private data class Request(
        val generation: Int,
        val forceRefresh: Boolean,
    )

    private companion object {
        /** Survives a configuration change or a quick back-and-forth without restarting the load. */
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
