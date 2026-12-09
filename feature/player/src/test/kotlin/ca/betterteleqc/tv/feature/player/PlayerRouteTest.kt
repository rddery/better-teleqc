package ca.betterteleqc.tv.feature.player

import ca.betterteleqc.tv.core.model.PlayNext
import ca.betterteleqc.tv.core.model.Playable
import ca.betterteleqc.tv.core.model.VideoRef
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.time.Duration.Companion.minutes

class PlayerRouteTest {
    private val playable =
        Playable(
            video = VideoRef("ref:100771740", "ad"),
            title = "Épique",
            subtitle = "S1 Épisode 1",
            productSlug = "epique",
            seasonNumber = 1,
            episodeNumber = 1,
            imageUrl = "https://img/a.jpg",
            duration = 44.minutes,
            playNext = PlayNext("https://feed/next", 42.minutes),
        )

    @Test
    fun aPlayableSurvivesTheRoute() {
        val route = PlayerRoute.of(playable)
        assertThat(route.toPlayable()).isEqualTo(playable)
        assertThat(route.toRequest().adConfigId).isEqualTo("ad")
        assertThat(route.isLive).isFalse()
    }

    @Test
    fun aPlayNextFeedWithoutChapterKeepsNoTime() {
        val route = PlayerRoute.of(playable.copy(playNext = PlayNext("https://feed/next", null)))
        assertThat(route.toPlayable()?.playNext).isEqualTo(PlayNext("https://feed/next", null))
    }

    @Test
    fun liveIsNeitherSavedNorChainedAndSendsNoAdConfiguration() {
        val route = PlayerRoute.live("6406690553112", "Télé-Québec")
        assertThat(route.toPlayable()).isNull()
        assertThat(route.toRequest().isLive).isTrue()
        assertThat(route.toRequest().adConfigId).isNull()
        assertThat(route.title).isEqualTo("Télé-Québec")
    }
}
