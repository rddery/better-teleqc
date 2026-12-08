package ca.betterteleqc.tv.core.network

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun json(): Json = TeleQcJson

    @Provides
    @Singleton
    fun okHttpClient(): OkHttpClient = teleQcOkHttpClient()
}

/**
 * Lenient JSON for third-party APIs: unknown keys are ignored, `null` for a non-null field with a default
 * falls back to the default, so a backend change degrades a field instead of failing a whole screen.
 */
val TeleQcJson: Json =
    Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

/** Shared client: one connection pool and cache for every API and for playback requests. */
fun teleQcOkHttpClient(): OkHttpClient =
    OkHttpClient
        .Builder()
        .connectTimeout(CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
        .readTimeout(READ_TIMEOUT_S, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain
                    .request()
                    .newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .build(),
            )
        }.build()

const val USER_AGENT = "better-teleqc (Android TV; unofficial)"
private const val CONNECT_TIMEOUT_S = 10L
private const val READ_TIMEOUT_S = 20L
