package ca.betterteleqc.tv.feature.details

import androidx.lifecycle.SavedStateHandle
import ca.betterteleqc.tv.core.model.AspectRatio
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.PlaybackProgress
import ca.betterteleqc.tv.core.model.Product
import ca.betterteleqc.tv.core.model.TileKind
import ca.betterteleqc.tv.core.model.VideoRef
import ca.betterteleqc.tv.core.model.url
import ca.betterteleqc.tv.core.testing.FakeCatalogRepository
import ca.betterteleqc.tv.core.testing.FakeFavoritesRepository
import ca.betterteleqc.tv.core.testing.FakeProgressRepository
import ca.betterteleqc.tv.core.testing.MainDispatcherRule
import ca.betterteleqc.tv.core.testing.SampleData
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DetailsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val catalog = FakeCatalogRepository()
    private val progress = FakeProgressRepository()
    private val favorites = FakeFavoritesRepository()
    private val clock = Clock.fixed(SampleData.Now, ZoneOffset.UTC)

    private fun viewModel(slug: String = "epique") =
        DetailsViewModel(SavedStateHandle(mapOf("slug" to slug)), catalog, progress, favorites, clock)

    private fun TestScope.shown(vm: DetailsViewModel = viewModel()): DetailsViewModel {
        backgroundScope.launch(main.dispatcher) { vm.state.collect {} }
        return vm
    }

    private fun DetailsViewModel.content(): DetailsContent = (state.value as LoadState.Ready).value

    private fun loadSeries(
        product: Product = SampleData.series(),
        seasons: Int = 2,
    ) {
        catalog.productState(product.slug).value = LoadState.Ready(product)
        (1..seasons).forEach { season ->
            catalog.episodesState(product.slug, season).value =
                LoadState.Ready(SampleData.episodes(season, productSlug = product.slug))
        }
    }

    private fun saved(
        season: Int,
        episode: Int,
        minutesWatched: Int,
        updatedAt: Instant = SampleData.Now,
    ) = PlaybackProgress(
        video = VideoRef("ref:epique-$season-$episode"),
        title = "Épique",
        position = minutesWatched.minutes,
        duration = 44.minutes,
        updatedAt = updatedAt,
        productSlug = "epique",
        seasonNumber = season,
        episodeNumber = episode,
    )

    @Test
    fun startsLoadingThenShowsTheProduct() =
        runTest {
            val vm = shown()
            assertThat(vm.state.value).isEqualTo(LoadState.Loading)

            loadSeries()

            assertThat(vm.content().product.title).isEqualTo("Épique")
            assertThat(vm.content().isFavorite).isFalse()
        }

    @Test
    fun aFailedProductIsPassedThrough() =
        runTest {
            val vm = shown()
            catalog.productState("epique").value = LoadState.Failed(DataError.Network)

            assertThat(vm.state.value).isEqualTo(LoadState.Failed(DataError.Network))
        }

    @Test
    fun theSeasonDefaultsToTheOneOfTheHero() =
        runTest {
            val series = SampleData.series()
            loadSeries(series.copy(hero = SampleData.episode(2, 1)))
            val vm = shown()

            assertThat(vm.content().selectedSeason).isEqualTo(2)
            assertThat(episodeIds(vm)).containsExactlyElementsIn(SampleData.episodes(2).map { it.id }).inOrder()
        }

    @Test
    fun theSeasonFallsBackToTheFirstWhenTheHeroSeasonIsUnknown() =
        runTest {
            val series = SampleData.series()
            loadSeries(series.copy(hero = SampleData.episode(7, 1)))
            val vm = shown()

            assertThat(vm.content().selectedSeason).isEqualTo(1)
            assertThat(episodeIds(vm)).containsExactlyElementsIn(SampleData.episodes(1).map { it.id }).inOrder()
        }

    @Test
    fun selectingASeasonShowsItsEpisodes() =
        runTest {
            loadSeries()
            val vm = shown()
            assertThat(vm.content().selectedSeason).isEqualTo(1)

            vm.selectSeason(2)

            assertThat(vm.content().selectedSeason).isEqualTo(2)
            assertThat(episodeIds(vm)).containsExactlyElementsIn(SampleData.episodes(2).map { it.id }).inOrder()
        }

    @Test
    fun aSeasonStillLoadingShowsTheSkeletonNotTheOtherSeason() =
        runTest {
            loadSeries()
            catalog.episodesState("epique", 2).value = LoadState.Loading
            val vm = shown()

            vm.selectSeason(2)

            assertThat(vm.content().episodes).isEqualTo(LoadState.Loading)
        }

    @Test
    fun filmsNeverLoadEpisodes() =
        runTest {
            catalog.productState("le-film").value = LoadState.Ready(SampleData.movie())
            val vm = shown(viewModel("le-film"))

            assertThat(vm.content().selectedSeason).isNull()
            assertThat(vm.content().episodes).isNull()
            assertThat(catalog.episodesState("le-film", 1).subscriptionCount.value).isEqualTo(0)
        }

    @Test
    fun episodesGetTheirProgressFraction() =
        runTest {
            loadSeries()
            progress.items.value = listOf(saved(season = 1, episode = 3, minutesWatched = 11))
            val vm = shown()

            val episodes = (vm.content().episodes as LoadState.Ready).value
            assertThat(episodes.map { it.progress }).containsExactly(null, null, 0.25f, null, null, null).inOrder()
        }

    @Test
    fun theHeroIsPlayedWhenNothingWasStarted() =
        runTest {
            loadSeries()
            val vm = shown()

            val primary = vm.content().primary
            assertThat(primary?.video).isEqualTo(VideoRef("ref:epique-1-1"))
            assertThat(primary?.resume).isNull()
            assertThat(primary?.heroLabel).isEqualTo("Regarder S1 Épisode 1")
        }

    @Test
    fun resumeTargetsTheMostRecentUnfinishedEpisode() =
        runTest {
            loadSeries()
            progress.items.value =
                listOf(
                    saved(season = 1, episode = 4, minutesWatched = 43), // finished, most recent
                    saved(season = 1, episode = 3, minutesWatched = 10),
                    saved(season = 1, episode = 2, minutesWatched = 20),
                )
            val vm = shown()

            val primary = vm.content().primary
            assertThat(primary?.video).isEqualTo(VideoRef("ref:epique-1-3"))
            assertThat(primary?.resume).isEqualTo(ResumePoint(seasonNumber = 1, episodeNumber = 3))
        }

    @Test
    fun finishedEpisodesDoNotCountAsAResumePoint() =
        runTest {
            loadSeries()
            progress.items.value = listOf(saved(season = 1, episode = 2, minutesWatched = 43))
            val vm = shown()

            assertThat(vm.content().primary?.resume).isNull()
            assertThat(vm.content().primary?.video).isEqualTo(VideoRef("ref:epique-1-1"))
        }

    @Test
    fun noPlayButtonWhenTheHeroHasNoVideoAndNothingToResume() =
        runTest {
            val series = SampleData.series()
            loadSeries(series.copy(hero = series.hero.copy(video = null, destination = Destination.Product("epique"))))
            val vm = shown()

            assertThat(vm.content().primary).isNull()
        }

    @Test
    fun togglingTheFavoriteStoresIt() =
        runTest {
            loadSeries()
            val vm = shown()
            val hero = SampleData.series().hero

            vm.toggleFavorite()

            val stored = favorites.items.value.single()
            assertThat(stored.productSlug).isEqualTo("epique")
            assertThat(stored.title).isEqualTo("Épique")
            assertThat(stored.kind).isEqualTo(TileKind.Series)
            assertThat(stored.addedAt).isEqualTo(SampleData.Now)
            assertThat(stored.landscapeImageUrl).isEqualTo(hero.artwork.url(AspectRatio.Landscape, 496))
            assertThat(stored.posterImageUrl).isEqualTo(hero.artwork.url(AspectRatio.Poster, 315))
            assertThat(vm.content().isFavorite).isTrue()

            vm.toggleFavorite()

            assertThat(favorites.items.value).isEmpty()
            assertThat(vm.content().isFavorite).isFalse()
        }

    @Test
    fun aFilmIsStoredAsAMovie() =
        runTest {
            catalog.productState("le-film").value = LoadState.Ready(SampleData.movie())
            val vm = shown(viewModel("le-film"))

            vm.toggleFavorite()

            assertThat(
                favorites.items.value
                    .single()
                    .kind,
            ).isEqualTo(TileKind.Movie)
        }

    @Test
    fun togglingBeforeTheProductIsLoadedDoesNothing() =
        runTest {
            val vm = shown()

            vm.toggleFavorite()

            assertThat(favorites.items.value).isEmpty()
        }

    @Test
    fun retryReloadsTheProductFromTheNetwork() =
        runTest {
            val vm = shown()
            catalog.productState("epique").value = LoadState.Failed(DataError.Network)

            vm.retry()

            assertThat(catalog.refreshes).contains("product/epique")
        }

    @Test
    fun retryingTheEpisodesReloadsOnlyThem() =
        runTest {
            loadSeries()
            val vm = shown()
            catalog.episodesState("epique", 1).value = LoadState.Failed(DataError.Server(503))
            assertThat((vm.content().episodes as LoadState.Failed).error).isEqualTo(DataError.Server(503))

            vm.retryEpisodes()

            assertThat(catalog.refreshes).containsExactly("episodes/epique/1")
        }

    private fun episodeIds(vm: DetailsViewModel): List<String> =
        (vm.content().episodes as LoadState.Ready).value.map { it.id }
}
