package ca.betterteleqc.tv.core.network.applicaster

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ApplicasterModule {
    @Binds
    abstract fun feedFetcher(impl: OkHttpFeedFetcher): FeedFetcher

    companion object {
        @Provides
        @Singleton
        fun urls(): ApplicasterUrls = ApplicasterUrls()

        /** Derived from the shared client, so it reuses its connection pool, dispatcher and timeouts. */
        @Provides
        @Singleton
        @ApplicasterHttp
        fun client(
            shared: OkHttpClient,
            urls: ApplicasterUrls,
        ): OkHttpClient =
            shared
                .newBuilder()
                .addInterceptor(ApplicasterHeaders(urls))
                .build()
    }
}
