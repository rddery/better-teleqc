package ca.betterteleqc.tv.feature.player

import android.content.Context
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap
import ca.betterteleqc.tv.core.player.PlaybackRequest
import ca.betterteleqc.tv.core.player.PlaybackResolver
import ca.betterteleqc.tv.core.player.PlaybackResult
import ca.betterteleqc.tv.core.player.PlaybackSource
import ca.betterteleqc.tv.core.player.PlayerFactory
import ca.betterteleqc.tv.core.player.StreamFormat
import ca.betterteleqc.tv.core.player.TextTrack
import ca.betterteleqc.tv.core.testing.FakeCatalogRepository
import ca.betterteleqc.tv.core.testing.FakePlaybackPreferencesRepository
import ca.betterteleqc.tv.core.testing.FakeProgressRepository
import ca.betterteleqc.tv.core.testing.TestStream
import ca.betterteleqc.tv.feature.player.engine.ExoPlaybackEngineFactory
import com.google.common.collect.Range
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * The whole player on a device: [PlayerScreen] with the real [PlayerViewModel], the ExoPlayer engine and the bundled
 * clear DASH stream ([TestStream], 14 s, 360p + 720p, French audio + described video, French WebVTT). Remote keys go
 * through the window like a Fire TV remote's ([sendKey]); only the resolver and the repositories are fakes.
 */
@RunWith(AndroidJUnit4::class)
class PlayerEndToEndTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val stream = TestStream.install(instrumentation.context)
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store = ViewModelStore()
    private val progress = FakeProgressRepository()
    private val closed = AtomicInteger()
    private lateinit var preferences: FakePlaybackPreferencesRepository
    private lateinit var viewModel: PlayerViewModel

    private val route =
        PlayerRoute(
            videoId = "local-test-stream",
            title = "Flux de test local",
            subtitle = "Épisode 1",
            durationMs = TestStream.DURATION_MS,
        )

    private val source =
        PlaybackSource(
            videoId = route.videoId,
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
            title = route.title,
            isLive = false,
            durationMs = TestStream.DURATION_MS,
        )

    @After
    fun tearDown() {
        instrumentation.runOnMainSync { store.clear() }
        appScope.cancel()
    }

    @Test
    fun mediaKeysPauseSeekAndPlayToTheEnd() {
        start()
        awaitPlaying(fromMs = 1_000)

        sendKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        awaitUntil("paused") { !playback.isPlaying }
        composeRule.onNodeWithTag(PlayerTestTags.CONTROLS).assertExists()
        val pausedAt = playback.positionMs
        SystemClock.sleep(PAUSE_CHECK_MS)
        assertThat(playerPosition()).isIn(Range.closed(pausedAt - SLACK_MS, pausedAt + SLACK_MS))

        sendKey(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
        awaitUntil("seeked 10 s forward") { playback.positionMs >= pausedAt + SEEK_MS - SLACK_MS }

        sendKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        awaitUntil("closed at the end", timeoutMs = PLAY_TO_END_TIMEOUT_MS) { closed.get() == 1 }
        val saved = progress.items.value.single()
        assertThat(saved.video.videoId).isEqualTo(route.videoId)
        assertThat(saved.isFinished).isTrue()
    }

    @Test
    fun menuOpensThePickerThatSwitchesSubtitlesAndDescribedVideo() {
        start()
        awaitPlaying(fromMs = 500)

        sendKey(KeyEvent.KEYCODE_MENU)
        awaitNode(PlayerTestTags.PICKER)
        val tracks = viewModel.state.value.tracks
        assertThat(tracks.subtitles.map { it.language }).containsExactly("fr")
        assertThat(tracks.audio).hasSize(2)
        val described = tracks.audio.single { it.isAccessibility }

        composeRule
            .onNodeWithTag(PlayerTestTags.subtitle(tracks.subtitles.single().id))
            .performSemanticsAction(SemanticsActions.OnClick)
        awaitUntil("subtitles on") { selectedRoleFlags(C.TRACK_TYPE_TEXT) != null }
        awaitUntil("subtitles saved") { preferences.current.value.subtitlesEnabled }

        composeRule.onNodeWithTag(PlayerTestTags.audio(described.id)).performSemanticsAction(SemanticsActions.OnClick)
        awaitUntil("described video playing") {
            (selectedRoleFlags(C.TRACK_TYPE_AUDIO) ?: 0) and C.ROLE_FLAG_DESCRIBES_VIDEO != 0
        }
        awaitUntil("described video saved") { preferences.current.value.describedVideo }
        assertThat(
            viewModel.state.value.tracks.audio
                .single { it.selected }
                .id,
        ).isEqualTo(described.id)

        composeRule.onNodeWithTag(PlayerTestTags.SUBTITLES_OFF).performSemanticsAction(SemanticsActions.OnClick)
        awaitUntil("subtitles off") { selectedRoleFlags(C.TRACK_TYPE_TEXT) == null }
        awaitUntil("subtitles off saved") { !preferences.current.value.subtitlesEnabled }
        assertThat(playback.isPlaying).isTrue()
    }

    @Test
    fun savedPreferencesApplyAtStart() {
        start(PlaybackPreferences(subtitlesEnabled = true, describedVideo = true, quality = QualityCap.Max480p))
        awaitPlaying(fromMs = 500)

        awaitUntil("subtitles on from the settings") { selectedRoleFlags(C.TRACK_TYPE_TEXT) != null }
        awaitUntil("described video from the settings") {
            (selectedRoleFlags(C.TRACK_TYPE_AUDIO) ?: 0) and C.ROLE_FLAG_DESCRIBES_VIDEO != 0
        }
        val maxHeight = checkNotNull(QualityCap.Max480p.maxHeight)
        awaitUntil("video at 480p or less") {
            (selectedFormat(C.TRACK_TYPE_VIDEO)?.height ?: Int.MAX_VALUE) <= maxHeight
        }
        assertThat(viewModel.state.value.tracks.quality).isEqualTo(QualityCap.Max480p)
    }

    @Test
    fun stoppingReleasesThePlayerAndStartingAgainResumes() {
        start()
        awaitPlaying(fromMs = 2_000)
        sendKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
        awaitUntil("paused") { !playback.isPlaying }
        val pausedAt = playback.positionMs

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        awaitUntil("player released", pumpCompose = false) { viewModel.player.value == null }
        val saved = progress.items.value.single()
        assertThat(saved.position.inWholeMilliseconds).isIn(
            Range.closed(pausedAt - SLACK_MS, pausedAt + SLACK_MS),
        )

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        awaitUntil("player recreated") { viewModel.player.value != null && playback.durationMs > 0 }
        awaitUntil("back where it stopped") { playback.positionMs >= pausedAt - SLACK_MS }
        assertThat(playback.positionMs).isLessThan(pausedAt + RESUME_WINDOW_MS)
    }

    private val playback get() = viewModel.state.value.playback

    private fun start(initial: PlaybackPreferences = PlaybackPreferences()) {
        preferences = FakePlaybackPreferencesRepository(initial)
        val client = OkHttpClient.Builder().addInterceptor(stream.interceptor).build()
        val resolver =
            object : PlaybackResolver {
                override suspend fun resolve(request: PlaybackRequest): PlaybackResult = PlaybackResult.Success(source)
            }
        val factory =
            viewModelFactory {
                initializer {
                    PlayerViewModel(
                        savedStateHandle = route.toSavedStateHandle(),
                        resolver = resolver,
                        engineFactory = ExoPlaybackEngineFactory(PlayerFactory(context, client)),
                        progressRepository = progress,
                        catalogRepository = FakeCatalogRepository(),
                        preferencesRepository = preferences,
                        clock = Clock.systemUTC(),
                        appScope = appScope,
                    )
                }
            }
        instrumentation.runOnMainSync {
            viewModel = ViewModelProvider.create(store, factory)[PlayerViewModel::class.java]
        }
        composeRule.setContent {
            PlayerScreen(
                onBack = { closed.incrementAndGet() },
                onPlayNext = { error("No next episode in this test") },
                viewModel = viewModel,
            )
        }
    }

    private fun awaitPlaying(fromMs: Long) {
        awaitUntil("playing past $fromMs ms") {
            viewModel.state.value.phase == PlayerPhase.Ready && playback.isPlaying && playback.positionMs >= fromMs
        }
        onMain { viewModel.player.value?.volume = 0f }
    }

    /** Through the window, like a remote: focus, then the Compose key handlers, then the media session. */
    private fun sendKey(keyCode: Int) {
        composeRule.waitForIdle()
        instrumentation.sendKeyDownUpSync(keyCode)
    }

    private fun awaitNode(tag: String) =
        composeRule.waitUntil(TIMEOUT_MS) { composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    /**
     * Polls [condition] (state flows are safe to read off the main thread); fails on a player error. While the
     * activity is visible ([pumpCompose]) each poll also lets Compose run: the v2 rule queues effect coroutines,
     * such as the screen's event collector, until the test waits for idle. A stopped activity draws no frames.
     */
    private fun awaitUntil(
        what: String,
        timeoutMs: Long = TIMEOUT_MS,
        pumpCompose: Boolean = true,
        condition: () -> Boolean,
    ) {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (!condition()) {
            val phase = viewModel.state.value.phase
            check(phase !is PlayerPhase.Failed) { "Player failed while waiting for $what: $phase" }
            check(SystemClock.uptimeMillis() < deadline) {
                "Timed out waiting for $what; state=${viewModel.state.value}"
            }
            if (pumpCompose) composeRule.waitForIdle()
            SystemClock.sleep(POLL_MS)
        }
    }

    private fun playerPosition(): Long = onMain { viewModel.player.value?.currentPosition } ?: -1

    /** The role flags of the selected track of [type], or null when none is selected. */
    private fun selectedRoleFlags(type: Int): Int? = selectedFormat(type)?.roleFlags

    private fun selectedFormat(type: Int): Format? =
        onMain {
            viewModel.player.value
                ?.currentTracks
                ?.groups
                ?.filter { it.type == type }
                ?.firstNotNullOfOrNull { group ->
                    (0 until group.length).firstOrNull { group.isTrackSelected(it) }?.let(group::getTrackFormat)
                }
        }

    private fun <T> onMain(block: () -> T): T {
        val result = AtomicReference<T>()
        instrumentation.runOnMainSync { result.set(block()) }
        return result.get()
    }

    private companion object {
        const val TIMEOUT_MS = 20_000L
        const val PLAY_TO_END_TIMEOUT_MS = 30_000L
        const val POLL_MS = 50L
        const val SLACK_MS = 600L
        const val SEEK_MS = 10_000L
        const val PAUSE_CHECK_MS = 1_000L
        const val RESUME_WINDOW_MS = 4_000L
    }
}

/** The arguments Navigation would put in the back stack entry for [this] route. */
internal fun PlayerRoute.toSavedStateHandle() =
    SavedStateHandle(
        buildMap {
            put("videoId", videoId)
            put("isLive", isLive)
            title?.let { put("title", it) }
            subtitle?.let { put("subtitle", it) }
            adConfigId?.let { put("adConfigId", it) }
            productSlug?.let { put("productSlug", it) }
            seasonNumber?.let { put("seasonNumber", it) }
            episodeNumber?.let { put("episodeNumber", it) }
            imageUrl?.let { put("imageUrl", it) }
            durationMs?.let { put("durationMs", it) }
            playNextFeedUrl?.let { put("playNextFeedUrl", it) }
            playNextAtMs?.let { put("playNextAtMs", it) }
        },
    )
