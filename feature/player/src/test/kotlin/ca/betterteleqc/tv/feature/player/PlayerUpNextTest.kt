package ca.betterteleqc.tv.feature.player

import app.cash.turbine.test
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.toPlayable
import ca.betterteleqc.tv.core.testing.SampleData
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerUpNextTest : PlayerViewModelTestBase() {
    // --- next episode and up next ---

    @Test
    fun nextEpisodeFromThePlayNextFeed() =
        vmTest {
            catalog.playNextTiles[FEED] = nextTile()
            create(episodeRoute.copy(playNextFeedUrl = FEED, playNextAtMs = 2_500_000))
            assertThat(state.timeline.playNextAtMs).isEqualTo(2_500_000)
            playing(2_499_000)
            assertThat(state.upNext).isNull()
            playing(2_500_000)
            val card = state.upNext!!
            assertThat(card.title).isEqualTo("Épisode 2")
            assertThat(card.subtitle).isEqualTo("Saison 1 · Épisode 2")
            assertThat(card.imageUrl).isNotNull()
            assertThat(card.countdownSeconds).isEqualTo(10)
        }

    @Test
    fun nextEpisodeFromTheEpisodeNumbersAppearsThirtySecondsBeforeTheEnd() =
        vmTest {
            catalog.episodesState("epique", 1).value = LoadState.Ready(SampleData.episodes(1, 3))
            create()
            assertThat(state.timeline.playNextAtMs).isEqualTo(DURATION_MS - 30_000)
            playing(DURATION_MS - 31_000)
            assertThat(state.upNext).isNull()
            playing(DURATION_MS - 30_000)
            assertThat(state.upNext?.title).isEqualTo("Épisode 2")
        }

    @Test
    fun lastEpisodeOfASeasonChainsToTheNextSeason() =
        vmTest {
            val last = episodeRoute.copy(episodeNumber = 3)
            catalog.episodesState("epique", 1).value = LoadState.Ready(SampleData.episodes(1, 3))
            catalog.productState("epique").value = LoadState.Ready(SampleData.series())
            catalog.episodesState("epique", 2).value = LoadState.Ready(SampleData.episodes(2, 4).reversed())
            create(last)
            playing(DURATION_MS - 20_000)
            assertThat(state.upNext?.subtitle).isEqualTo("Saison 2 · Épisode 1")
        }

    @Test
    fun lastEpisodeOfTheLastSeasonHasNoNext() =
        vmTest {
            val last = episodeRoute.copy(seasonNumber = 2, episodeNumber = 4)
            catalog.episodesState("epique", 2).value = LoadState.Ready(SampleData.episodes(2, 4))
            catalog.productState("epique").value = LoadState.Ready(SampleData.series())
            create(last)
            playing(DURATION_MS - 10_000)
            assertThat(state.upNext).isNull()
            assertThat(state.timeline.playNextAtMs).isNull()
        }

    @Test
    fun aFilmOrClipHasNoNextAndDoesNotAskTheCatalog() =
        vmTest {
            create(PlayerRoute(videoId = "ref:film", title = "Le film"))
            playing(DURATION_MS - 10_000)
            assertThat(state.upNext).isNull()
            assertThat(catalog.refreshes).isEmpty()
        }

    @Test
    fun catalogErrorsMeanNoNext() =
        vmTest {
            catalog.error = DataError.Network
            create(episodeRoute.copy(playNextFeedUrl = FEED))
            playing(DURATION_MS - 10_000)
            assertThat(state.upNext).isNull()
        }

    @Test
    fun failedEpisodeLoadMeansNoNext() =
        vmTest {
            catalog.episodesState("epique", 1).value = LoadState.Failed(DataError.NotFound)
            create()
            playing(DURATION_MS - 10_000)
            assertThat(state.upNext).isNull()
        }

    @Test
    fun liveNeverLooksForANextEpisode() =
        vmTest {
            create(liveRoute)
            playing(10_000, durationMs = 0)
            assertThat(state.upNext).isNull()
            assertThat(state.timeline.playNextAtMs).isNull()
        }

    @Test
    fun countdownTicksAndThenPlaysTheNextEpisode() =
        vmTest {
            catalog.playNextTiles[FEED] = nextTile()
            create(episodeRoute.copy(playNextFeedUrl = FEED, playNextAtMs = 2_500_000))
            viewModel.events.test {
                playing(2_500_000)
                assertThat(state.upNext?.countdownSeconds).isEqualTo(10)
                advanceTimeBy(1_001.milliseconds)
                runCurrent()
                assertThat(state.upNext?.countdownSeconds).isEqualTo(9)
                advanceTimeBy(8.seconds)
                runCurrent()
                assertThat(state.upNext?.countdownSeconds).isEqualTo(1)
                expectNoEvents()
                advanceTimeBy(1.seconds)
                runCurrent()

                val event = awaitItem() as PlayerEvent.PlayNext
                assertThat(event.route).isEqualTo(PlayerRoute.of(checkNotNull(nextTile().toPlayable())))
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(saved()).isNotEmpty()
        }

    @Test
    fun dismissHidesTheCardAndCancelsAutoplay() =
        vmTest {
            catalog.playNextTiles[FEED] = nextTile()
            create(episodeRoute.copy(playNextFeedUrl = FEED, playNextAtMs = 2_500_000))
            viewModel.events.test {
                playing(2_500_000)
                viewModel.onAction(PlayerAction.DismissUpNext)
                assertThat(state.upNext).isNull()
                advanceTimeBy(30.seconds)
                runCurrent()
                expectNoEvents()
                playing(2_501_000)
                assertThat(state.upNext).isNull()

                engine.update { copy(isEnded = true, playWhenReady = false) }
                runCurrent()
                assertThat(awaitItem()).isEqualTo(PlayerEvent.Close)
            }
        }

    @Test
    fun playNextNowSavesAndEmitsTheNextRoute() =
        vmTest {
            catalog.playNextTiles[FEED] = nextTile()
            create(episodeRoute.copy(playNextFeedUrl = FEED, playNextAtMs = 2_500_000))
            viewModel.events.test {
                playing(2_510_000)
                viewModel.onAction(PlayerAction.PlayNextNow)
                runCurrent()
                assertThat((awaitItem() as PlayerEvent.PlayNext).route.videoId).isEqualTo("ref:epique-1-2")
                assertThat(saved().last().position).isEqualTo(2_510.seconds)
                advanceTimeBy(30.seconds)
                expectNoEvents()
            }
        }

    @Test
    fun autoplayOffShowsTheCardWithoutACountdownAndClosesAtTheEnd() =
        vmTest {
            preferences.current.value = PlaybackPreferences(autoplayNext = false)
            catalog.playNextTiles[FEED] = nextTile()
            create(episodeRoute.copy(playNextFeedUrl = FEED, playNextAtMs = 2_500_000))
            viewModel.events.test {
                playing(2_500_000)
                assertThat(state.upNext?.countdownSeconds).isNull()
                advanceTimeBy(20.seconds)
                expectNoEvents()
                engine.update { copy(isEnded = true, playWhenReady = false) }
                runCurrent()
                assertThat(awaitItem()).isEqualTo(PlayerEvent.Close)
            }
        }

    @Test
    fun endingWithANextEpisodeAndAutoplayPlaysIt() =
        vmTest {
            catalog.playNextTiles[FEED] = nextTile()
            create(episodeRoute.copy(playNextFeedUrl = FEED))
            viewModel.events.test {
                playing(DURATION_MS - 1_000)
                engine.update { copy(isEnded = true, playWhenReady = false, positionMs = DURATION_MS) }
                runCurrent()
                assertThat(awaitItem()).isInstanceOf(PlayerEvent.PlayNext::class.java)
            }
        }

    @Test
    fun endingWithoutANextEpisodeCloses() =
        vmTest {
            create(PlayerRoute(videoId = "ref:film"))
            viewModel.events.test {
                playing(DURATION_MS - 1_000)
                engine.update { copy(isEnded = true, playWhenReady = false) }
                runCurrent()
                assertThat(awaitItem()).isEqualTo(PlayerEvent.Close)
                expectNoEvents()
            }
        }

    @Test
    fun seekingBackBeforeTheCreditsHidesTheCardAndRestartsTheCountdownLater() =
        vmTest {
            catalog.playNextTiles[FEED] = nextTile()
            create(episodeRoute.copy(playNextFeedUrl = FEED, playNextAtMs = 2_500_000))
            playing(2_500_000)
            advanceTimeBy(4.seconds)
            runCurrent()
            assertThat(state.upNext?.countdownSeconds).isEqualTo(6)
            playing(2_000_000)
            assertThat(state.upNext).isNull()
            playing(2_500_000)
            assertThat(state.upNext?.countdownSeconds).isEqualTo(10)
        }
}
