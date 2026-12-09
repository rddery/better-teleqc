package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.data.cache.CachedFeed
import ca.betterteleqc.tv.core.data.cache.FeedCache
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterException
import ca.betterteleqc.tv.core.network.applicaster.FeedFetcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl
import java.time.Clock
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaDuration

/**
 * How long a feed is fresh, and whether it is worth keeping on disk. The server says `max-age=30`, which
 * would refetch on every screen; catalogue rails change a few times a day, so the app is more patient.
 */
enum class FeedKind(
    val ttl: Duration,
    val persist: Boolean,
) {
    /** Pages, their blocks and hero banners. */
    Page(10.minutes, true),

    /** Show/film page parts, episode lists and collection grid pages. */
    Product(15.minutes, true),

    /** Live now/next: short-lived, not worth a disk write. */
    Schedule(1.minutes, false),

    Search(5.minutes, false),

    /** Play-next and trailer feeds. */
    Linked(30.minutes, false),
}

enum class ReadPolicy {
    /** Any cached copy, however old (first paint); the network only if there is none. */
    CacheFirst,

    /** A cached copy within its TTL, else the network; if that fails, the stale copy with the error. */
    Fresh,

    /** The network (user asked to refresh); if that fails, the cached copy with the error. */
    Network,
}

/** A decoded feed and how current it is. [refreshError] is set when a stale copy stands in for a failed fetch. */
data class Fetched<T>(
    val value: T,
    val fetchedAt: Instant,
    val isStale: Boolean,
    val refreshError: DataError? = null,
)

/**
 * Feed bodies by URL: memory, then [FeedCache] (disk), then [FeedFetcher]. Bodies are stored as text and decoded
 * on read, and only a body that decodes is stored, so a bad response never replaces a good copy. Entries older
 * than [MAX_AGE] are pruned once per process.
 */
@Singleton
class FeedStore
    @Inject
    constructor(
        private val fetcher: FeedFetcher,
        private val cache: FeedCache,
        private val clock: Clock,
    ) {
        private val memoryLock = Mutex()
        private val memory =
            object : LinkedHashMap<String, CachedFeed>(MEMORY_ENTRIES, LOAD_FACTOR, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedFeed>) =
                    size > MEMORY_ENTRIES
            }
        private val pruned = AtomicBoolean(false)

        /** Throws [ApplicasterException] only when there is neither a usable response nor a cached copy. */
        suspend fun <T> read(
            url: HttpUrl,
            kind: FeedKind,
            policy: ReadPolicy,
            decode: (String) -> T,
        ): Fetched<T> {
            pruneOnce()
            val key = url.toString()
            val cached = cached(key, kind)?.decodeOrNull(kind, decode)
            if (cached != null && cached.satisfies(policy)) return cached
            return try {
                val body = fetcher.fetch(url)
                val value = decodeFetched(body, decode)
                store(CachedFeed(key, body, clock.instant()), kind)
                Fetched(value, clock.instant(), isStale = false)
            } catch (e: ApplicasterException) {
                cached?.copy(refreshError = e.error) ?: throw e
            }
        }

        private fun Fetched<*>.satisfies(policy: ReadPolicy): Boolean =
            when (policy) {
                ReadPolicy.CacheFirst -> true
                ReadPolicy.Fresh -> !isStale
                ReadPolicy.Network -> false
            }

        private suspend fun cached(
            key: String,
            kind: FeedKind,
        ): CachedFeed? =
            memoryLock.withLock { memory[key] }
                ?: if (kind.persist) {
                    cache.get(key)?.also { feed ->
                        memoryLock.withLock { memory[key] = feed }
                    }
                } else {
                    null
                }

        private suspend fun store(
            feed: CachedFeed,
            kind: FeedKind,
        ) {
            memoryLock.withLock { memory[feed.url] = feed }
            if (kind.persist) cache.put(feed)
        }

        /** A cached body that no longer decodes (the app's model changed) is treated as absent. */
        private fun <T> CachedFeed.decodeOrNull(
            kind: FeedKind,
            decode: (String) -> T,
        ): Fetched<T>? =
            try {
                val age = java.time.Duration.between(fetchedAt, clock.instant())
                val isStale = age.isNegative || age > kind.ttl.toJavaDuration()
                Fetched(decode(body), fetchedAt, isStale)
            } catch (ignored: ApplicasterException) {
                null
            } catch (ignored: IllegalArgumentException) {
                null
            }

        private fun <T> decodeFetched(
            body: String,
            decode: (String) -> T,
        ): T =
            try {
                decode(body)
            } catch (e: IllegalArgumentException) {
                throw ApplicasterException(DataError.Parse, e)
            }

        private suspend fun pruneOnce() {
            if (pruned.compareAndSet(false, true)) {
                cache.deleteOlderThan(clock.instant().minus(MAX_AGE.toJavaDuration()))
            }
        }

        companion object {
            /** Disk copies older than this are useless even offline (rails and schedules have moved on). */
            val MAX_AGE = 7.days
            private const val MEMORY_ENTRIES = 64
            private const val LOAD_FACTOR = 0.75f
        }
    }
