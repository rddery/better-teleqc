package ca.betterteleqc.tv.core.data.local

import app.cash.turbine.test
import ca.betterteleqc.tv.core.model.TileKind
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
internal class RoomFavoritesRepositoryTest : DatabaseTest() {
    private val repo get() = RoomFavoritesRepository(db.favoriteDao())

    @Test
    fun `favorites are most recently added first and round trip`() =
        runTest {
            val a = favorite("a", 1, TileKind.Movie)
            val b = favorite("b", 3)
            val c = favorite("c", 2, TileKind.Collection)
            repo.add(a)
            repo.add(b)
            repo.add(c)

            assertThat(repo.favorites().first()).containsExactly(b, c, a).inOrder()
        }

    @Test
    fun `add twice keeps one row`() =
        runTest {
            repo.add(favorite("a", 1))
            repo.add(favorite("a", 2))

            assertThat(repo.favorites().first()).containsExactly(favorite("a", 2))
        }

    @Test
    fun `isFavorite and the list flow emit changes`() =
        runTest {
            repo.isFavorite("a").test {
                assertThat(awaitItem()).isFalse()
                repo.add(favorite("a"))
                assertThat(awaitItem()).isTrue()
                repo.remove("a")
                assertThat(awaitItem()).isFalse()
            }
            repo.favorites().test {
                assertThat(awaitItem()).isEmpty()
                repo.add(favorite("a"))
                assertThat(awaitItem()).hasSize(1)
                repo.remove("a")
                assertThat(awaitItem()).isEmpty()
            }
        }

    @Test
    fun `toggle adds then removes and reports the new state`() =
        runTest {
            assertThat(repo.toggle(favorite("a"))).isTrue()
            assertThat(repo.isFavorite("a").first()).isTrue()

            assertThat(repo.toggle(favorite("a"))).isFalse()
            assertThat(repo.isFavorite("a").first()).isFalse()
        }

    @Test
    fun `unknown kind falls back to series`() =
        runTest {
            db.favoriteDao().upsert(favorite("a").toEntity().copy(kind = "Hologram"))

            assertThat(
                repo
                    .favorites()
                    .first()
                    .single()
                    .kind,
            ).isEqualTo(TileKind.Series)
        }

    @Test
    fun `null images round trip`() =
        runTest {
            val bare = favorite("a").copy(landscapeImageUrl = null, posterImageUrl = null)
            repo.add(bare)

            assertThat(repo.favorites().first()).containsExactly(bare)
        }
}
