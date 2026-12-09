package ca.betterteleqc.tv.core.data.local

import ca.betterteleqc.tv.core.data.cache.CachedFeed
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
internal class RoomFeedCacheTest : DatabaseTest() {
    private val cache get() = RoomFeedCache(db.feedCacheDao())

    @Test
    fun `get returns what was put and null for unknown urls`() =
        runTest {
            val feed = CachedFeed("https://x/a", "{\"a\":1}", at(5))
            cache.put(feed)

            assertThat(cache.get("https://x/a")).isEqualTo(feed)
            assertThat(cache.get("https://x/other")).isNull()
        }

    @Test
    fun `put overwrites the same url`() =
        runTest {
            cache.put(CachedFeed("u", "old", at(1)))
            cache.put(CachedFeed("u", "new", at(2)))

            assertThat(cache.get("u")).isEqualTo(CachedFeed("u", "new", at(2)))
        }

    @Test
    fun `deleteOlderThan removes only strictly older entries and counts them`() =
        runTest {
            cache.put(CachedFeed("a", "1", at(1)))
            cache.put(CachedFeed("b", "2", at(2)))
            cache.put(CachedFeed("c", "3", at(3)))

            assertThat(cache.deleteOlderThan(at(3))).isEqualTo(2)

            assertThat(cache.get("a")).isNull()
            assertThat(cache.get("b")).isNull()
            assertThat(cache.get("c")).isNotNull()
            assertThat(cache.deleteOlderThan(at(3))).isEqualTo(0)
        }

    @Test
    fun `clear empties the cache`() =
        runTest {
            cache.put(CachedFeed("a", "1", at(1)))
            cache.clear()

            assertThat(cache.get("a")).isNull()
        }
}
