package ca.betterteleqc.tv.core.data.local

import ca.betterteleqc.tv.core.data.personal.ProgressRepository
import ca.betterteleqc.tv.core.model.PlaybackProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class RoomProgressRepository
    @Inject
    constructor(
        private val dao: PlaybackProgressDao,
    ) : ProgressRepository {
        override fun observe(videoId: String): Flow<PlaybackProgress?> = dao.observe(videoId).map { it?.toModel() }

        override fun continueWatching(limit: Int): Flow<List<PlaybackProgress>> =
            dao.observeAll().map { rows -> continueWatching(rows.map { it.toModel() }, limit) }

        override fun forProduct(productSlug: String): Flow<List<PlaybackProgress>> =
            dao.observeProduct(productSlug).map { rows -> rows.map { it.toModel() } }

        override suspend fun save(progress: PlaybackProgress) = dao.upsert(progress.toEntity())

        override suspend fun remove(videoId: String) = dao.delete(videoId)

        override suspend fun clear() = dao.clear()

        internal companion object {
            /**
             * The continue-watching rules, kept in one place. [all] is ordered most recently updated first.
             * A show is represented by its latest row only; if that row is finished the show is left out (the user
             * moved on to the next episode, or is done), even when an older episode was left unfinished. Rows
             * without a show each stand alone. [limit] applies after this de-duplication.
             */
            fun continueWatching(
                all: List<PlaybackProgress>,
                limit: Int,
            ): List<PlaybackProgress> {
                val seenShows = HashSet<String>()
                return all
                    .filter { it.productSlug?.let(seenShows::add) ?: true }
                    .filterNot { it.isFinished }
                    .take(limit)
            }
        }
    }
