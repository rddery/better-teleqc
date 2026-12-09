package ca.betterteleqc.tv.core.data.local

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.minutes

@RunWith(RobolectricTestRunner::class)
internal class RoomProgressRepositoryTest : DatabaseTest() {
    private val repo get() = RoomProgressRepository(db.progressDao())

    private suspend fun ids(limit: Int = 20) = repo.continueWatching(limit).first().map { it.video.videoId }

    @Test
    fun `save round trips every field and observe emits changes`() =
        runTest {
            val first = progress("v1", 1, slug = "show")
            repo.observe("v1").test {
                assertThat(awaitItem()).isNull()
                repo.save(first)
                assertThat(awaitItem()).isEqualTo(first)
                val moved = first.copy(position = 20.minutes, updatedAt = at(9))
                repo.save(moved)
                assertThat(awaitItem()).isEqualTo(moved)
                repo.remove("v1")
                assertThat(awaitItem()).isNull()
            }
        }

    @Test
    fun `null optional fields round trip`() =
        runTest {
            val base = progress("v1", 1)
            val bare =
                base.copy(
                    video = base.video.copy(adConfigId = null),
                    subtitle = null,
                    seasonNumber = null,
                    episodeNumber = null,
                    imageUrl = null,
                )
            repo.save(bare)

            assertThat(repo.observe("v1").first()).isEqualTo(bare)
        }

    @Test
    fun `continue watching is most recent first`() =
        runTest {
            repo.save(progress("a", 1))
            repo.save(progress("b", 3))
            repo.save(progress("c", 2))

            assertThat(ids()).containsExactly("b", "c", "a").inOrder()
        }

    @Test
    fun `finished videos are excluded by percentage and by time left`() =
        runTest {
            repo.save(progress("open", 1, position = 10.minutes, duration = 50.minutes))
            repo.save(progress("pct", 2, position = 95.minutes, duration = 100.minutes))
            repo.save(progress("tail", 3, position = 49.minutes, duration = 50.minutes))

            assertThat(ids()).containsExactly("open")
        }

    @Test
    fun `only the latest row of a show appears`() =
        runTest {
            repo.save(progress("e1", 1, slug = "show"))
            repo.save(progress("e2", 5, slug = "show"))
            repo.save(progress("other", 3, slug = "other"))

            assertThat(ids()).containsExactly("e2", "other").inOrder()
        }

    @Test
    fun `a show whose latest row is finished does not appear even if an older episode is unfinished`() =
        runTest {
            repo.save(progress("e1", 1, slug = "show"))
            repo.save(progress("e2", 5, slug = "show", position = 50.minutes, duration = 50.minutes))

            assertThat(ids()).isEmpty()
        }

    @Test
    fun `rows without a show each stand alone`() =
        runTest {
            repo.save(progress("m1", 1))
            repo.save(progress("m2", 2))
            repo.save(progress("m3", 3, slug = "show"))

            assertThat(ids()).containsExactly("m3", "m2", "m1").inOrder()
        }

    @Test
    fun `limit applies after de-duplication and finished filtering`() =
        runTest {
            repo.save(progress("a1", 1, slug = "a"))
            repo.save(progress("a2", 6, slug = "a"))
            repo.save(progress("a3", 7, slug = "a"))
            repo.save(progress("b", 5, slug = "b"))
            repo.save(progress("c", 4, slug = "c"))

            assertThat(ids(limit = 2)).containsExactly("a3", "b").inOrder()
        }

    @Test
    fun `default limit is the interface default`() =
        runTest {
            repeat(25) { repo.save(progress("v$it", it.toLong())) }

            assertThat(repo.continueWatching().first()).hasSize(20)
        }

    @Test
    fun `saving again re-orders and the flow emits`() =
        runTest {
            repo.save(progress("a", 1))
            repo.save(progress("b", 2))
            repo.continueWatching(10).test {
                assertThat(awaitItem().map { it.video.videoId }).containsExactly("b", "a").inOrder()
                repo.save(progress("a", 9))
                assertThat(awaitItem().map { it.video.videoId }).containsExactly("a", "b").inOrder()
                repo.save(progress("a", 10, position = 50.minutes))
                assertThat(awaitItem().map { it.video.videoId }).containsExactly("b")
            }
        }

    @Test
    fun `remove and clear`() =
        runTest {
            repo.save(progress("a", 1))
            repo.save(progress("b", 2))
            repo.remove("a")
            assertThat(ids()).containsExactly("b")

            repo.clear()
            assertThat(ids()).isEmpty()
        }
}
