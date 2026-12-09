package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.data.cache.CachedFeed
import ca.betterteleqc.tv.core.data.cache.FeedCache
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Duration
import kotlin.time.toJavaDuration

class InMemoryFeedCache : FeedCache {
    val entries = linkedMapOf<String, CachedFeed>()
    var reads = 0
    var prunedBefore: Instant? = null

    override suspend fun get(url: String): CachedFeed? {
        reads++
        return entries[url]
    }

    override suspend fun put(feed: CachedFeed) {
        entries[feed.url] = feed
    }

    override suspend fun deleteOlderThan(cutoff: Instant): Int {
        prunedBefore = cutoff
        val old = entries.values.filter { it.fetchedAt.isBefore(cutoff) }.map { it.url }
        old.forEach(entries::remove)
        return old.size
    }

    override suspend fun clear() = entries.clear()
}

class MutableClock(
    var now: Instant = Instant.parse("2026-12-09T12:00:00Z"),
) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId?): Clock = this

    override fun instant(): Instant = now

    fun advance(by: Duration) {
        now = now.plus(by.toJavaDuration())
    }
}
