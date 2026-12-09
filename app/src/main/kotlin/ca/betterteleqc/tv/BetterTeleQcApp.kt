package ca.betterteleqc.tv

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import javax.inject.Inject

@HiltAndroidApp
class BetterTeleQcApp :
    Application(),
    SingletonImageLoader.Factory {
    /** The app's shared client (one connection pool for feeds, images and playback). */
    @Inject
    lateinit var okHttpClient: Lazy<OkHttpClient>

    /**
     * Image loading sized for 1 GB sticks: a small memory cache (cards are requested at display size, see
     * `Artwork.urlFor`) and a disk cache so rails scroll without re-downloading.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient.get() })) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, MEMORY_CACHE_FRACTION).build() }
            .diskCache {
                DiskCache
                    .Builder()
                    .directory(context.cacheDir.resolve("images"))
                    .maxSizeBytes(DISK_CACHE_BYTES)
                    .build()
            }.crossfade(true)
            .build()

    private companion object {
        const val MEMORY_CACHE_FRACTION = 0.15
        const val DISK_CACHE_BYTES = 64L * 1024 * 1024
    }
}
