package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.data.cache.CachedFeed
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterException
import ca.betterteleqc.tv.core.network.applicaster.FeedFetcher
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaDuration

class FeedStoreTest {
    private val url = "https://api.pc-cms.tele.quebec/api/applicaster/v1/tv/pages/home".toHttpUrl()
    private val clock = MutableClock()
    private val cache = InMemoryFeedCache()
    private val fetcher = ScriptedFetcher()
    private val store = FeedStore(fetcher, cache, clock)

    /** Answers with [body] (or throws [error]) and counts calls. */
    private class ScriptedFetcher : FeedFetcher {
        var body = "fresh"
        var error: DataError? = null
        var calls = 0

        override suspend fun fetch(url: HttpUrl): String {
            calls++
            error?.let { throw ApplicasterException(it) }
            return body
        }
    }

    private fun decode(body: String): String =
        if (body == "garbage") throw ApplicasterException(DataError.Parse) else body.uppercase()

    private fun seed(
        body: String,
        age: kotlin.time.Duration,
    ) {
        cache.entries[url.toString()] = CachedFeed(url.toString(), body, clock.now.minus(age.toJavaDuration()))
    }

    @Test
    fun `no cache fetches, decodes and stores on disk and in memory`() =
        runTest {
            val result = store.read(url, FeedKind.Page, ReadPolicy.CacheFirst, ::decode)

            assertThat(result.value).isEqualTo("FRESH")
            assertThat(result.isStale).isFalse()
            assertThat(cache.entries.getValue(url.toString()).body).isEqualTo("fresh")

            val reads = cache.reads
            store.read(url, FeedKind.Page, ReadPolicy.Fresh, ::decode)
            assertThat(cache.reads).isEqualTo(reads) // served from memory
            assertThat(fetcher.calls).isEqualTo(1)
        }

    @Test
    fun `cache first returns a stale copy without touching the network`() =
        runTest {
            seed("old", age = 2.days)

            val result = store.read(url, FeedKind.Page, ReadPolicy.CacheFirst, ::decode)

            assertThat(result.value).isEqualTo("OLD")
            assertThat(result.isStale).isTrue()
            assertThat(fetcher.calls).isEqualTo(0)
        }

    @Test
    fun `fresh policy uses a copy within its ttl and refetches a stale one`() =
        runTest {
            seed("recent", age = 5.minutes)
            assertThat(store.read(url, FeedKind.Page, ReadPolicy.Fresh, ::decode).value).isEqualTo("RECENT")
            assertThat(fetcher.calls).isEqualTo(0)

            clock.advance(6.minutes)
            val refreshed = store.read(url, FeedKind.Page, ReadPolicy.Fresh, ::decode)
            assertThat(refreshed.value).isEqualTo("FRESH")
            assertThat(refreshed.fetchedAt).isEqualTo(clock.now)
            assertThat(fetcher.calls).isEqualTo(1)
        }

    @Test
    fun `network policy always fetches`() =
        runTest {
            seed("recent", age = 1.minutes)

            assertThat(store.read(url, FeedKind.Page, ReadPolicy.Network, ::decode).value).isEqualTo("FRESH")
            assertThat(fetcher.calls).isEqualTo(1)
        }

    @Test
    fun `failed refresh falls back to the cached copy and reports the error`() =
        runTest {
            seed("old", age = 1.days)
            fetcher.error = DataError.Network

            val result = store.read(url, FeedKind.Page, ReadPolicy.Network, ::decode)

            assertThat(result.value).isEqualTo("OLD")
            assertThat(result.isStale).isTrue()
            assertThat(result.refreshError).isEqualTo(DataError.Network)
        }

    @Test
    fun `failure with nothing cached throws`() =
        runTest {
            fetcher.error = DataError.Server(503)

            val e = runCatching { store.read(url, FeedKind.Page, ReadPolicy.CacheFirst, ::decode) }.exceptionOrNull()
            assertThat((e as ApplicasterException).error).isEqualTo(DataError.Server(503))
        }

    @Test
    fun `a body that does not decode is never stored and the good copy survives`() =
        runTest {
            seed("good", age = 1.days)
            fetcher.body = "garbage"

            val result = store.read(url, FeedKind.Page, ReadPolicy.Network, ::decode)

            assertThat(result.value).isEqualTo("GOOD")
            assertThat(result.refreshError).isEqualTo(DataError.Parse)
            assertThat(cache.entries.getValue(url.toString()).body).isEqualTo("good")
        }

    @Test
    fun `decoder bugs surfacing as IllegalArgumentException count as parse errors`() =
        runTest {
            val e =
                runCatching {
                    store.read(url, FeedKind.Page, ReadPolicy.Network) { require(false) { "bad" } }
                }.exceptionOrNull()
            assertThat((e as ApplicasterException).error).isEqualTo(DataError.Parse)
        }

    @Test
    fun `a cached body that no longer decodes counts as absent`() =
        runTest {
            seed("garbage", age = 1.minutes)

            assertThat(store.read(url, FeedKind.Page, ReadPolicy.CacheFirst, ::decode).value).isEqualTo("FRESH")
            assertThat(fetcher.calls).isEqualTo(1)
        }

    @Test
    fun `kinds that are not persisted never touch the disk cache`() =
        runTest {
            store.read(url, FeedKind.Schedule, ReadPolicy.Fresh, ::decode)

            assertThat(cache.entries).isEmpty()
            assertThat(cache.reads).isEqualTo(0)
            // Still served from memory while fresh.
            store.read(url, FeedKind.Schedule, ReadPolicy.Fresh, ::decode)
            assertThat(fetcher.calls).isEqualTo(1)
        }

    @Test
    fun `a copy dated in the future (clock moved back) is stale`() =
        runTest {
            seed("future", age = (-1).days)

            assertThat(store.read(url, FeedKind.Page, ReadPolicy.CacheFirst, ::decode).isStale).isTrue()
        }

    @Test
    fun `old disk entries are pruned once per process`() =
        runTest {
            cache.entries["old"] = CachedFeed("old", "x", clock.now.minus(8.days.toJavaDuration()))
            cache.entries["recent"] = CachedFeed("recent", "x", clock.now.minus(1.days.toJavaDuration()))

            store.read(url, FeedKind.Page, ReadPolicy.Fresh, ::decode)
            assertThat(cache.entries.keys).containsExactly("recent", url.toString())
            assertThat(cache.prunedBefore).isEqualTo(clock.now.minus(FeedStore.MAX_AGE.toJavaDuration()))

            cache.prunedBefore = null
            store.read(url, FeedKind.Page, ReadPolicy.Network, ::decode)
            assertThat(cache.prunedBefore).isNull()
        }

    @Test
    fun `memory keeps the most recently used feeds`() =
        runTest {
            val urls = (0..70).map { "https://api.pc-cms.tele.quebec/api/applicaster/v1/tv/x/$it".toHttpUrl() }
            urls.forEach { store.read(it, FeedKind.Schedule, ReadPolicy.Fresh, ::decode) }
            val calls = fetcher.calls

            store.read(urls.last(), FeedKind.Schedule, ReadPolicy.Fresh, ::decode)
            assertThat(fetcher.calls).isEqualTo(calls)
            store.read(urls.first(), FeedKind.Schedule, ReadPolicy.Fresh, ::decode)
            assertThat(fetcher.calls).isEqualTo(calls + 1)
        }
}
