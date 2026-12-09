package ca.betterteleqc.tv.feature.player

import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap
import ca.betterteleqc.tv.core.model.VideoRef
import ca.betterteleqc.tv.core.player.PlaybackError
import ca.betterteleqc.tv.core.player.PlaybackRequest
import ca.betterteleqc.tv.core.player.PlaybackResult
import ca.betterteleqc.tv.core.player.brightcove.AdBreak
import ca.betterteleqc.tv.core.testing.SampleData
import ca.betterteleqc.tv.feature.player.engine.EngineError
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerViewModelTest : PlayerViewModelTestBase() {
    // --- resolving, phases, errors ---

    @Test
    fun infoComesFromTheRouteAndTheResolverGetsTheRequest() =
        vmTest {
            create(start = false)
            assertThat(state.info).isEqualTo(PlayerInfo("Épisode 1", "S1 Épisode 1", isLive = false))
            runCurrent()
            assertThat(requests.single()).isEqualTo(PlaybackRequest("ref:epique-1-1", "Épisode 1", null, false))
            assertThat(state.phase).isEqualTo(PlayerPhase.Loading)
            assertThat(engines.engines).isEmpty()
        }

    @Test
    fun liveInfo() =
        vmTest {
            create(liveRoute)
            assertThat(state.info).isEqualTo(PlayerInfo("Télé-Québec", null, isLive = true))
        }

    private fun TestScope.assertResolverFailure(
        error: PlaybackError,
        failure: PlayerFailure,
    ) {
        results += PlaybackResult.Failure(error)
        create(playbackSource = null)
        assertThat(state.phase).isEqualTo(PlayerPhase.Failed(failure))
        assertThat(engines.engines).isEmpty()
    }

    @Test
    fun geoBlockedIsShown() = vmTest { assertResolverFailure(PlaybackError.GeoBlocked("us"), PlayerFailure.GeoBlocked) }

    @Test
    fun notAvailableIsShown() = vmTest { assertResolverFailure(PlaybackError.NotAvailable, PlayerFailure.NotAvailable) }

    @Test
    fun notFoundIsShown() = vmTest { assertResolverFailure(PlaybackError.NotFound, PlayerFailure.NotFound) }

    @Test
    fun retryAfterAFailedResolveResolvesAgain() =
        vmTest {
            results += PlaybackResult.Failure(PlaybackError.Network(IOException("offline")))
            create()
            assertThat(state.phase).isEqualTo(PlayerPhase.Failed(PlayerFailure.Network))

            viewModel.onAction(PlayerAction.Retry)
            runCurrent()
            assertThat(requests).hasSize(2)
            assertThat(state.phase).isEqualTo(PlayerPhase.Ready)
            assertThat(engines.engines).hasSize(1)
        }

    @Test
    fun retryIgnoredWhenNotFailed() =
        vmTest {
            create()
            viewModel.onAction(PlayerAction.Retry)
            runCurrent()
            assertThat(engines.engines).hasSize(1)
            assertThat(requests).hasSize(1)
        }

    @Test
    fun playerErrorShowsFailureReleasesAndRetryResumesAtTheSamePosition() =
        vmTest {
            create()
            playing(120_000)
            val first = engine
            first.update { copy(positionMs = 125_000, error = EngineError(PlayerFailure.Drm)) }
            runCurrent()

            assertThat(state.phase).isEqualTo(PlayerPhase.Failed(PlayerFailure.Drm))
            assertThat(first.released).isTrue()
            assertThat(viewModel.player.value).isNull()

            viewModel.onAction(PlayerAction.Retry)
            runCurrent()
            assertThat(engines.engines).hasSize(2)
            assertThat(engine.startPositionMs).isEqualTo(125_000)
            assertThat(state.phase).isEqualTo(PlayerPhase.Ready)
            assertThat(requests).hasSize(1)
        }

    @Test
    fun liveBehindTheWindowRejoinsTheEdgeWithoutAnError() =
        vmTest {
            create(liveRoute)
            engine.update {
                copy(
                    error = EngineError(PlayerFailure.Other("BEHIND_LIVE_WINDOW"), isBehindLiveWindow = true),
                )
            }
            runCurrent()
            assertThat(engine.rejoins).isEqualTo(1)
            assertThat(state.phase).isEqualTo(PlayerPhase.Ready)
        }

    @Test
    fun stopReleasesAndStartRecreatesAtTheSamePosition() =
        vmTest {
            create()
            playing(300_000)
            val first = engine

            viewModel.onStop()
            assertThat(first.released).isTrue()
            assertThat(viewModel.player.value).isNull()

            viewModel.onStart()
            runCurrent()
            assertThat(engines.engines).hasSize(2)
            assertThat(engine.startPositionMs).isEqualTo(300_000)
            assertThat(requests).hasSize(1)
        }

    @Test
    fun startingBeforeTheResolverAnswersPlaysOnceResolved() =
        vmTest {
            create(start = false)
            viewModel.onStart()
            runCurrent()
            assertThat(engines.engines).hasSize(1)
            assertThat(state.phase).isEqualTo(PlayerPhase.Ready)
        }

    // --- resume ---

    @Test
    fun unfinishedProgressResumesFiveSecondsEarlier() =
        vmTest {
            progress.items.value = listOf(savedProgress(600_000))
            create()
            assertThat(engine.startPositionMs).isEqualTo(595_000)
        }

    @Test
    fun resumeNeverGoesBelowZero() =
        vmTest {
            progress.items.value = listOf(savedProgress(3_000))
            create()
            assertThat(engine.startPositionMs).isEqualTo(0)
        }

    @Test
    fun finishedProgressStartsOver() =
        vmTest {
            progress.items.value = listOf(savedProgress(DURATION_MS - 60_000))
            create()
            assertThat(engine.startPositionMs).isEqualTo(0)
        }

    @Test
    fun nothingSavedStartsFromTheBeginning() =
        vmTest {
            create()
            assertThat(engine.startPositionMs).isNull()
        }

    @Test
    fun liveIgnoresSavedProgress() =
        vmTest {
            progress.items.value = listOf(savedProgress(600_000).copy(video = VideoRef("live-id")))
            create(liveRoute)
            assertThat(engine.startPositionMs).isNull()
        }

    @Test
    fun preferencesAreAppliedAtPrepare() =
        vmTest {
            val wanted = PlaybackPreferences(true, "en", true, QualityCap.Max480p, autoplayNext = false)
            preferences.current.value = wanted
            create()
            assertThat(engine.preferences).isEqualTo(wanted)
            assertThat(state.tracks.quality).isEqualTo(QualityCap.Max480p)
        }

    // --- saving progress ---

    @Test
    fun savesEveryTenSecondsWhilePlaying() =
        vmTest {
            create()
            playing(1_000)
            assertThat(saved()).isEmpty()

            advanceTimeBy(10.seconds)
            runCurrent()
            assertThat(saved()).hasSize(1)
            engine.update { copy(positionMs = 11_000) }
            advanceTimeBy(10.seconds)
            runCurrent()

            assertThat(saved()).hasSize(2)
            val last = saved().last()
            assertThat(last.position).isEqualTo(11.seconds)
            assertThat(last.duration).isEqualTo(DURATION_MS.milliseconds)
            assertThat(last.updatedAt).isEqualTo(SampleData.Now)
            assertThat(last.productSlug).isEqualTo("epique")
            assertThat(last.title).isEqualTo("Épisode 1")
            assertThat(last.subtitle).isEqualTo("S1 Épisode 1")
            assertThat(last.seasonNumber).isEqualTo(1)
            assertThat(last.episodeNumber).isEqualTo(1)
            assertThat(last.imageUrl).isEqualTo("https://img/e1.jpg")
        }

    @Test
    fun savesOnPauseAndStopsTheCadence() =
        vmTest {
            create()
            playing(42_000)
            viewModel.onAction(PlayerAction.Pause)
            runCurrent()
            assertThat(saved()).hasSize(1)
            assertThat(saved().single().position).isEqualTo(42.seconds)

            advanceTimeBy(30.seconds)
            runCurrent()
            assertThat(saved()).hasSize(1)
        }

    @Test
    fun savesWhenTheScreenStops() =
        vmTest {
            create()
            playing(77_000)
            viewModel.onStop()
            runCurrent()
            assertThat(saved().last().position).isEqualTo(77.seconds)
        }

    @Test
    fun savesWhenLeaving() =
        vmTest {
            create()
            playing(88_000)
            store.clear()
            runCurrent()
            assertThat(saved().last().position).isEqualTo(88.seconds)
            assertThat(engine.released).isTrue()
        }

    @Test
    fun savesTheEndWithPositionEqualToDuration() =
        vmTest {
            create()
            playing(DURATION_MS - 1_000)
            engine.update { copy(isEnded = true, playWhenReady = false) }
            runCurrent()
            assertThat(saved().last().position).isEqualTo(DURATION_MS.milliseconds)
            assertThat(saved().last().isFinished).isTrue()
        }

    @Test
    fun liveIsNeverSaved() =
        vmTest {
            create(liveRoute)
            playing(50_000, durationMs = 0)
            advanceTimeBy(25.seconds)
            viewModel.onAction(PlayerAction.Pause)
            runCurrent()
            viewModel.onStop()
            runCurrent()
            assertThat(progress.saves).isEmpty()
        }

    @Test
    fun nothingIsSavedBeforeTheDurationIsKnown() =
        vmTest {
            create(playbackSource = source.copy(durationMs = null))
            playing(5_000, durationMs = 0)
            advanceTimeBy(10.seconds)
            runCurrent()
            assertThat(progress.saves).isEmpty()
        }

    // --- timeline ---

    @Test
    fun adBreaksAndInAd() =
        vmTest {
            create(
                playbackSource =
                    source.copy(
                        adBreaks = listOf(AdBreak(0, 30_000), AdBreak(600_000, 45_000), AdBreak(900_000, 0)),
                    ),
            )
            assertThat(state.timeline.adBreaks)
                .containsExactly(AdBreakMark(0, 30_000), AdBreakMark(600_000, 45_000), AdBreakMark(900_000, 0))
                .inOrder()
            playing(10_000)
            assertThat(state.timeline.inAd).isTrue()
            playing(30_000)
            assertThat(state.timeline.inAd).isFalse()
            playing(600_000)
            assertThat(state.timeline.inAd).isTrue()
            playing(645_000)
            assertThat(state.timeline.inAd).isFalse()
            playing(900_000)
            assertThat(state.timeline.inAd).isFalse()
        }

    @Test
    fun playbackStatusFollowsTheEngine() =
        vmTest {
            create()
            assertThat(state.playback.isBuffering).isTrue()
            engine.update { copy(isBuffering = false, positionMs = 5_000, durationMs = 0, bufferedMs = 9_000) }
            runCurrent()
            assertThat(state.playback)
                .isEqualTo(PlaybackStatus(true, false, 5_000, DURATION_MS, 9_000, false))
        }

    // --- seeking and play/pause ---

    @Test
    fun seekIsClampedToTheVideo() =
        vmTest {
            create()
            playing(5_000)
            viewModel.onAction(PlayerAction.SeekBy(-10_000))
            viewModel.onAction(PlayerAction.SeekBy(10_000))
            viewModel.onAction(PlayerAction.SeekTo(DURATION_MS + 50_000))
            viewModel.onAction(PlayerAction.SeekTo(-1))
            assertThat(engine.seeks).containsExactly(0L, 10_000L, DURATION_MS, 0L).inOrder()
        }

    @Test
    fun noSeekingInAnAd() =
        vmTest {
            create(playbackSource = source.copy(adBreaks = listOf(AdBreak(0, 30_000))))
            playing(10_000)
            viewModel.onAction(PlayerAction.SeekBy(10_000))
            viewModel.onAction(PlayerAction.SeekTo(500_000))
            assertThat(engine.seeks).isEmpty()
        }

    @Test
    fun noSeekingLive() =
        vmTest {
            create(liveRoute)
            playing(10_000, durationMs = 0)
            viewModel.onAction(PlayerAction.SeekBy(10_000))
            viewModel.onAction(PlayerAction.SeekTo(5_000))
            assertThat(engine.seeks).isEmpty()
        }

    @Test
    fun playPauseToggles() =
        vmTest {
            create()
            playing(1_000)
            viewModel.onAction(PlayerAction.PlayPause)
            runCurrent()
            assertThat(state.playback.isPlaying).isFalse()
            viewModel.onAction(PlayerAction.PlayPause)
            runCurrent()
            assertThat(state.playback.isPlaying).isTrue()
            viewModel.onAction(PlayerAction.Pause)
            runCurrent()
            assertThat(state.playback.isPlaying).isFalse()
            viewModel.onAction(PlayerAction.Play)
            runCurrent()
            assertThat(state.playback.isPlaying).isTrue()
        }

    @Test
    fun actionsBeforeTheEngineExistAreIgnored() =
        vmTest {
            create(start = false)
            runCurrent()
            viewModel.onAction(PlayerAction.PlayPause)
            viewModel.onAction(PlayerAction.SeekBy(10_000))
            viewModel.onAction(PlayerAction.SelectSubtitles(null))
            viewModel.onAction(PlayerAction.SelectAudio("a"))
            viewModel.onAction(PlayerAction.PlayNextNow)
            assertThat(engines.engines).isEmpty()
        }
}
