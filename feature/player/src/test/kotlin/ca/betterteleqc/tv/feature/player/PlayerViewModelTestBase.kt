package ca.betterteleqc.tv.feature.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ca.betterteleqc.tv.core.model.PlaybackProgress
import ca.betterteleqc.tv.core.model.VideoRef
import ca.betterteleqc.tv.core.player.PlaybackRequest
import ca.betterteleqc.tv.core.player.PlaybackResolver
import ca.betterteleqc.tv.core.player.PlaybackResult
import ca.betterteleqc.tv.core.player.PlaybackSource
import ca.betterteleqc.tv.core.player.StreamFormat
import ca.betterteleqc.tv.core.testing.FakeCatalogRepository
import ca.betterteleqc.tv.core.testing.FakePlaybackPreferencesRepository
import ca.betterteleqc.tv.core.testing.MainDispatcherRule
import ca.betterteleqc.tv.core.testing.SampleData
import ca.betterteleqc.tv.feature.player.engine.EngineTrack
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.milliseconds

internal const val DURATION_MS = 2_700_000L
internal const val FEED = "https://feed/next"

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
abstract class PlayerViewModelTestBase {
    @get:Rule
    val main = MainDispatcherRule()

    protected val requests = mutableListOf<PlaybackRequest>()
    protected val results = ArrayDeque<PlaybackResult>()
    protected val resolver =
        object : PlaybackResolver {
            override suspend fun resolve(request: PlaybackRequest): PlaybackResult {
                requests += request
                return results.removeFirst()
            }
        }
    protected val engines = FakePlaybackEngineFactory()
    protected val progress = RecordingProgressRepository()
    protected val catalog = FakeCatalogRepository()
    protected val preferences = FakePlaybackPreferencesRepository()
    protected val store = ViewModelStore()
    protected lateinit var viewModel: PlayerViewModel

    protected val source =
        PlaybackSource(
            videoId = "ref:epique-1-1",
            uri = "https://cdn.example/master.m3u8",
            format = StreamFormat.HLS,
            widevineLicenseUrl = null,
            textTracks = emptyList(),
            title = "Épique",
            isLive = false,
            durationMs = DURATION_MS,
        )
    protected val episodeRoute =
        PlayerRoute(
            videoId = "ref:epique-1-1",
            title = "Épisode 1",
            subtitle = "S1 Épisode 1",
            productSlug = "epique",
            seasonNumber = 1,
            episodeNumber = 1,
            imageUrl = "https://img/e1.jpg",
        )
    protected val liveRoute = PlayerRoute.live("live-id", "Télé-Québec")

    /** `runTest` plus clearing the ViewModel at the end: its ticker never idles, so the scheduler would spin. */
    protected fun vmTest(body: suspend TestScope.() -> Unit) =
        runTest {
            try {
                body()
            } finally {
                store.clear()
            }
        }

    protected val engine get() = engines.current
    protected val state get() = viewModel.state.value

    protected fun TestScope.create(
        route: PlayerRoute = episodeRoute,
        playbackSource: PlaybackSource? =
            source.copy(
                isLive = route.isLive,
                durationMs =
                    source.durationMs.takeIf {
                        !route.isLive
                    },
            ),
        start: Boolean = true,
    ) {
        playbackSource?.let { results += PlaybackResult.Success(it) }
        val handle =
            SavedStateHandle(
                buildMap {
                    put("videoId", route.videoId)
                    put("isLive", route.isLive)
                    route.title?.let { put("title", it) }
                    route.subtitle?.let { put("subtitle", it) }
                    route.adConfigId?.let { put("adConfigId", it) }
                    route.productSlug?.let { put("productSlug", it) }
                    route.seasonNumber?.let { put("seasonNumber", it) }
                    route.episodeNumber?.let { put("episodeNumber", it) }
                    route.imageUrl?.let { put("imageUrl", it) }
                    route.durationMs?.let { put("durationMs", it) }
                    route.playNextFeedUrl?.let { put("playNextFeedUrl", it) }
                    route.playNextAtMs?.let { put("playNextAtMs", it) }
                },
            )
        val factory =
            viewModelFactory {
                initializer {
                    PlayerViewModel(
                        handle,
                        resolver,
                        engines,
                        progress,
                        catalog,
                        preferences,
                        Clock.fixed(SampleData.Now, ZoneOffset.UTC),
                        backgroundScope,
                    )
                }
            }
        viewModel = ViewModelProvider.create(store, factory)[PlayerViewModel::class.java]
        if (start) {
            viewModel.onStart()
            runCurrent()
        }
    }

    /** The engine reports it is playing at [positionMs]. */
    protected fun TestScope.playing(
        positionMs: Long,
        durationMs: Long = DURATION_MS,
    ) {
        engine.update {
            copy(
                playWhenReady = true,
                isBuffering = false,
                positionMs = positionMs,
                durationMs = durationMs,
            )
        }
        runCurrent()
    }

    protected fun saved(videoId: String = "ref:epique-1-1") = progress.saves.filter { it.video.videoId == videoId }

    protected fun savedProgress(
        positionMs: Long,
        durationMs: Long = DURATION_MS,
    ) = PlaybackProgress(
        video = VideoRef("ref:epique-1-1"),
        title = "Épisode 1",
        position = positionMs.milliseconds,
        duration = durationMs.milliseconds,
        updatedAt = SampleData.Now,
    )

    protected fun track(
        id: String,
        label: String,
        language: String? = "fr",
        selected: Boolean = false,
        accessibility: Boolean = false,
        described: Boolean = false,
    ) = EngineTrack(id, label, language, selected, accessibility, described)

    protected fun nextTile() = SampleData.episode(1, 2)
}
