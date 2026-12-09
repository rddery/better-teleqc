package ca.betterteleqc.tv.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Instant
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class PlayableTest {
    private val video = VideoRef("ref:100771740", "ad")
    private val images =
        listOf(Image("https://img/a-496.jpg", 496, 279), Image("https://img/a-1920.jpg", 1920, 1080))
    private val episode =
        Tile(
            id = "e1",
            kind = TileKind.Video,
            title = "Épique",
            destination = Destination.Product("epique"),
            subtitle = "S1 Épisode 1",
            artwork = Artwork(mapOf(AspectRatio.Landscape to images)),
            video = video,
            productSlug = "epique",
            seasonNumber = 1,
            episodeNumber = 1,
            duration = 44.minutes,
            playNext = PlayNext("https://feed/next", 42.minutes),
        )

    @Test
    fun aTileWithAVideoCarriesWhatThePlayerShowsAndSaves() {
        assertThat(episode.toPlayable())
            .isEqualTo(
                Playable(
                    video = video,
                    title = "Épique",
                    subtitle = "S1 Épisode 1",
                    productSlug = "epique",
                    seasonNumber = 1,
                    episodeNumber = 1,
                    imageUrl = "https://img/a-496.jpg",
                    duration = 44.minutes,
                    playNext = PlayNext("https://feed/next", 42.minutes),
                ),
            )
    }

    @Test
    fun aPlayDestinationCountsAsAVideo() {
        val clip = episode.copy(video = null, destination = Destination.Play(Playable(video, "Clip")))
        assertThat(clip.toPlayable()?.video).isEqualTo(video)
    }

    @Test
    fun aTileWithoutVideoIsNotPlayable() {
        assertThat(episode.copy(video = null).toPlayable()).isNull()
    }

    @Test
    fun savedProgressPlaysAgainWithItsDetails() {
        val progress =
            PlaybackProgress(
                video = video,
                title = "Épique",
                position = 10.minutes,
                duration = 44.minutes,
                updatedAt = Instant.EPOCH,
                productSlug = "epique",
                subtitle = "S1 Épisode 1",
                seasonNumber = 1,
                episodeNumber = 1,
                imageUrl = "https://img/a-496.jpg",
            )
        assertThat(progress.toPlayable())
            .isEqualTo(episode.toPlayable()!!.copy(playNext = null))
        assertThat(progress.copy(duration = 0.seconds).toPlayable().duration).isNull()
    }
}
