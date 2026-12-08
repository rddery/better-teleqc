package ca.betterteleqc.tv.core.player

import android.content.Context
import android.media.MediaDrm
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ca.betterteleqc.tv.core.network.TeleQcJson
import ca.betterteleqc.tv.core.network.teleQcOkHttpClient
import ca.betterteleqc.tv.core.player.brightcove.BrightcoveConfig
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * End to end on a device or emulator: Brightcove Playback API → selected source → ExoPlayer with Widevine.
 * Live is not geo-blocked, so this runs from CI runners in the US. Needs network and Widevine; skipped (not
 * failed) when the image has no Widevine.
 */
@RunWith(AndroidJUnit4::class)
class LivePlaybackTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val client = teleQcOkHttpClient()
    private val resolver =
        BrightcovePlaybackResolver(
            api = brightcoveRetrofit(BrightcoveConfig.BASE_URL, client, TeleQcJson),
            okHttpClient = client,
            json = TeleQcJson,
            drm = MediaDrmCapabilities(),
        )

    @Test
    fun teleQuebecLivePlays() = assertLivePlays("6406690553112")

    @Test
    fun jeunesseLivePlays() = assertLivePlays("6391090845112")

    private fun assertLivePlays(videoId: String) {
        val widevine = MediaDrm.isCryptoSchemeSupported(C.WIDEVINE_UUID)
        if (widevine) {
            MediaDrm(C.WIDEVINE_UUID).use { drm ->
                Log.i(TAG, "Widevine securityLevel=${drm.getPropertyString("securityLevel")}")
            }
        }
        assumeTrue("Widevine is not available on this device", widevine)

        val result = runBlocking { resolver.resolve(PlaybackRequest(videoId, isLive = true)) }
        assertWithMessage("resolve $videoId: $result").that(result).isInstanceOf(PlaybackResult.Success::class.java)
        val source = (result as PlaybackResult.Success).source
        assertThat(source.format).isEqualTo(StreamFormat.DASH)

        val ready = CountDownLatch(1)
        val error = AtomicReference<PlaybackException?>()
        lateinit var player: ExoPlayer
        instrumentation.runOnMainSync {
            player = PlayerFactory(context, client).create()
            player.addListener(
                object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_READY) ready.countDown()
                    }

                    override fun onPlayerError(e: PlaybackException) {
                        error.set(e)
                        ready.countDown()
                    }
                },
            )
            player.volume = 0f
            player.setMediaItem(source.toMediaItem())
            player.prepare()
            player.play()
        }
        try {
            assertWithMessage("$videoId reached READY within ${READY_TIMEOUT_S}s")
                .that(ready.await(READY_TIMEOUT_S, TimeUnit.SECONDS))
                .isTrue()
            error.get()?.let { throw AssertionError("$videoId failed: ${it.errorCodeName}", it) }

            val start = onMain { player.programTimeMs() }
            Thread.sleep(PLAY_FOR_MS)
            val end = onMain { player.programTimeMs() }
            error.get()?.let { throw AssertionError("$videoId failed while playing: ${it.errorCodeName}", it) }
            Log.i(
                TAG,
                "$videoId advanced ${end - start} ms in $PLAY_FOR_MS ms (window moved ${end.windowMoveFrom(start)})",
            )
            assertWithMessage("$videoId programme time advanced").that(end - start).isAtLeast(PLAY_FOR_MS / 2)
        } finally {
            instrumentation.runOnMainSync { player.release() }
        }
    }

    /**
     * Wall-clock time of the frame being played. For live, [Player.getCurrentPosition] is relative to the start of
     * the timeshift window, which slides one segment (6 s) at a time, so it can go backwards while playing.
     */
    private fun ExoPlayer.programTimeMs(): ProgramTime {
        val window = currentTimeline.getWindow(currentMediaItemIndex, Timeline.Window())
        assertWithMessage(
            "live window has a wall-clock start",
        ).that(window.windowStartTimeMs).isNotEqualTo(C.TIME_UNSET)
        return ProgramTime(window.windowStartTimeMs, currentPosition)
    }

    private data class ProgramTime(
        val windowStartMs: Long,
        val positionMs: Long,
    ) {
        operator fun minus(other: ProgramTime): Long =
            (windowStartMs + positionMs) - (other.windowStartMs + other.positionMs)

        fun windowMoveFrom(other: ProgramTime): Long = windowStartMs - other.windowStartMs
    }

    private fun <T> onMain(block: () -> T): T {
        val value = AtomicReference<T>()
        instrumentation.runOnMainSync { value.set(block()) }
        return value.get()
    }

    private companion object {
        const val TAG = "LivePlaybackTest"
        const val READY_TIMEOUT_S = 45L
        const val PLAY_FOR_MS = 5_000L
    }
}
