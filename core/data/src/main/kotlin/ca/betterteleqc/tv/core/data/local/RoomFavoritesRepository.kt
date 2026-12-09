package ca.betterteleqc.tv.core.data.local

import ca.betterteleqc.tv.core.data.personal.FavoritesRepository
import ca.betterteleqc.tv.core.model.Favorite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class RoomFavoritesRepository
    @Inject
    constructor(
        private val dao: FavoriteDao,
    ) : FavoritesRepository {
        override fun favorites(): Flow<List<Favorite>> = dao.observeAll().map { rows -> rows.map { it.toModel() } }

        override fun isFavorite(productSlug: String): Flow<Boolean> = dao.observeIsFavorite(productSlug)

        override suspend fun add(favorite: Favorite) = dao.upsert(favorite.toEntity())

        override suspend fun remove(productSlug: String) = dao.delete(productSlug)

        override suspend fun toggle(favorite: Favorite): Boolean = dao.toggle(favorite.toEntity())
    }
