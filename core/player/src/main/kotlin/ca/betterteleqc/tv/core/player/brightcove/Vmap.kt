package ca.betterteleqc.tv.core.player.brightcove

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.Reader
import kotlin.time.Duration

/**
 * Brightcove SSAI session from a VMAP document
 * (https://ssai.support.brightcove.com/vod/guides/ssai-non-bc-players.html): the `bc:contenturi` extension
 * is the session manifest (content with the ads stitched in) to load into the player, and each
 * `vmap:AdBreak timeOffset` marks an ad break in that stitched timeline.
 */
data class SsaiSession(
    val contentUri: String,
    val adBreaks: List<AdBreak>,
)

/** An SSAI ad break in the stitched timeline; [durationMs] is the sum of its linear creatives (0 if unknown). */
data class AdBreak(
    val startMs: Long,
    val durationMs: Long = 0,
)

object Vmap {
    /**
     * Returns null when the document has no `contenturi` (then play the source's own `src`). Brightcove nests the
     * VAST inside each break (`AdSource/VASTAdData/VAST/Ad/InLine/Creatives/Creative/Linear/Duration`); the
     * durations of a break are summed.
     */
    fun parse(reader: Reader): SsaiSession? {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(reader)
        var contentUri: String? = null
        val breaks = mutableListOf<AdBreak>()
        var openStartMs: Long? = null
        var openDurationMs = 0L
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':')?.lowercase()
            if (parser.eventType == XmlPullParser.END_TAG && tag == "adbreak") {
                openStartMs?.let { breaks += AdBreak(it, openDurationMs) }
                openStartMs = null
            } else if (parser.eventType == XmlPullParser.START_TAG) {
                when (tag) {
                    "contenturi" -> contentUri = parser.nextText().trim().ifEmpty { null }
                    "adbreak" -> {
                        openStartMs = parser.getAttributeValue(null, "timeOffset")?.let(::offsetMs)
                        openDurationMs = 0
                    }
                    "duration" -> if (openStartMs != null) openDurationMs += offsetMs(parser.nextText().trim()) ?: 0
                }
            }
        }
        return contentUri?.let { SsaiSession(it, breaks) }
    }

    private val clock = Regex("""^(\d+):([0-5]\d):([0-5]\d(?:\.\d+)?)$""")

    /** `HH:MM:SS(.mmm)`, `start` = 0; `end`, percentages and positions are not used by Brightcove SSAI. */
    internal fun offsetMs(value: String): Long? =
        if (value == "start") {
            0
        } else {
            clock.matchEntire(value)?.destructured?.let { (hours, minutes, seconds) ->
                Duration.parse("PT${hours}H${minutes}M${seconds}S").inWholeMilliseconds
            }
        }
}
