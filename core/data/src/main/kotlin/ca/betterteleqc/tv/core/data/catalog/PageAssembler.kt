package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.model.Rail
import ca.betterteleqc.tv.core.model.RailStyle
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterException
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterParser
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterUrls
import ca.betterteleqc.tv.core.network.applicaster.BlockRefDto
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.HttpUrl
import javax.inject.Inject

/** What to draw for one entry of a page, before anything is fetched. */
internal sealed interface PlannedRail {
    /** A CMS block; [headerUrl] is the `&type=banner` half of a featured block. */
    data class Remote(
        val url: HttpUrl,
        val style: RailStyle,
        val headerUrl: HttpUrl? = null,
    ) : PlannedRail

    /** A logged-in block the app fills from the device instead. */
    data class Local(
        val style: RailStyle,
    ) : PlannedRail
}

/**
 * Turns a page (`entry[]` of `{feed_url, preset_name}`) into rails: plans them, fetches the blocks in parallel
 * and keeps the CMS order. A block that fails or is empty is left out; the page fails only if every block does.
 */
internal class PageAssembler
    @Inject
    constructor(
        private val store: FeedStore,
        private val parser: ApplicasterParser,
        private val urls: ApplicasterUrls,
    ) {
        /** A featured block comes as a banner followed by its grid; they become one rail. */
        fun plan(blocks: List<BlockRefDto>): List<PlannedRail> {
            val planned = mutableListOf<PlannedRail>()
            var banner: HttpUrl? = null
            for (block in blocks) {
                planOne(block, banner)?.let(planned::add)
                banner = if (block.isBanner()) urls.feed(block.feedUrl) else null
            }
            return planned
        }

        private fun planOne(
            block: BlockRefDto,
            precedingBanner: HttpUrl?,
        ): PlannedRail? {
            val style = railStyleOf(block.presetName)
            val url = urls.feed(block.feedUrl)
            return when {
                style == null -> null
                style == RailStyle.ContinueWatching || style == RailStyle.Favorites -> PlannedRail.Local(style)
                // A banner is drawn on top of the grid that follows it; alone it leads nowhere.
                url == null || block.isBanner() -> null
                else -> PlannedRail.Remote(url, style, headerUrl = precedingBanner.takeIf { block.isFeaturedGrid() })
            }
        }

        suspend fun rails(
            blocks: List<BlockRefDto>,
            policy: ReadPolicy,
        ): Loaded<List<Rail>> =
            coroutineScope {
                val planned = plan(blocks)
                val results = planned.map { rail -> async { load(rail, policy) } }.awaitAll()
                val remote = planned.indices.filter { planned[it] is PlannedRail.Remote }
                val errors = results.mapNotNull { it.error }
                if (remote.isNotEmpty() && remote.all { results[it].value == null } && errors.isNotEmpty()) {
                    throw ApplicasterException(errors.first())
                }
                Loaded(
                    value = results.mapNotNull { it.value },
                    isStale = results.any { it.isStale },
                    error = errors.firstOrNull(),
                )
            }

        private suspend fun load(
            rail: PlannedRail,
            policy: ReadPolicy,
        ): Loaded<Rail?> =
            when (rail) {
                is PlannedRail.Local -> Loaded(localPlaceholder(rail.style), isStale = false)
                is PlannedRail.Remote ->
                    coroutineScope {
                        val header =
                            rail.headerUrl?.let { url ->
                                async { optional(url, policy) { parser.feed(it).toBanner() } }
                            }
                        val body = optional(rail.url, policy) { parser.feed(it) }
                        val headerResult = header?.await()
                        Loaded(
                            value =
                                body.value?.toRail(
                                    fallbackId = rail.url.encodedPath,
                                    style = rail.style,
                                    header = headerResult?.value,
                                ),
                            isStale = body.isStale || headerResult?.isStale == true,
                            error = body.error ?: headerResult?.error,
                        )
                    }
            }

        /** A read whose failure is tolerated: no value, but the error is reported. */
        suspend fun <T : Any> optional(
            url: HttpUrl,
            policy: ReadPolicy,
            kind: FeedKind = FeedKind.Page,
            decode: (String) -> T?,
        ): Loaded<T?> =
            try {
                store.read(url, kind, policy, decode).toLoaded()
            } catch (e: ApplicasterException) {
                Loaded(null, isStale = false, error = e.error)
            }

        private fun BlockRefDto.isBanner() =
            presetName.orEmpty().let {
                it.startsWith("strip_featured") &&
                    it.contains("_banner")
            }

        private fun BlockRefDto.isFeaturedGrid() =
            presetName.orEmpty().let {
                it.startsWith("strip_featured") &&
                    it.contains("_grid")
            }

        companion object {
            const val CONTINUE_WATCHING_TITLE = "Continuer à regarder"
            const val FAVORITES_TITLE = "Mes favoris"

            /** Filled with local data by [fillLocalRails]; dropped there if the user has nothing yet. */
            fun localPlaceholder(style: RailStyle): Rail =
                Rail(
                    id = style.name,
                    title = if (style == RailStyle.ContinueWatching) CONTINUE_WATCHING_TITLE else FAVORITES_TITLE,
                    style = style,
                    tiles = emptyList(),
                )
        }
    }
