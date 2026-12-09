package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.data.cache.CachedFeed
import ca.betterteleqc.tv.core.data.cache.FeedCache
import ca.betterteleqc.tv.core.data.personal.FavoritesRepository
import ca.betterteleqc.tv.core.data.personal.ProgressRepository
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.Favorite
import ca.betterteleqc.tv.core.model.PlaybackProgress
import ca.betterteleqc.tv.core.network.TeleQcJson
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterException
import ca.betterteleqc.tv.core.network.applicaster.FeedFetcher
import ca.betterteleqc.tv.core.testing.Fixtures
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Duration
import kotlin.time.toJavaDuration

const val FIXTURES = "fixtures/applicaster"

fun fixture(path: String): String = Fixtures.read("$FIXTURES/$path")

/**
 * Serves the captured Applicaster responses by URL, using the `capture-manifest.json` written by
 * tools/capture_fixtures.py (route URL → status and fixture file). Unknown URLs answer 404, like a block the
 * capture did not follow. [failing] URLs answer with the given error; [requests] records every fetch.
 */
class FixtureBackend : FeedFetcher {
    private val routes = mutableMapOf<String, Pair<Int, String>>()
    val requests = mutableListOf<HttpUrl>()

    /** URLs answered with a body (failed requests are never cached, so they are retried). */
    val served = mutableListOf<HttpUrl>()
    val failing = mutableMapOf<String, DataError>()
    var offline = false

    init {
        listOf("tv", "tv-movie").forEach { dir ->
            val index = TeleQcJson.parseToJsonElement(fixture("$dir/capture-manifest.json")).jsonObject
            index.getValue("routes").jsonObject.forEach { (name, route) ->
                val obj = route.jsonObject
                val url =
                    obj
                        .getValue("url")
                        .jsonPrimitive.content
                        .toHttpUrl()
                        .toString()
                val status = obj.getValue("status").jsonPrimitive.int
                routes[url] = status to "$dir/$name.${if (status == HTTP_OK) "json" else "txt"}"
            }
        }
    }

    override suspend fun fetch(url: HttpUrl): String {
        requests += url
        val key = url.toString()
        val route = routes[key]
        val error =
            when {
                offline -> DataError.Network
                key in failing -> failing.getValue(key)
                route == null -> DataError.NotFound
                route.first != HTTP_OK -> DataError.Server(route.first)
                else -> null
            }
        if (error != null) throw ApplicasterException(error)
        served += url
        return fixture(checkNotNull(route).second)
    }

    fun requested(fragment: String): Int = requests.count { it.toString().contains(fragment) }

    private companion object {
        const val HTTP_OK = 200
    }
}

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

class FakeProgressRepository : ProgressRepository {
    val items = MutableStateFlow<List<PlaybackProgress>>(emptyList())

    override fun observe(videoId: String): Flow<PlaybackProgress?> =
        items.map { list ->
            list.firstOrNull {
                it.video.videoId ==
                    videoId
            }
        }

    override fun continueWatching(limit: Int): Flow<List<PlaybackProgress>> = items.map { it.take(limit) }

    override suspend fun save(progress: PlaybackProgress) {
        items.value = listOf(progress) + items.value.filterNot { it.video == progress.video }
    }

    override suspend fun remove(videoId: String) {
        items.value = items.value.filterNot { it.video.videoId == videoId }
    }

    override suspend fun clear() {
        items.value = emptyList()
    }
}

class FakeFavoritesRepository : FavoritesRepository {
    val items = MutableStateFlow<List<Favorite>>(emptyList())

    override fun favorites(): Flow<List<Favorite>> = items

    override fun isFavorite(productSlug: String): Flow<Boolean> =
        items.map { list ->
            list.any {
                it.productSlug ==
                    productSlug
            }
        }

    override suspend fun add(favorite: Favorite) {
        items.value = listOf(favorite) + items.value.filterNot { it.productSlug == favorite.productSlug }
    }

    override suspend fun remove(productSlug: String) {
        items.value = items.value.filterNot { it.productSlug == productSlug }
    }

    override suspend fun toggle(favorite: Favorite): Boolean {
        val present = items.value.any { it.productSlug == favorite.productSlug }
        if (present) remove(favorite.productSlug) else add(favorite)
        return !present
    }
}
