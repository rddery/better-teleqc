package ca.betterteleqc.tv.feature.player.engine

import android.content.Context
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.test.core.app.ApplicationProvider
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap
import ca.betterteleqc.tv.core.player.PlaybackSource
import ca.betterteleqc.tv.core.player.StreamFormat
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The thin engine over a real (Robolectric) ExoPlayer; the stream itself is exercised on the emulator. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExoPlaybackEngineTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var engine: ExoPlaybackEngine

    private val source =
        PlaybackSource(
            videoId = "id",
            uri = "https://cdn.example/master.m3u8",
            format = StreamFormat.HLS,
            widevineLicenseUrl = null,
            textTracks = emptyList(),
            title = "t",
            isLive = false,
            durationMs = null,
        )

    @Before
    fun setUp() {
        engine = ExoPlaybackEngine(TestExoPlayerBuilder(context).build())
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @After
    fun tearDown() = engine.release()

    @Test
    fun prepareAppliesPreferencesAndStartsPlaying() {
        engine.prepare(source, 5_000, PlaybackPreferences(true, "fr", true, QualityCap.Max480p))
        val parameters = engine.player.trackSelectionParameters
        assertThat(parameters.maxVideoHeight).isEqualTo(480)
        assertThat(parameters.preferredTextLanguages).containsExactly("fr")
        assertThat(parameters.preferredAudioRoleFlags).isEqualTo(C.ROLE_FLAG_DESCRIBES_VIDEO)
        assertThat(engine.player.playWhenReady).isTrue()
        assertThat(engine.state.value.playWhenReady).isTrue()
        assertThat(engine.state.value.isBuffering).isTrue()
        assertThat(engine.state.value.textTracks).isEmpty()
    }

    @Test
    fun commandsReachThePlayer() {
        engine.prepare(source, null, PlaybackPreferences())
        engine.pause()
        idle()
        assertThat(engine.player.playWhenReady).isFalse()
        assertThat(engine.state.value.playWhenReady).isFalse()
        engine.play()
        idle()
        assertThat(engine.player.playWhenReady).isTrue()

        engine.setQualityCap(QualityCap.Max720p)
        assertThat(engine.player.trackSelectionParameters.maxVideoHeight).isEqualTo(720)
        engine.setQualityCap(QualityCap.Auto)
        assertThat(engine.player.trackSelectionParameters.maxVideoHeight).isEqualTo(Int.MAX_VALUE)

        engine.selectText(null)
        assertThat(engine.player.trackSelectionParameters.disabledTrackTypes).contains(C.TRACK_TYPE_TEXT)
        // Unknown ids are ignored.
        engine.selectText("text:9:9")
        engine.selectAudio("audio:0:0")
        engine.selectAudio("garbage")
        engine.refreshPosition()
        idle()
        assertThat(engine.state.value.positionMs).isEqualTo(0)
    }

    @Test
    fun rejoinLiveClearsTheError() {
        engine.prepare(source.copy(isLive = true), null, PlaybackPreferences())
        engine.rejoinLive()
        assertThat(engine.state.value.error).isNull()
        assertThat(engine.state.value.durationMs).isEqualTo(0)
    }
}
