package ca.betterteleqc.tv.core.player

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ca.betterteleqc.tv.core.testing.TestStream
import com.google.common.truth.Truth.assertThat
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

/**
 * Playback of the bundled clear DASH test stream ([TestStream]) with the app's player: no network, no DRM, so it
 * runs on every emulator image. All ExoPlayer calls happen on the main thread ([onMain]); the test thread polls
 * with a timeout ([awaitUntil]) and fails fast on a player error.
 */
@RunWith(AndroidJUnit4::class)
class LocalStreamPlaybackTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val stream = TestStream.install(instrumentation.context)
    private val error = AtomicReference<PlaybackException?>()
    private lateinit var player: ExoPlayer

    /** The bundled stream as the resolver would return it: clear DASH plus the French WebVTT sidecar. */
    private val source =
        PlaybackSource(
            videoId = "local-test-stream",
            uri = stream.manifestUrl,
            format = StreamFormat.DASH,
            widevineLicenseUrl = null,
            textTracks =
                listOf(
                    TextTrack(
                        uri = stream.subtitlesUrl,
                        language = "fr",
                        label = "Français",
                        isCaptions = false,
                        isDefault = false,
                    ),
                ),
            title = "Flux de test local",
            isLive = false,
            durationMs = TestStream.DURATION_MS,
        )

    @Before
    fun createPlayer() {
        // PlayerFactory's OkHttp data source cannot read file:// URIs, so the stream is served by an interceptor.
        val client = OkHttpClient.Builder().addInterceptor(stream.interceptor).build()
        instrumentation.runOnMainSync {
            player = PlayerFactory(context, client).create()
            player.addListener(
                object : Player.Listener {
                    override fun onPlayerError(e: PlaybackException) {
                        error.set(e)
                    }
                },
            )
            player.volume = 0f
            player.setMediaItem(source.toMediaItem())
            player.prepare()
        }
    }

    @After
    fun releasePlayer() {
        instrumentation.runOnMainSync { player.release() }
    }

    @Test
    fun reachesReadyAndAdvances() {
        onMain { player.play() }
        awaitUntil("READY") { player.playbackState == Player.STATE_READY }
        awaitUntil("2 s of playback") { player.currentPosition >= ADVANCE_MS }
        assertThat(onMain { player.isPlaying }).isTrue()
    }

    @Test
    fun exposesTwoVideoSizesTwoAudioTracksAndTheCaptions() {
        awaitUntil("video, audio and text groups") {
            player.currentTracks.groups.any { it.type == C.TRACK_TYPE_TEXT } &&
                player.currentTracks.groups.any { it.type == C.TRACK_TYPE_VIDEO } &&
                player.currentTracks.groups.count { it.type == C.TRACK_TYPE_AUDIO } == AUDIO_TRACKS
        }
        val tracks = onMain { player.currentTracks }

        assertThat(
            tracks.formats(C.TRACK_TYPE_VIDEO).map { it.height },
        ).containsExactlyElementsIn(TestStream.VIDEO_HEIGHTS)
        val audio = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.map { it.getTrackFormat(0) }
        assertThat(audio.map { it.language }).containsExactly("fr", "fr")
        assertThat(audio.count { it.roleFlags and C.ROLE_FLAG_DESCRIBES_VIDEO != 0 }).isEqualTo(1)
        assertThat(tracks.formats(C.TRACK_TYPE_TEXT).map { it.language }).containsExactly("fr")
    }

    @Test
    fun maxVideoSizeKeepsTheSelectedHeightAtOrBelow480() {
        onMain {
            player.trackSelectionParameters =
                player.trackSelectionParameters
                    .buildUpon()
                    .setMaxVideoSize(Int.MAX_VALUE, CAP_HEIGHT)
                    .build()
            player.play()
        }
        awaitUntil("a selected video track") { player.currentTracks.selectedFormats(C.TRACK_TYPE_VIDEO).isNotEmpty() }
        awaitUntil("2 s of playback") { player.currentPosition >= ADVANCE_MS }
        val selected = onMain { player.currentTracks.selectedFormats(C.TRACK_TYPE_VIDEO) }
        assertThat(selected).isNotEmpty()
        assertThat(selected.map { it.height }).containsExactly(TestStream.VIDEO_HEIGHTS.first())
        assertThat(onMain { player.videoFormat?.height ?: 0 }).isAtMost(CAP_HEIGHT)
    }

    @Test
    fun captionsCanBeDisabledThenSelectedByPreferredLanguage() {
        awaitUntil("the text group") { player.currentTracks.groups.any { it.type == C.TRACK_TYPE_TEXT } }
        onMain {
            player.trackSelectionParameters =
                player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
        }
        awaitUntil("no selected text track") { player.currentTracks.selectedFormats(C.TRACK_TYPE_TEXT).isEmpty() }

        onMain {
            player.trackSelectionParameters =
                player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .setPreferredTextLanguage("fr")
                    .build()
        }
        awaitUntil("the French text track selected") {
            player.currentTracks.selectedFormats(C.TRACK_TYPE_TEXT).map { it.language } == listOf("fr")
        }
    }

    @Test
    fun seekingToTenSecondsWorks() {
        onMain { player.play() }
        awaitUntil("READY") { player.playbackState == Player.STATE_READY }
        onMain { player.seekTo(SEEK_MS) }
        awaitUntil("position past the seek target") {
            player.playbackState == Player.STATE_READY && player.currentPosition >= SEEK_MS
        }
        val position = onMain { player.currentPosition }
        assertThat(position).isAtLeast(SEEK_MS)
        assertThat(position).isLessThan(TestStream.DURATION_MS)
        val duration = onMain { player.duration }
        assertThat(duration).isAtLeast(TestStream.DURATION_MS - DURATION_SLACK_MS)
        assertThat(duration).isAtMost(TestStream.DURATION_MS + DURATION_SLACK_MS)
    }

    @Test
    fun playsToTheEnd() {
        onMain { player.play() }
        awaitUntil("STATE_ENDED", END_TIMEOUT_MS) { player.playbackState == Player.STATE_ENDED }
        assertThat(onMain { player.currentPosition }).isAtLeast(TestStream.DURATION_MS - DURATION_SLACK_MS)
    }

    private fun Tracks.formats(type: Int): List<Format> =
        groups.filter { it.type == type }.flatMap { group -> (0 until group.length).map { group.getTrackFormat(it) } }

    private fun Tracks.selectedFormats(type: Int): List<Format> =
        groups.filter { it.type == type }.flatMap { group ->
            (0 until group.length).filter { group.isTrackSelected(it) }.map { group.getTrackFormat(it) }
        }

    /** Polls [condition] on the main thread until it holds; fails on timeout or as soon as the player errors. */
    private fun awaitUntil(
        what: String,
        timeoutMs: Long = TIMEOUT_MS,
        condition: () -> Boolean,
    ) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (!onMain(condition)) {
            error.get()?.let { throw AssertionError("Player failed while waiting for $what: ${it.errorCodeName}", it) }
            if (SystemClock.elapsedRealtime() >= deadline) throw AssertionError("Timed out after $timeoutMs ms: $what")
            Thread.sleep(POLL_MS)
        }
    }

    private fun <T> onMain(block: () -> T): T {
        val value = AtomicReference<T>()
        instrumentation.runOnMainSync { value.set(block()) }
        return value.get()
    }

    private companion object {
        const val TIMEOUT_MS = 30_000L
        const val END_TIMEOUT_MS = 60_000L
        const val POLL_MS = 100L
        const val ADVANCE_MS = 2_000L
        const val SEEK_MS = 10_000L
        const val CAP_HEIGHT = 480
        const val AUDIO_TRACKS = 2
        const val DURATION_SLACK_MS = 500L
    }
}
