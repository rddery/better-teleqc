package ca.betterteleqc.tv.core.testing

import android.content.Context
import android.net.Uri
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.File

/**
 * The small clear (no DRM) DASH stream bundled in this module's assets (`assets/teststream`, see its README):
 * 14 s, test pattern at 360p and 720p, two French audio tracks (the second one marked as audio description), and
 * a sidecar French WebVTT with a cue every 2 s.
 *
 * ExoPlayer in the app under test cannot read assets of the test APK, so [install] copies them to the cache
 * directory. It returns `file://` URIs, and `https://` URLs served by [Installed.interceptor] for players built
 * by `PlayerFactory`, whose OkHttp data source cannot read `file://`: give the factory
 * `OkHttpClient.Builder().addInterceptor(installed.interceptor).build()`. Nothing touches the network.
 */
object TestStream {
    const val ASSET_DIRECTORY = "teststream"
    const val MANIFEST = "manifest.mpd"
    const val SUBTITLES = "subtitles-fr.vtt"
    const val DURATION_MS = 14_000L

    /** Heights of the two video representations. */
    val VIDEO_HEIGHTS = listOf(360, 720)

    /** Host of the `https://` URLs answered by [Installed.interceptor]. */
    const val HOST = "teststream.test"

    /**
     * [directory] holds the copied files; [manifestUri] and [subtitlesUri] are `file://` URIs, [manifestUrl] and
     * [subtitlesUrl] are the same files as `https://teststream.test/...` URLs that only [interceptor] answers.
     */
    data class Installed(
        val directory: File,
        val manifestUri: String,
        val subtitlesUri: String,
    ) {
        val manifestUrl: String get() = "https://$HOST/$MANIFEST"
        val subtitlesUrl: String get() = "https://$HOST/$SUBTITLES"

        /** Answers requests to [HOST] from [directory] (200, or 206 for `Range: bytes=N-[M]`); 404 if missing. */
        val interceptor: Interceptor get() = FileInterceptor(directory)
    }

    private class FileInterceptor(
        private val directory: File,
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            if (request.url.host != HOST) return chain.proceed(request)
            val name = request.url.pathSegments.last()
            val file = File(directory, name)
            val builder = Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
            return if (file.isFile) {
                respond(builder, file.readBytes(), mediaType(name).toMediaType(), request.header("Range"))
            } else {
                builder
                    .code(HTTP_NOT_FOUND)
                    .message("Not Found")
                    .body("".toResponseBody())
                    .build()
            }
        }

        private fun respond(
            builder: Response.Builder,
            bytes: ByteArray,
            type: MediaType,
            rangeHeader: String?,
        ): Response {
            val range = rangeHeader?.let { RANGE.matchEntire(it) }
            val start =
                range
                    ?.groupValues
                    ?.get(1)
                    ?.toInt()
                    ?.coerceAtMost(bytes.size) ?: 0
            val end =
                range
                    ?.groupValues
                    ?.get(2)
                    ?.toIntOrNull()
                    ?.plus(1)
                    ?.coerceAtMost(bytes.size) ?: bytes.size
            builder.header("Content-Type", type.toString())
            return if (range == null) {
                builder
                    .code(HTTP_OK)
                    .message("OK")
                    .body(bytes.toResponseBody(type))
                    .build()
            } else {
                builder
                    .code(HTTP_PARTIAL)
                    .message("Partial Content")
                    .header("Content-Range", "bytes $start-${end - 1}/${bytes.size}")
                    .body(bytes.copyOfRange(start, end).toResponseBody(type))
                    .build()
            }
        }

        private fun mediaType(name: String) =
            when {
                name.endsWith(".mpd") -> "application/dash+xml"
                name.endsWith(".vtt") -> "text/vtt"
                else -> "video/mp4"
            }
    }

    private val RANGE = Regex("bytes=(\\d+)-(\\d*)")
    private const val HTTP_OK = 200
    private const val HTTP_PARTIAL = 206
    private const val HTTP_NOT_FOUND = 404

    /**
     * Copies the stream from the assets reachable through [context] (in an instrumented test pass
     * `InstrumentationRegistry.getInstrumentation().context`, the test APK's context, which includes this
     * module's assets) into `cacheDir/teststream`. Safe to call repeatedly.
     */
    fun install(context: Context): Installed {
        val target = File(context.cacheDir, ASSET_DIRECTORY).apply { mkdirs() }
        val names = checkNotNull(context.assets.list(ASSET_DIRECTORY)) { "No $ASSET_DIRECTORY assets" }
        names.filter { it.endsWith(".mpd") || it.endsWith(".m4s") || it.endsWith(".vtt") }.forEach { name ->
            val file = File(target, name)
            context.assets.open("$ASSET_DIRECTORY/$name").use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
        }
        return Installed(
            directory = target,
            manifestUri = Uri.fromFile(File(target, MANIFEST)).toString(),
            subtitlesUri = Uri.fromFile(File(target, SUBTITLES)).toString(),
        )
    }
}
