package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Stale-while-revalidate: show whatever is cached at once, then refresh what is stale. With [forceRefresh]
 * (retry button, pull to refresh) go to the network first. [load] receives the read policy for every feed it
 * reads, so on the second pass only the stale feeds are fetched again.
 */
internal fun <T> staleWhileRevalidate(
    forceRefresh: Boolean,
    load: suspend (ReadPolicy) -> Loaded<T>,
): Flow<LoadState<T>> =
    flow {
        emit(LoadState.Loading)
        val first =
            try {
                load(if (forceRefresh) ReadPolicy.Network else ReadPolicy.CacheFirst)
            } catch (e: ApplicasterException) {
                emit(LoadState.Failed(e.error))
                return@flow
            }
        if (forceRefresh || !first.isStale) {
            emit(LoadState.Ready(first.value, refreshError = first.error))
            return@flow
        }
        emit(LoadState.Ready(first.value, isRefreshing = true))
        val second =
            try {
                load(ReadPolicy.Fresh)
            } catch (e: ApplicasterException) {
                emit(LoadState.Ready(first.value, refreshError = e.error))
                return@flow
            }
        emit(LoadState.Ready(second.value, refreshError = second.error))
    }

internal inline fun <T, R> LoadState<T>.map(transform: (T) -> R): LoadState<R> =
    when (this) {
        is LoadState.Ready -> LoadState.Ready(transform(value), isRefreshing, refreshError)
        is LoadState.Failed -> this
        LoadState.Loading -> LoadState.Loading
    }
