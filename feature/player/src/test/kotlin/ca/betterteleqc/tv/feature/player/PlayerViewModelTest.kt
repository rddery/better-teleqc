package ca.betterteleqc.tv.feature.player

import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import ca.betterteleqc.tv.core.network.teleQcOkHttpClient
import ca.betterteleqc.tv.core.player.PlaybackError
import ca.betterteleqc.tv.core.player.PlaybackRequest
import ca.betterteleqc.tv.core.player.PlaybackResolver
import ca.betterteleqc.tv.core.player.PlaybackResult
import ca.betterteleqc.tv.core.player.PlaybackSource
import ca.betterteleqc.tv.core.player.PlayerFactory
import ca.betterteleqc.tv.core.player.StreamFormat
import ca.betterteleqc.tv.core.testing.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerViewModelTest {
    @get:Rule
    val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val requests = mutableListOf<PlaybackRequest>()
    private val results = ArrayDeque<PlaybackResult>()
    private val resolver =
        object : PlaybackResolver {
            override suspend fun resolve(request: PlaybackRequest): PlaybackResult {
                requests += request
                return results.removeFirst()
            }
        }
    private val playerFactory = PlayerFactory(ApplicationProvider.getApplicationContext(), teleQcOkHttpClient())
    private lateinit var viewModel: PlayerViewModel

    private val source =
        PlaybackSource(
            videoId = "ref:100771740",
            uri = "https://cdn.example/master.m3u8",
            format = StreamFormat.HLS,
            widevineLicenseUrl = null,
            textTracks = emptyList(),
            title = "Épique",
            isLive = false,
            durationMs = 2_695_000,
        )

    private fun create(route: PlayerRoute = PlayerRoute("ref:100771740", title = "Épique", adConfigId = "ad")) {
        val handle =
            SavedStateHandle(
                mapOf(
                    "videoId" to route.videoId,
                    "title" to route.title,
                    "adConfigId" to route.adConfigId,
                    "isLive" to route.isLive,
                ),
            )
        viewModel = PlayerViewModel(handle, resolver, playerFactory)
    }

    @After
    fun tearDown() {
        if (::viewModel.isInitialized) viewModel.onStop()
    }

    @Test
    fun passesTheRouteToTheResolver() {
        results += PlaybackResult.Failure(PlaybackError.NotFound)
        create()
        assertThat(requests.single()).isEqualTo(PlaybackRequest("ref:100771740", "Épique", "ad", isLive = false))
    }

    @Test
    fun geoBlockedIsShownAndNoPlayerIsCreated() {
        results += PlaybackResult.Failure(PlaybackError.GeoBlocked("us"))
        create()
        viewModel.onStart()
        assertThat(viewModel.state.value).isEqualTo(PlayerUiState(phase = PlayerPhase.Failed(PlayerFailure.GeoBlocked)))
        assertThat(viewModel.player.value).isNull()
    }

    @Test
    fun playsOnceStartedAndReleasesOnStop() {
        results += PlaybackResult.Success(source)
        create()
        assertThat(viewModel.player.value).isNull()

        viewModel.onStart()
        val player = viewModel.player.value!!
        assertThat(viewModel.state.value).isEqualTo(PlayerUiState(phase = PlayerPhase.Ready))
        assertThat(
            player.currentMediaItem!!
                .localConfiguration!!
                .uri
                .toString(),
        ).isEqualTo(source.uri)
        assertThat(player.playWhenReady).isTrue()

        viewModel.onStop()
        assertThat(viewModel.player.value).isNull()

        viewModel.onStart()
        assertThat(viewModel.player.value).isNotSameInstanceAs(player)
        assertThat(requests).hasSize(1)
    }

    @Test
    fun retryAfterAFailedResolveResolvesAgain() {
        results += PlaybackResult.Failure(PlaybackError.Network(java.io.IOException("offline")))
        results += PlaybackResult.Success(source)
        create()
        viewModel.onStart()
        assertThat(viewModel.state.value).isEqualTo(PlayerUiState(phase = PlayerPhase.Failed(PlayerFailure.Network)))

        viewModel.retry()
        assertThat(viewModel.state.value).isEqualTo(PlayerUiState(phase = PlayerPhase.Ready))
        assertThat(requests).hasSize(2)
    }
}
