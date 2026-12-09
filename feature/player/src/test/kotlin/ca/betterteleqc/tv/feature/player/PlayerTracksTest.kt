package ca.betterteleqc.tv.feature.player

import ca.betterteleqc.tv.core.model.QualityCap
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerTracksTest : PlayerViewModelTestBase() {
    // --- tracks ---

    @Test
    fun trackMenuReflectsTheEngine() =
        vmTest {
            create()
            engine.update {
                copy(
                    textTracks =
                        listOf(
                            track("t1", "Français", selected = true),
                            track("t2", "Français (malentendants)", accessibility = true),
                        ),
                    audioTracks =
                        listOf(
                            track("a1", "Français", selected = true),
                            track("a2", "Vidéodescription", accessibility = true, described = true),
                        ),
                )
            }
            runCurrent()
            assertThat(state.tracks.subtitles)
                .containsExactly(
                    TrackOption("t1", "Français", "fr", selected = true, isAccessibility = false),
                    TrackOption("t2", "Français (malentendants)", "fr", selected = false, isAccessibility = true),
                ).inOrder()
            assertThat(state.tracks.audio.map { it.label }).containsExactly("Français", "Vidéodescription").inOrder()
        }

    @Test
    fun aSingleAudioTrackIsHidden() =
        vmTest {
            create()
            engine.update { copy(audioTracks = listOf(track("a1", "Français", selected = true))) }
            runCurrent()
            assertThat(state.tracks.audio).isEmpty()
        }

    @Test
    fun choosingSubtitlesAppliesAtOnceAndBecomesTheDefault() =
        vmTest {
            create()
            engine.update {
                copy(
                    textTracks = listOf(track("t1", "English", language = "en-CA"), track("t2", "Français")),
                )
            }
            runCurrent()

            viewModel.onAction(PlayerAction.SelectSubtitles("t1"))
            runCurrent()
            assertThat(
                state.tracks.subtitles
                    .single { it.selected }
                    .id,
            ).isEqualTo("t1")
            assertThat(preferences.current.value.subtitlesEnabled).isTrue()
            assertThat(preferences.current.value.language).isEqualTo("en")

            viewModel.onAction(PlayerAction.SelectSubtitles(null))
            runCurrent()
            assertThat(state.tracks.subtitles.none { it.selected }).isTrue()
            assertThat(preferences.current.value.subtitlesEnabled).isFalse()
            assertThat(preferences.current.value.language).isEqualTo("en")
        }

    @Test
    fun choosingDescribedVideoTurnsThePreferenceOnAndAnotherTrackOff() =
        vmTest {
            create()
            engine.update {
                copy(
                    audioTracks =
                        listOf(
                            track("a1", "Français", selected = true),
                            track("a2", "Vidéodescription", accessibility = true, described = true),
                        ),
                )
            }
            runCurrent()

            viewModel.onAction(PlayerAction.SelectAudio("a2"))
            runCurrent()
            assertThat(
                state.tracks.audio
                    .single { it.selected }
                    .id,
            ).isEqualTo("a2")
            assertThat(preferences.current.value.describedVideo).isTrue()

            viewModel.onAction(PlayerAction.SelectAudio("a1"))
            runCurrent()
            assertThat(preferences.current.value.describedVideo).isFalse()
        }

    @Test
    fun choosingAQualityCapAppliesAndBecomesTheDefault() =
        vmTest {
            create()
            viewModel.onAction(PlayerAction.SelectQuality(QualityCap.Max720p))
            runCurrent()
            assertThat(engine.appliedQuality).isEqualTo(QualityCap.Max720p)
            assertThat(state.tracks.quality).isEqualTo(QualityCap.Max720p)
            assertThat(preferences.current.value.quality).isEqualTo(QualityCap.Max720p)
        }
}
