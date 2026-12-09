package ca.betterteleqc.tv.core.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ca.betterteleqc.tv.core.model.Favorite
import ca.betterteleqc.tv.core.model.PlaybackProgress
import ca.betterteleqc.tv.core.model.TileKind
import ca.betterteleqc.tv.core.model.VideoRef
import org.junit.After
import org.junit.Before
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

internal val T0: Instant = Instant.parse("2026-01-01T12:00:00Z")

internal fun at(minutes: Long): Instant = T0.plusSeconds(minutes * 60)

internal fun progress(
    id: String,
    updatedMinutes: Long,
    slug: String? = null,
    position: Duration = 10.minutes,
    duration: Duration = 50.minutes,
) = PlaybackProgress(
    video = VideoRef(videoId = id, adConfigId = "ad-$id"),
    title = "Title $id",
    position = position,
    duration = duration,
    updatedAt = at(updatedMinutes),
    productSlug = slug,
    subtitle = "Sub $id",
    seasonNumber = 1,
    episodeNumber = 2,
    imageUrl = "https://img/$id.jpg",
)

internal fun favorite(
    slug: String,
    addedMinutes: Long = 0,
    kind: TileKind = TileKind.Series,
) = Favorite(
    productSlug = slug,
    title = "Show $slug",
    kind = kind,
    addedAt = at(addedMinutes),
    landscapeImageUrl = "https://img/$slug-l.jpg",
    posterImageUrl = "https://img/$slug-p.jpg",
)

/** Base for tests that need the in-memory database. */
internal abstract class DatabaseTest {
    protected lateinit var db: TeleQcDatabase

    @Before
    fun openDatabase() {
        db =
            Room
                .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), TeleQcDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }

    @After
    fun closeDatabase() {
        db.close()
    }
}
