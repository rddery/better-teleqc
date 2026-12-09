package ca.betterteleqc.tv

import ca.betterteleqc.tv.core.network.applicaster.ApplicasterHttp
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterModule
import ca.betterteleqc.tv.core.network.applicaster.ApplicasterUrls
import ca.betterteleqc.tv.core.network.applicaster.FeedFetcher
import ca.betterteleqc.tv.core.testing.FixtureBackend
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import okhttp3.OkHttpClient
import javax.inject.Singleton

/**
 * Replaces the Applicaster network module in every Hilt test: feeds come from the captured fixtures, everything
 * above the fetcher (cache, Room, mappers, repositories, ViewModels, screens) is the real app.
 */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [ApplicasterModule::class])
object FixtureNetworkModule {
    @Provides
    @Singleton
    fun backend(): FixtureBackend = FixtureBackend()

    @Provides
    fun feedFetcher(backend: FixtureBackend): FeedFetcher = backend

    @Provides
    @Singleton
    fun urls(): ApplicasterUrls = ApplicasterUrls()

    @Provides
    @Singleton
    @ApplicasterHttp
    fun client(shared: OkHttpClient): OkHttpClient = shared
}
