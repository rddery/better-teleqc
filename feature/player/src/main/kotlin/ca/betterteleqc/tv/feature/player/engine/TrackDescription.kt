package ca.betterteleqc.tv.feature.player.engine

import androidx.media3.common.C
import androidx.media3.common.TrackSelectionParameters
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap
import java.util.Locale

/** How one text or audio track is shown in the picker. */
data class TrackDescription(
    val label: String,
    val isAccessibility: Boolean,
    val isDescribed: Boolean,
)

internal const val DESCRIBED_VIDEO_LABEL = "Vidéodescription"
internal const val HARD_OF_HEARING_SUFFIX = "(malentendants)"
private const val DESCRIBED_MARKER = "descri"
private const val CAPTION_ROLES = C.ROLE_FLAG_CAPTION or C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND

/** "fr" gives "Français"; null when the code is missing or unknown to the platform. */
internal fun languageName(language: String?): String? {
    val known = language?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
    val name = known?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.CANADA_FRENCH) }
    return name
        ?.takeIf { it.isNotBlank() && !it.equals(known, ignoreCase = true) }
        ?.replaceFirstChar { it.titlecase(Locale.CANADA_FRENCH) }
}

/** Text track: "Français", or "Français (malentendants)" for captions. */
internal fun describeText(
    language: String?,
    label: String?,
    roleFlags: Int,
): TrackDescription {
    val base = languageName(language) ?: label?.takeIf { it.isNotBlank() } ?: "Sous-titres"
    val captions = roleFlags and CAPTION_ROLES != 0
    return TrackDescription(if (captions) "$base $HARD_OF_HEARING_SUFFIX" else base, captions, isDescribed = false)
}

/** Audio track: "Français", or "Vidéodescription" for the audio-described mix. */
internal fun describeAudio(
    language: String?,
    label: String?,
    roleFlags: Int,
): TrackDescription {
    val described =
        roleFlags and C.ROLE_FLAG_DESCRIBES_VIDEO != 0 || label?.contains(DESCRIBED_MARKER, ignoreCase = true) == true
    val text =
        when {
            described -> DESCRIBED_VIDEO_LABEL
            else -> languageName(language) ?: label?.takeIf { it.isNotBlank() } ?: "Audio"
        }
    return TrackDescription(text, isAccessibility = described, isDescribed = described)
}

/** Video height limit for a [QualityCap] ([Int.MAX_VALUE] means no limit). */
internal fun QualityCap.toMaxHeight(): Int = maxHeight ?: Int.MAX_VALUE

internal fun TrackSelectionParameters.Builder.applyQuality(cap: QualityCap): TrackSelectionParameters.Builder =
    setMaxVideoSize(Int.MAX_VALUE, cap.toMaxHeight())

/** The defaults a source starts with: subtitles on or off, preferred language, described video, quality cap. */
internal fun TrackSelectionParameters.Builder.applyPreferences(
    preferences: PlaybackPreferences,
): TrackSelectionParameters.Builder =
    setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !preferences.subtitlesEnabled)
        .setPreferredTextLanguage(preferences.language)
        .setPreferredAudioLanguage(preferences.language)
        .setPreferredAudioRoleFlags(if (preferences.describedVideo) C.ROLE_FLAG_DESCRIBES_VIDEO else 0)
        .applyQuality(preferences.quality)
