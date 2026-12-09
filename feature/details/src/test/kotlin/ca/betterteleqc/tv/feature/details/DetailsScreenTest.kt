package ca.betterteleqc.tv.feature.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import ca.betterteleqc.tv.core.designsystem.FocusMemory
import ca.betterteleqc.tv.core.designsystem.RailKeys
import ca.betterteleqc.tv.core.designsystem.StateTestTags
import ca.betterteleqc.tv.core.designsystem.TeleQcTheme
import ca.betterteleqc.tv.core.designsystem.rememberFocusMemory
import ca.betterteleqc.tv.core.model.DataError
import ca.betterteleqc.tv.core.model.Destination
import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.Product
import ca.betterteleqc.tv.core.model.Tile
import ca.betterteleqc.tv.core.model.VideoRef
import ca.betterteleqc.tv.core.model.toPlayable
import ca.betterteleqc.tv.core.testing.FakeImagesRule
import ca.betterteleqc.tv.core.testing.SampleData
import ca.betterteleqc.tv.core.testing.TvTesting
import ca.betterteleqc.tv.core.testing.assertFocusWithin
import ca.betterteleqc.tv.core.testing.pressDpadCenter
import ca.betterteleqc.tv.core.testing.pressDpadDown
import ca.betterteleqc.tv.core.testing.pressDpadRight
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TvTesting.QUALIFIERS, sdk = [35])
class DetailsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val images = FakeImagesRule()

    private val opened = mutableListOf<Destination>()
    private var retries = 0
    private var episodeRetries = 0

    private val series = SampleData.series()
    private val season1 = SampleData.episodes(1)
    private val season2 = SampleData.episodes(2)

    private fun content(
        product: Product = series,
        episodes: LoadState<List<Tile>>? = LoadState.Ready(season1),
        isFavorite: Boolean = false,
        resume: ResumePoint? = null,
        selectedSeason: Int? = if (product.seasons.isEmpty()) null else 1,
    ): DetailsContent {
        val hero = product.hero.toPlayable()
        val primary =
            when {
                resume != null -> PrimaryAction(checkNotNull(season1[2].toPlayable()), resume, product.hero.playLabel)
                hero != null -> PrimaryAction(hero, null, product.hero.playLabel)
                else -> null
            }
        return DetailsContent(product, primary, isFavorite, selectedSeason, episodes)
    }

    /** Plays the part of the ViewModel: favourite toggles and season selection update the state. */
    @Composable
    private fun Page(
        initial: LoadState<DetailsContent>,
        memory: FocusMemory = rememberFocusMemory(),
    ) {
        var state by remember { mutableStateOf(initial) }
        TeleQcTheme {
            DetailsScreen(
                state = state,
                onOpen = { opened += it },
                onToggleFavorite = {
                    state = state.map { it.copy(isFavorite = !it.isFavorite) }
                },
                onSelectSeason = { number ->
                    val episodes = if (number == 1) season1 else season2
                    state = state.map { it.copy(selectedSeason = number, episodes = LoadState.Ready(episodes)) }
                },
                onRetry = { retries++ },
                onRetryEpisodes = { episodeRetries++ },
                memory = memory,
            )
        }
    }

    private fun LoadState<DetailsContent>.map(change: (DetailsContent) -> DetailsContent): LoadState<DetailsContent> =
        (this as? LoadState.Ready)?.let { LoadState.Ready(change(it.value)) } ?: this

    private fun show(content: DetailsContent) = composeRule.setContent { Page(LoadState.Ready(content)) }

    private fun episodeTag(tile: Tile) = DetailsKeys.episode(tile.id)

    @Test
    fun focusStartsOnPlay() {
        show(content())

        composeRule.onNodeWithTag(DetailsKeys.PLAY).assertIsFocused()
    }

    @Test
    fun focusStartsOnFavoriteWhenThereIsNothingToPlay() {
        val noVideo = series.copy(hero = series.hero.copy(video = null, destination = Destination.Product("epique")))
        show(content(product = noVideo))

        composeRule.onNodeWithTag(DetailsKeys.PLAY).assertDoesNotExist()
        composeRule.onNodeWithTag(DetailsKeys.FAVORITE).assertIsFocused()
    }

    @Test
    fun dpadDownReachesTheSeasonsThenTheEpisodesThenTheRecommendations() {
        show(content())

        composeRule.pressDpadDown()
        composeRule.onNodeWithTag(DetailsKeys.season(1)).assertIsFocused()

        composeRule.pressDpadDown()
        composeRule.onNodeWithTag(episodeTag(season1[0])).assertFocusWithin()

        composeRule.pressDpadDown()
        val rail = checkNotNull(series.recommendations)
        composeRule.onNodeWithTag(RailKeys.tile(rail, 0, rail.tiles[0])).assertFocusWithin()
    }

    @Test
    fun selectingSeasonTwoShowsItsEpisodes() {
        show(content())
        composeRule.onNodeWithTag(episodeTag(season1[0])).assertExists()

        composeRule.pressDpadDown()
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(DetailsKeys.season(2)).assertIsFocused()
        // Focus alone does not switch the season.
        composeRule.onNodeWithTag(episodeTag(season1[0])).assertExists()
        composeRule.pressDpadCenter()

        composeRule.onNodeWithTag(episodeTag(season2[0])).assertExists()
        composeRule.onNodeWithTag(episodeTag(season1[0])).assertDoesNotExist()
    }

    @Test
    fun aSingleSeasonHasNoSeasonButtons() {
        show(content(product = series.copy(seasons = series.seasons.take(1))))

        composeRule.onNodeWithTag(DetailsTags.SEASONS).assertDoesNotExist()
        composeRule.onNodeWithTag(episodeTag(season1[0])).assertExists()
    }

    @Test
    fun playOpensThePlayerOnTheHeroVideo() {
        show(content())

        composeRule.pressDpadCenter()

        assertThat(opened.map { (it as Destination.Play).video }).containsExactly(VideoRef("ref:epique-1-1"))
    }

    @Test
    fun resumeShowsTheEpisodeAndPlaysIt() {
        show(content(resume = ResumePoint(1, 3)))

        composeRule.onNodeWithText("Reprendre · S1 É3").assertExists()
        composeRule.pressDpadCenter()

        assertThat(opened.map { (it as Destination.Play).video }).containsExactly(VideoRef("ref:epique-1-3"))
    }

    @Test
    fun aFilmResumesWithoutAnEpisodeLabel() {
        show(content(product = SampleData.movie(), episodes = null, resume = ResumePoint(null, null)))

        composeRule.onNodeWithText("Reprendre").assertExists()
    }

    @Test
    fun openingAnEpisodePlaysIt() {
        show(content())

        composeRule.pressDpadDown()
        composeRule.pressDpadDown()
        composeRule.pressDpadRight()
        composeRule.pressDpadCenter()

        assertThat(opened).containsExactly(season1[1].destination)
    }

    @Test
    fun openingARecommendationOpensItsPage() {
        show(content())
        val rail = checkNotNull(series.recommendations)

        repeat(3) { composeRule.pressDpadDown() }
        composeRule.pressDpadCenter()

        assertThat(opened).containsExactly(rail.tiles[0].destination)
        assertThat(opened.single()).isInstanceOf(Destination.Product::class.java)
    }

    @Test
    fun theFavoriteButtonTogglesItsLabel() {
        show(content())
        composeRule.onNodeWithText("Ajouter à Mes favoris").assertExists()

        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(DetailsKeys.FAVORITE).assertIsFocused()
        composeRule.pressDpadCenter()

        composeRule.onNodeWithText("Retirer de Mes favoris").assertExists()
        composeRule.onNodeWithText("Ajouter à Mes favoris").assertDoesNotExist()

        composeRule.pressDpadCenter()

        composeRule.onNodeWithText("Ajouter à Mes favoris").assertExists()
    }

    @Test
    fun theHeaderListsMetadataAndTheDescribedVideoBadge() {
        show(content())

        composeRule.onNodeWithTag(DetailsTags.META).assertExists()
        composeRule.onNodeWithText("2025 · Aventure, Famille · G").assertExists()
        composeRule.onNodeWithText("Vidéodescription").assertExists()
    }

    @Test
    fun creditsAreListedAsPlainTextBelowTheEpisodes() {
        show(content())

        repeat(3) { composeRule.pressDpadDown() }

        composeRule.onNodeWithText("Réalisation\u00a0: Brian Desgagné").assertExists()
        composeRule.onNodeWithText("Avec\u00a0: Julie Le Breton").assertExists()
    }

    @Test
    fun aFilmHasNoSeasonsNorEpisodes() {
        show(content(product = SampleData.movie(), episodes = null))

        composeRule.onNodeWithTag(DetailsKeys.PLAY).assertIsFocused()
        composeRule.onNodeWithTag(DetailsTags.SEASONS).assertDoesNotExist()
        composeRule.onNodeWithTag(DetailsTags.EPISODES).assertDoesNotExist()
        composeRule.onNodeWithText("Vidéodescription").assertDoesNotExist()
    }

    @Test
    fun theEpisodeListShowsItsOwnErrorWithARetry() {
        show(content(episodes = LoadState.Failed(DataError.Network)))

        composeRule.onNodeWithTag(DetailsTags.EPISODES_ERROR).assertExists()
        composeRule.pressDpadDown()
        composeRule.pressDpadDown()
        composeRule.onNodeWithTag(DetailsTags.EPISODES_RETRY).assertIsFocused()
        composeRule.pressDpadCenter()

        assertThat(episodeRetries).isEqualTo(1)
        assertThat(retries).isEqualTo(0)
    }

    @Test
    fun anEmptySeasonSaysSo() {
        show(content(episodes = LoadState.Ready(emptyList())))

        composeRule.onNodeWithTag(DetailsTags.EPISODES_EMPTY).assertExists()
    }

    @Test
    fun episodesLoadingShowsASkeleton() {
        show(content(episodes = LoadState.Loading))

        composeRule.onNodeWithTag(DetailsTags.EPISODES_LOADING).assertExists()
    }

    @Test
    fun theProductErrorFocusesRetry() {
        composeRule.setContent { Page(LoadState.Failed(DataError.Server(500))) }

        composeRule.onNodeWithTag(StateTestTags.RETRY).assertIsFocused()
        composeRule.pressDpadCenter()

        assertThat(retries).isEqualTo(1)
    }

    @Test
    fun focusComesBackToTheEpisodeThatWasUsed() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Page(LoadState.Ready(content())) }
        composeRule.pressDpadDown()
        composeRule.pressDpadDown()
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(episodeTag(season1[1])).assertFocusWithin()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag(episodeTag(season1[1])).assertFocusWithin()
    }

    @Test
    fun focusComesBackToTheFavoriteButton() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Page(LoadState.Ready(content())) }
        composeRule.pressDpadRight()
        composeRule.onNodeWithTag(DetailsKeys.FAVORITE).assertIsFocused()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag(DetailsKeys.FAVORITE).assertIsFocused()
    }

    @Test
    fun focusComesBackToTheRecommendationThatWasOpened() {
        val rail = checkNotNull(series.recommendations)
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Page(LoadState.Ready(content())) }
        repeat(3) { composeRule.pressDpadDown() }
        composeRule.pressDpadRight()
        val second = RailKeys.tile(rail, 1, rail.tiles[1])
        composeRule.onNodeWithTag(second).assertFocusWithin()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag(second).assertFocusWithin()
    }

    @Test
    fun screenshotSeriesLoaded() {
        show(content())

        composeRule.onRoot().captureRoboImage("src/test/screenshots/details_series_loaded.png")
    }

    @Test
    fun screenshotSeriesWithResumeAndProgress() {
        val withProgress =
            season1.mapIndexed { index, tile ->
                if (index < PROGRESS_EPISODES) tile.copy(progress = PROGRESS_STEP * (index + 1)) else tile
            }
        show(content(episodes = LoadState.Ready(withProgress), resume = ResumePoint(1, 3), isFavorite = true))
        composeRule.pressDpadDown()
        composeRule.pressDpadDown()

        composeRule.onRoot().captureRoboImage("src/test/screenshots/details_series_resume.png")
    }

    @Test
    fun screenshotSeriesEpisodesFocused() {
        show(content())
        composeRule.pressDpadDown()
        composeRule.pressDpadDown()

        composeRule.onRoot().captureRoboImage("src/test/screenshots/details_series_episode_focused.png")
    }

    @Test
    fun screenshotFilm() {
        show(content(product = SampleData.movie(), episodes = null))

        composeRule.onRoot().captureRoboImage("src/test/screenshots/details_film.png")
    }

    @Test
    fun screenshotLoading() {
        composeRule.setContent { Page(LoadState.Loading) }

        composeRule.onNodeWithTag(DetailsTags.LOADING).assertExists()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/details_loading.png")
    }

    @Test
    fun screenshotError() {
        composeRule.setContent { Page(LoadState.Failed(DataError.Network)) }

        composeRule.onRoot().captureRoboImage("src/test/screenshots/details_error.png")
    }

    @Test
    fun screenshotEpisodeListError() {
        show(content(episodes = LoadState.Failed(DataError.Server(503))))

        composeRule.onRoot().captureRoboImage("src/test/screenshots/details_episodes_error.png")
    }

    private companion object {
        const val PROGRESS_EPISODES = 3
        const val PROGRESS_STEP = 0.3f
    }
}
