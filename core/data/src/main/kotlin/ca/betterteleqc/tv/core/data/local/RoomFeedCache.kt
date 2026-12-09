package ca.betterteleqc.tv.core.data.local

import ca.betterteleqc.tv.core.data.cache.CachedFeed
import ca.betterteleqc.tv.core.data.cache.FeedCache
import java.time.Instant
import javax.inject.Inject

internal class RoomFeedCache
    @Inject
    constructor(
        private val dao: FeedCacheDao,
    ) : FeedCache {
        override suspend fun get(url: String): CachedFeed? = dao.get(url)?.toModel()

        override suspend fun put(feed: CachedFeed) = dao.upsert(feed.toEntity())

        override suspend fun deleteOlderThan(cutoff: Instant): Int = dao.deleteOlderThan(cutoff.toEpochMilli())

        override suspend fun clear() = dao.clear()
    }
