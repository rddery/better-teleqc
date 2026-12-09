package ca.betterteleqc.tv.core.testing

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import coil3.ColorImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.request.SuccessResult
import coil3.test.FakeImageLoaderEngine
import org.junit.rules.ExternalResource

/**
 * Replaces Coil's singleton loader for the test: no network, and every URL draws as a flat colour derived from
 * the URL (stable across runs, different between cards), so screenshots show where images go.
 */
class FakeImagesRule : ExternalResource() {
    @OptIn(DelicateCoilApi::class)
    override fun before() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine =
            FakeImageLoaderEngine
                .Builder()
                .default { chain ->
                    SuccessResult(image = ColorImage(colorFor(chain.request.data)), request = chain.request)
                }.build()
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(context).components { add(engine) }.build())
    }

    @OptIn(DelicateCoilApi::class)
    override fun after() {
        SingletonImageLoader.reset()
    }

    private fun colorFor(data: Any): Int {
        val hue = (data.hashCode() and Int.MAX_VALUE) % Palette.size
        return Palette[hue]
    }

    private companion object {
        /** Muted tones that read as "image" on the dark theme without distracting from focus states. */
        val Palette =
            intArrayOf(
                0xFF3B4A6B.toInt(),
                0xFF4A6B5C.toInt(),
                0xFF6B4A55.toInt(),
                0xFF5C5A3B.toInt(),
                0xFF3B5F6B.toInt(),
                0xFF574A6B.toInt(),
            )
    }
}
