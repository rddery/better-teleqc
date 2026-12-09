package ca.betterteleqc.tv.core.data.cache

import java.time.Instant

/** A feed body as fetched, keyed by its full URL. */
data class CachedFeed(
    val url: String,
    val body: String,
    val fetchedAt: Instant,
)

/** Persistent store of raw feed bodies (Room in the app, a map in tests). */
interface FeedCache {
    suspend fun get(url: String): CachedFeed?

    suspend fun put(feed: CachedFeed)

    /** Deletes entries fetched before [cutoff]; returns how many. */
    suspend fun deleteOlderThan(cutoff: Instant): Int

    suspend fun clear()
}
