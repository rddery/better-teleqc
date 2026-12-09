package ca.betterteleqc.tv.core.data.catalog

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import javax.inject.Qualifier

/** Dispatcher for decoding and assembling feeds (CPU work: tens of KB of JSON per screen). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class CatalogDispatcher

@Module
@InstallIn(SingletonComponent::class)
internal abstract class CatalogModule {
    @Binds
    abstract fun catalogRepository(impl: DefaultCatalogRepository): CatalogRepository

    @Binds
    abstract fun liveRepository(impl: DefaultLiveRepository): LiveRepository

    companion object {
        @Provides
        @CatalogDispatcher
        fun catalogDispatcher(): CoroutineDispatcher = Dispatchers.Default

        @Provides
        fun clock(): Clock = Clock.systemUTC()
    }
}
