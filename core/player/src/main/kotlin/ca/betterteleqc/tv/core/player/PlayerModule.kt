package ca.betterteleqc.tv.core.player

import ca.betterteleqc.tv.core.player.brightcove.BrightcoveConfig
import ca.betterteleqc.tv.core.player.brightcove.BrightcovePlaybackApi
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PlayerModule {
    @Binds
    abstract fun drmCapabilities(impl: MediaDrmCapabilities): DrmCapabilities

    @Binds
    abstract fun playbackResolver(impl: BrightcovePlaybackResolver): PlaybackResolver

    companion object {
        @Provides
        @Singleton
        fun brightcovePlaybackApi(
            okHttpClient: OkHttpClient,
            json: Json,
        ): BrightcovePlaybackApi = brightcoveRetrofit(BrightcoveConfig.BASE_URL, okHttpClient, json)
    }
}

/** Also used by tests, with a MockWebServer base URL. */
fun brightcoveRetrofit(
    baseUrl: String,
    okHttpClient: OkHttpClient,
    json: Json,
): BrightcovePlaybackApi =
    Retrofit
        .Builder()
        .baseUrl(baseUrl)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(BrightcovePlaybackApi::class.java)
