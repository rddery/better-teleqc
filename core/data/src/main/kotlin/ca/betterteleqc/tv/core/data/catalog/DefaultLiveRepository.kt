package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.LiveChannel
import ca.betterteleqc.tv.core.model.LiveSchedule
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterException
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterParser
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterUrls
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

internal class DefaultLiveRepository
    @Inject
    constructor(
        private val store: FeedStore,
        private val parser: ApplicasterParser,
        private val urls: ApplicasterUrls,
        @param:CatalogDispatcher private val dispatcher: CoroutineDispatcher,
    ) : LiveRepository {
        override fun schedule(
            channel: LiveChannel,
            forceRefresh: Boolean,
        ): Flow<LoadState<LiveSchedule>> =
            staleWhileRevalidate(forceRefresh) { policy ->
                store
                    .read(urls.schedule(channel), FeedKind.Schedule, policy) {
                        parser.feed(it).toLiveSchedule(channel) ?: throw ApplicasterException(DataError.NotFound)
                    }.toLoaded()
            }.flowOn(dispatcher)
    }
